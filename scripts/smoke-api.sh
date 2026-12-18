#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${ORBIT_API_BASE:-http://127.0.0.1:4000/api}"
TMP_DIR="$(mktemp -d)"
COOKIE_JAR="$TMP_DIR/cookies.txt"
trap 'rm -rf "$TMP_DIR"' EXIT

request_status() {
  curl -sS -o "$1" -w '%{http_code}' "${@:2}"
}

status="$(request_status "$TMP_DIR/csrf.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$BASE_URL/auth/csrf")"
[[ "$status" == "200" ]] || { echo "CSRF bootstrap failed: HTTP $status"; exit 1; }
csrf="$(node -e 'process.stdout.write(require(process.argv[1]).csrfToken)' "$TMP_DIR/csrf.json")"

email="orbit-ci-${GITHUB_RUN_ID:-local}@example.invalid"
password="OrbitTestPassword-2026!"
status="$(request_status "$TMP_DIR/register.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -H "Content-Type: application/json" -H "X-CSRF-Token: $csrf" \
  -d "{\"email\":\"$email\",\"displayName\":\"Orbit CI\",\"password\":\"$password\"}" \
  -X POST "$BASE_URL/auth/register")"
[[ "$status" == "201" ]] || { cat "$TMP_DIR/register.json"; echo "Registration failed: HTTP $status"; exit 1; }
node -e 'const u=require(process.argv[1]).user;if(!u||u.role!=="user")process.exit(1)' "$TMP_DIR/register.json"
csrf="$(node -e 'process.stdout.write(require(process.argv[1]).csrfToken)' "$TMP_DIR/register.json")"

status="$(request_status "$TMP_DIR/me.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$BASE_URL/auth/me")"
[[ "$status" == "200" ]] || { echo "Session lookup failed: HTTP $status"; exit 1; }
node -e 'const u=require(process.argv[1]).user;if(!u||u.email!==process.argv[2])process.exit(1)' "$TMP_DIR/me.json" "$email"

status="$(request_status "$TMP_DIR/forbidden.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -H "Content-Type: application/json" -H "X-CSRF-Token: $csrf" -d '{}' -X POST "$BASE_URL/admin/apps/upload")"
[[ "$status" == "403" ]] || { echo "Regular user unexpectedly accessed publisher upload: HTTP $status"; exit 1; }

status="$(request_status "$TMP_DIR/csrf-rejected.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" -X POST "$BASE_URL/auth/logout")"
[[ "$status" == "403" ]] || { echo "Logout without CSRF token was not rejected: HTTP $status"; exit 1; }

status="$(request_status "$TMP_DIR/logout.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -H "X-CSRF-Token: $csrf" -X POST "$BASE_URL/auth/logout")"
[[ "$status" == "204" ]] || { echo "Logout failed: HTTP $status"; exit 1; }

status="$(request_status "$TMP_DIR/anonymous.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$BASE_URL/auth/me")"
[[ "$status" == "200" ]] || { echo "Anonymous session lookup failed: HTTP $status"; exit 1; }
node -e 'if(require(process.argv[1]).user!==null)process.exit(1)' "$TMP_DIR/anonymous.json"

status="$(request_status "$TMP_DIR/login-csrf.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" "$BASE_URL/auth/csrf")"
[[ "$status" == "200" ]] || { echo "Login CSRF bootstrap failed: HTTP $status"; exit 1; }
csrf="$(node -e 'process.stdout.write(require(process.argv[1]).csrfToken)' "$TMP_DIR/login-csrf.json")"
status="$(request_status "$TMP_DIR/login.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -H "Content-Type: application/json" -H "X-CSRF-Token: $csrf" \
  -d "{\"email\":\"$email\",\"password\":\"$password\"}" \
  -X POST "$BASE_URL/auth/login")"
[[ "$status" == "200" ]] || { cat "$TMP_DIR/login.json"; echo "Login failed: HTTP $status"; exit 1; }
node -e 'const u=require(process.argv[1]).user;if(!u||u.email!==process.argv[2])process.exit(1)' "$TMP_DIR/login.json" "$email"
csrf="$(node -e 'process.stdout.write(require(process.argv[1]).csrfToken)' "$TMP_DIR/login.json")"
status="$(request_status "$TMP_DIR/final-logout.json" -c "$COOKIE_JAR" -b "$COOKIE_JAR" \
  -H "X-CSRF-Token: $csrf" -X POST "$BASE_URL/auth/logout")"
[[ "$status" == "204" ]] || { echo "Final logout failed: HTTP $status"; exit 1; }

echo "Orbit Cloud API smoke tests passed."
