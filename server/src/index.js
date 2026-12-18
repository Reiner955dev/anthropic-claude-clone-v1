require("dotenv").config();
const crypto = require("node:crypto");
const fs = require("node:fs/promises");
const { createReadStream } = require("node:fs");
const path = require("node:path");
const express = require("express");
const helmet = require("helmet");
const cors = require("cors");
const session = require("express-session");
const PgSession = require("connect-pg-simple")(session);
const { Pool } = require("pg");
const bcrypt = require("bcryptjs");
const multer = require("multer");
const { rateLimit } = require("express-rate-limit");
const { z } = require("zod");
const { S3Client, PutObjectCommand, GetObjectCommand, DeleteObjectCommand } = require("@aws-sdk/client-s3");
const { getSignedUrl } = require("@aws-sdk/s3-request-presigner");
const { validPackageName, safeEqual } = require("./security");

const required = ["DATABASE_URL", "SESSION_SECRET"];
for (const key of required) if (!process.env[key]) throw new Error("Missing required environment variable: " + key);
if (process.env.SESSION_SECRET.length < 32) throw new Error("SESSION_SECRET must contain at least 32 characters");

const pool = new Pool({ connectionString: process.env.DATABASE_URL, ssl: process.env.DATABASE_SSL === "true" ? { rejectUnauthorized: true } : undefined, max: 10 });
const app = express();
const allowedOrigins = (process.env.CORS_ORIGIN || "http://localhost:8080").split(",").map(v => v.trim());
const s3Ready = Boolean(process.env.S3_BUCKET && process.env.S3_REGION && process.env.S3_ACCESS_KEY_ID && process.env.S3_SECRET_ACCESS_KEY);
const s3 = s3Ready ? new S3Client({
  region: process.env.S3_REGION,
  endpoint: process.env.S3_ENDPOINT || undefined,
  forcePathStyle: Boolean(process.env.S3_ENDPOINT),
  credentials: { accessKeyId: process.env.S3_ACCESS_KEY_ID, secretAccessKey: process.env.S3_SECRET_ACCESS_KEY }
}) : null;

app.set("trust proxy", 1);
app.use(helmet({ crossOriginResourcePolicy: { policy: "cross-origin" } }));
app.use(cors({ origin(origin, cb) { if (!origin || allowedOrigins.includes(origin)) return cb(null, true); cb(new Error("Origin not allowed")); }, credentials: true }));
app.use(express.json({ limit: "64kb" }));
app.use(session({
  store: new PgSession({ pool, tableName: "user_sessions", createTableIfMissing: true }),
  name: "orbit.sid", secret: process.env.SESSION_SECRET, resave: false, saveUninitialized: false,
  cookie: { httpOnly: true, secure: process.env.NODE_ENV === "production", sameSite: "strict", maxAge: 1000 * 60 * 60 * 24 * 7 }
}));

const authLimiter = rateLimit({ windowMs: 15 * 60 * 1000, limit: 12, standardHeaders: "draft-7", legacyHeaders: false });
const uploadDir = process.env.TMP_UPLOAD_DIR || "/tmp/orbit-quarantine";
const upload = multer({
  dest: uploadDir, limits: { fileSize: 250 * 1024 * 1024, files: 1 },
  fileFilter(req, file, cb) {
    const ext = path.extname(file.originalname || "").toLowerCase();
    const mimeOk = ["application/vnd.android.package-archive", "application/octet-stream"].includes(file.mimetype);
    if (ext !== ".apk" || !mimeOk) return cb(Object.assign(new Error("Only APK files are accepted"), { status: 400 }));
    cb(null, true);
  }
});

