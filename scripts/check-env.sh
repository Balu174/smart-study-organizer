#!/usr/bin/env bash
# Checks that everything needed to run Smart Study Organizer is installed and reachable.
# Usage (from the project folder):   bash scripts/check-env.sh
# It only reads; it never installs or changes anything.

cd "$(dirname "$0")/.." || exit 1
ok=0; warn=0; fail=0
pass() { echo "  [OK]   $1"; ok=$((ok+1)); }
note() { echo "  [WARN] $1"; warn=$((warn+1)); }
bad()  { echo "  [FAIL] $1"; fail=$((fail+1)); }

echo "== Tools =="
if command -v java >/dev/null 2>&1; then
  jv=$(java -version 2>&1 | grep -i "version" | head -n1)
  major=$(echo "$jv" | sed -E 's/.*version "([0-9]+).*/\1/')
  if [ "${major:-0}" -ge 21 ] 2>/dev/null; then pass "Java: $jv"; else bad "Java 21 or newer needed, found: $jv"; fi
else bad "Java not found. Install JDK 21 (Temurin) and make sure 'java' is on your PATH."; fi

if [ -x backend/mvnw ]; then pass "Maven wrapper: backend/mvnw (no separate Maven install needed)"; else bad "backend/mvnw missing or not executable (try: chmod +x backend/mvnw)"; fi

if command -v node >/dev/null 2>&1; then
  nv=$(node --version); nrest=${nv#v}; nmaj=${nrest%%.*}; nmin=${nrest#*.}; nmin=${nmin%%.*}
  # react-router 8 needs Node.js 22.22 or newer
  if [ "$nmaj" -gt 22 ] || { [ "$nmaj" -eq 22 ] && [ "$nmin" -ge 22 ]; }; then pass "Node.js $nv"; else bad "Node.js 22.22 or newer needed, found $nv"; fi
else bad "Node.js not found. Install the LTS version from nodejs.org."; fi
command -v npm >/dev/null 2>&1 && pass "npm $(npm --version)" || bad "npm not found (it comes with Node.js)."

if command -v docker >/dev/null 2>&1; then
  if docker info >/dev/null 2>&1; then pass "Docker is running"; else note "Docker is installed but not running (needed for 'docker compose' and backend tests)."; fi
else note "Docker not found. Optional: needed for the Docker database option and for backend integration tests."; fi

echo "== Configuration =="
if [ -f .env ]; then
  pass ".env file exists"
  # shellcheck disable=SC1091
  set -a; . ./.env 2>/dev/null; set +a
  [ -n "${DB_URL:-}" ] && pass "DB_URL is set" || bad "DB_URL is empty in .env"
  if [ "${DB_PASSWORD:-}" = "change_me_locally" ]; then note "DB_PASSWORD still has the example value - choose your own."; fi
  [ "${AI_PROVIDER:-none}" = "none" ] && note "AI_PROVIDER=none: the app works, AI features are off (see README > Configure AI)." || pass "AI_PROVIDER=${AI_PROVIDER}"
else bad ".env not found. Create it with:  cp .env.example .env   and then edit the values."; fi

echo "== Ports =="
port_in_use() { (exec 3<>"/dev/tcp/127.0.0.1/$1") 2>/dev/null; }
if port_in_use 5432; then pass "Something is listening on 5432 (PostgreSQL?)"; else bad "Nothing on port 5432. Start PostgreSQL:  docker compose up -d postgres"; fi
if port_in_use 8080; then
  if curl -sf http://localhost:8080/actuator/health >/dev/null 2>&1; then pass "Backend is running on 8080 and healthy"; else note "Port 8080 is used by something that is not this backend."; fi
else pass "Port 8080 is free for the backend"; fi
if port_in_use 5173; then note "Port 5173 is in use (the frontend may already be running)."; else pass "Port 5173 is free for the frontend"; fi

echo "== Database login =="
if [ -f .env ] && port_in_use 5432; then
  host_db=${DB_URL#jdbc:postgresql://}; hostport=${host_db%%/*}; dbname=${host_db#*/}; dbname=${dbname%%\?*}
  if command -v psql >/dev/null 2>&1; then
    if PGPASSWORD="$DB_PASSWORD" psql -h "${hostport%%:*}" -p "${hostport##*:}" -U "$DB_USERNAME" -d "$dbname" -tAc 'select 1' >/dev/null 2>&1; then
      pass "Logged in to database '$dbname' as '$DB_USERNAME'"
    else bad "Could not log in to '$dbname' as '$DB_USERNAME' (wrong password, or the database/user does not exist)."; fi
  elif docker ps --format '{{.Names}}' 2>/dev/null | grep -q '^smartstudy-postgres$'; then
    if docker exec smartstudy-postgres psql -U "$DB_USERNAME" -d "$dbname" -tAc 'select 1' >/dev/null 2>&1; then
      pass "Logged in to database '$dbname' inside the Docker container"
    else bad "The Docker database does not accept user '$DB_USERNAME' / database '$dbname'."; fi
  else note "psql not installed: skipped the login test (the backend will test it when it starts)."; fi
fi

echo
echo "Summary: $ok OK, $warn warnings, $fail problems."
[ "$fail" -eq 0 ]
