require("dotenv").config();
const { Pool } = require("pg");
async function main() {
  const email=(process.env.ORBIT_ADMIN_EMAIL||"").toLowerCase();
  if(!email) throw new Error("Set ORBIT_ADMIN_EMAIL to an existing account email");
  const pool=new Pool({connectionString:process.env.DATABASE_URL});
  try {
    const result=await pool.query("UPDATE users SET role='admin',updated_at=now() WHERE email=$1 RETURNING email,role",[email]);
    if(!result.rowCount) throw new Error("No account found. Register OrbitGo first.");
    console.log("Publisher access granted to",result.rows[0].email);
  } finally { await pool.end(); }
}
main().catch(error=>{console.error(error.message);process.exit(1);});