function csrf(req, res, next) {
  if (["GET", "HEAD", "OPTIONS"].includes(req.method)) return next();
  const sent = req.get("x-csrf-token");
  if (!req.session.csrfToken || !sent || !safeEqual(sent, req.session.csrfToken)) {
    return res.status(403).json({ error: "CSRF validation failed" });
  }
  next();
}
function requireUser(req, res, next) {
  if (!req.session.user) return res.status(401).json({ error: "Authentication required" });
  next();
}
function requireAdmin(req, res, next) {
  if (!req.session.user || !["admin", "publisher"].includes(req.session.user.role)) return res.status(403).json({ error: "Publisher permission required" });
  next();
}
function requireAdminOnly(req, res, next) {
  if (!req.session.user || req.session.user.role !== "admin") return res.status(403).json({ error: "Administrator permission required" });
  next();
}
function cleanUser(row) { return { id: row.id, email: row.email, displayName: row.display_name, role: row.role }; }

app.get("/api/health", async (req, res) => {
  try { await pool.query("SELECT 1"); res.json({ status: "ok", service: "orbit-store-api", database: "connected" }); }
  catch { res.status(503).json({ status: "degraded", database: "unavailable" }); }
});
app.get("/api/auth/csrf", (req, res) => {
  if (!req.session.csrfToken) req.session.csrfToken = crypto.randomBytes(32).toString("hex");
  res.json({ csrfToken: req.session.csrfToken });
});
app.post("/api/auth/register", authLimiter, csrf, async (req, res, next) => {
  try {
    const input = z.object({ email: z.string().email().max(254), displayName: z.string().trim().min(2).max(60), password: z.string().min(10).max(72) }).parse(req.body);
    if (Buffer.byteLength(input.password, "utf8") > 72) return res.status(400).json({ error: "Password is too long when encoded" });
    const email = input.email.toLowerCase();
    const hash = await bcrypt.hash(input.password, 12);
    const result = await pool.query("INSERT INTO users(email,display_name,password_hash) VALUES($1,$2,$3) RETURNING id,email,display_name,role", [email, input.displayName, hash]);
    await new Promise((resolve, reject) => req.session.regenerate(err => err ? reject(err) : resolve()));
    req.session.csrfToken = crypto.randomBytes(32).toString("hex");
    req.session.user = cleanUser(result.rows[0]);
    res.status(201).json({ user: req.session.user, csrfToken: req.session.csrfToken });
  } catch (err) { if (err.code === "23505") return res.status(409).json({ error: "An account with this email already exists" }); next(err); }
});
app.post("/api/auth/login", authLimiter, csrf, async (req, res, next) => {
  try {
    const input = z.object({ email: z.string().email().max(254), password: z.string().min(1).max(72) }).parse(req.body);
    if (Buffer.byteLength(input.password, "utf8") > 72) return res.status(401).json({ error: "Invalid email or password" });
    const result = await pool.query("SELECT id,email,display_name,password_hash,role FROM users WHERE email=$1", [input.email.toLowerCase()]);
    const user = result.rows[0];
    if (!user || !(await bcrypt.compare(input.password, user.password_hash))) return res.status(401).json({ error: "Invalid email or password" });
    await new Promise((resolve, reject) => req.session.regenerate(err => err ? reject(err) : resolve()));
    req.session.csrfToken = crypto.randomBytes(32).toString("hex");
    req.session.user = cleanUser(user);
    res.json({ user: req.session.user, csrfToken: req.session.csrfToken });
  } catch (err) { next(err); }
});
app.get("/api/auth/me", (req, res) => res.json({ user: req.session.user || null }));
app.post("/api/auth/logout", csrf, (req, res, next) => req.session.destroy(err => { if (err) return next(err); res.clearCookie("orbit.sid", { httpOnly: true, sameSite: "strict", secure: process.env.NODE_ENV === "production" }); res.status(204).end(); }));

