# Database setup

The initial schema is in \`schema.sql\`. For a new local database, Docker Compose mounts it into PostgreSQL's initialization directory.

For an existing database, apply it manually:

\`\`\`bash
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f server/src/db/schema.sql
\`\`\`

The session store table is created by connect-pg-simple at API startup. Do not expose the database publicly. Use unique credentials and managed backups in production.