app.get("/api/apps/:versionId/download", async (req, res, next) => {
  try {
    if (!s3Ready) return res.status(503).json({ error: "Download storage is not configured" });
    const result = await pool.query("SELECT v.object_key,v.file_name,v.sha256,v.version_name FROM app_versions v JOIN apps a ON a.id=v.app_id WHERE v.id=$1 AND a.visibility='published' AND v.review_status='approved'", [req.params.versionId]);
    if (!result.rowCount) return res.status(404).json({ error: "Approved version not found" });
    const item = result.rows[0];
    const url = await getSignedUrl(s3, new GetObjectCommand({ Bucket: process.env.S3_BUCKET, Key: item.object_key, ResponseContentType: "application/vnd.android.package-archive" }), { expiresIn: 120 });
    res.json({ url, sha256: item.sha256, fileName: item.file_name, version: item.version_name, expiresInSeconds: 120 });
  } catch (err) { next(err); }
});
app.get("/api/apps", async (req, res, next) => {
  try {
    const result = await pool.query(
      "SELECT DISTINCT ON (a.id) a.id,a.title,a.package_name,a.description,a.category,v.id AS version_id,v.version_name,v.version_code,v.file_size,v.sha256 FROM apps a JOIN app_versions v ON v.app_id=a.id WHERE a.visibility='published' AND v.review_status='approved' ORDER BY a.id,v.version_code DESC,v.created_at DESC"
    );
    res.json({ apps: result.rows });
  } catch (err) { next(err); }
});

app.post("/api/admin/apps/upload", requireUser, requireAdmin, csrf, async (req, res, next) => {
  let file;
  let uploadedObjectKey = null;
  let databaseCommitted = false;
  try {
    if (!s3Ready) return res.status(503).json({ error: "APK storage is not configured. Uploads remain disabled." });
    await fs.mkdir(uploadDir, { recursive: true });
    await new Promise((resolve, reject) => upload.single("apk")(req, res, err => err ? reject(err) : resolve()));
    file = req.file;
    if (!file) return res.status(400).json({ error: "APK file is required" });
    const input = z.object({
      title: z.string().trim().min(2).max(80),
      packageName: z.string().min(3).max(255),
      versionName: z.string().trim().min(1).max(40),
      versionCode: z.coerce.number().int().positive().max(Number.MAX_SAFE_INTEGER),
      description: z.string().max(2000).optional().default(""),
      category: z.string().max(40).optional().default("Herramientas")
    }).parse(req.body);
    if (!validPackageName(input.packageName)) return res.status(400).json({ error: "Invalid Android package name" });
    const key = "quarantine/" + crypto.randomUUID() + ".apk";
    await s3.send(new PutObjectCommand({ Bucket: process.env.S3_BUCKET, Key: key, Body: createReadStream(file.path), ContentLength: file.size, ContentType: "application/vnd.android.package-archive", Metadata: { uploader: req.session.user.id } }));
    uploadedObjectKey = key;
    const client = await pool.connect();
    try {
      await client.query("BEGIN");
      const appRow = await client.query(
        "INSERT INTO apps(owner_id,package_name,title,description,category) VALUES($1,$2,$3,$4,$5) ON CONFLICT(package_name) DO UPDATE SET title=EXCLUDED.title,description=EXCLUDED.description,category=EXCLUDED.category,updated_at=now() WHERE apps.owner_id=$1 RETURNING id",
        [req.session.user.id, input.packageName, input.title, input.description, input.category]
      );
      if (!appRow.rowCount) throw Object.assign(new Error("Package name belongs to another publisher"), { status: 409 });
      const version = await client.query(
        "INSERT INTO app_versions(app_id,version_name,version_code,file_name,object_key,file_size) VALUES($1,$2,$3,$4,$5,$6) RETURNING id,review_status,scan_status",
        [appRow.rows[0].id, input.versionName, input.versionCode, path.basename(file.originalname), key, file.size]
      );
      await client.query("INSERT INTO audit_log(actor_id,action,target_type,target_id) VALUES($1,'apk_uploaded','app_version',$2)", [req.session.user.id, version.rows[0].id]);
      await client.query("COMMIT");
      databaseCommitted = true;
      res.status(202).json({ version: version.rows[0], message: "APK stored in quarantine; scanning has not yet approved it." });
    } catch (err) { await client.query("ROLLBACK"); throw err; } finally { client.release(); }
  } catch (err) { next(err); }
  finally {
    if (file?.path) await fs.unlink(file.path).catch(() => {});
    if (uploadedObjectKey && !databaseCommitted) {
      await s3.send(new DeleteObjectCommand({ Bucket: process.env.S3_BUCKET, Key: uploadedObjectKey })).catch(error => console.error("Could not remove orphaned quarantine object:", error.message));
    }
  }
});

app.get("/api/admin/uploads", requireUser, requireAdmin, async (req, res, next) => {
  try {
    const query = req.session.user.role === "admin" ? "SELECT v.id,v.version_name,v.version_code,v.file_name,v.file_size,v.sha256,v.scan_status,v.review_status,v.scan_report,v.created_at,a.title,a.package_name FROM app_versions v JOIN apps a ON a.id=v.app_id ORDER BY v.created_at DESC LIMIT 100" : "SELECT v.id,v.version_name,v.version_code,v.file_name,v.file_size,v.sha256,v.scan_status,v.review_status,v.scan_report,v.created_at,a.title,a.package_name FROM app_versions v JOIN apps a ON a.id=v.app_id WHERE a.owner_id=$1 ORDER BY v.created_at DESC LIMIT 100";
    const result = await pool.query(query, req.session.user.role === "admin" ? [] : [req.session.user.id]);
    res.json({ uploads: result.rows, canReview: req.session.user.role === "admin" });
  } catch (err) { next(err); }
});
app.post("/api/admin/uploads/:id/retry", requireUser, requireAdminOnly, csrf, async (req, res, next) => {
  try {
    const result = await pool.query(
      "UPDATE app_versions SET scan_status='queued',scan_report=scan_report - 'retryAfter' - 'startedAt' || jsonb_build_object('manualRetryAt',now(),'attempts',0) WHERE id=$1 AND scan_status='unavailable' AND review_status='quarantined' RETURNING id,scan_status,review_status",
      [req.params.id]
    );
    if (!result.rowCount) return res.status(409).json({ error: "Only unavailable quarantined scans can be retried" });
    await pool.query("INSERT INTO audit_log(actor_id,action,target_type,target_id) VALUES($1,'scan_retry_requested','app_version',$2)", [req.session.user.id, req.params.id]);
    res.status(202).json({ version: result.rows[0] });
  } catch (err) { next(err); }
});

app.patch("/api/admin/uploads/:id/review", requireUser, requireAdminOnly, csrf, async (req, res, next) => {
  try {
    const input = z.object({ decision: z.enum(["approved", "rejected"]), note: z.string().max(500).optional().default("") }).parse(req.body);
    const result = await pool.query("UPDATE app_versions SET review_status=$1,reviewed_at=now(),reviewed_by=$2,scan_report=scan_report || $3::jsonb WHERE id=$4 AND scan_status='clean' AND review_status='pending_review' RETURNING id,review_status", [input.decision, req.session.user.id, JSON.stringify({ reviewerNote: input.note }), req.params.id]);
    if (!result.rowCount) return res.status(409).json({ error: "Only clean scans awaiting review can be approved or rejected" });
    await pool.query("INSERT INTO audit_log(actor_id,action,target_type,target_id,details) VALUES($1,$2,'app_version',$3,$4)", [req.session.user.id, "upload_" + input.decision, req.params.id, JSON.stringify({ note: input.note })]);
    if (input.decision === "approved") await pool.query("UPDATE apps SET visibility=$1,updated_at=now() WHERE id=(SELECT app_id FROM app_versions WHERE id=$2)", ["published", req.params.id]);
    res.json({ version: result.rows[0] });
  } catch (err) { next(err); }
});

app.use((err, req, res, next) => {
  const status = err.status || (err.name === "ZodError" ? 400 : err instanceof multer.MulterError ? (err.code === "LIMIT_FILE_SIZE" ? 413 : 400) : 500);
  if (status >= 500) console.error("Orbit API error:", err.message);
  res.status(status).json({ error: status >= 500 ? "Internal server error" : err.message });
});
const port = Number(process.env.PORT || 4000);
app.listen(port, () => console.log("Orbit Store API listening on " + port));
