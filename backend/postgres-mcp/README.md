# Read-only PostgreSQL MCP

This standalone stdio MCP server lets Codex inspect the timetable database. It provides `list_tables` and `query_read_only`; the `users` table is excluded because it contains password hashes. Queries have a five-second timeout and a 200-row maximum. PostgreSQL permissions remain the actual read-only security boundary.

## Create a read-only database role

Run as a PostgreSQL administrator, changing the password before use:

```sql
CREATE ROLE timetable_mcp LOGIN PASSWORD 'replace-with-a-long-random-password';
GRANT CONNECT ON DATABASE school_timetable TO timetable_mcp;
\connect school_timetable
GRANT USAGE ON SCHEMA public TO timetable_mcp;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO timetable_mcp;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO timetable_mcp;
REVOKE SELECT ON TABLE users FROM timetable_mcp;
```

Existing table owners or superusers may still be able to access `users`; use this dedicated role only for the MCP. If migrations are run by a different role, that migration role must run the `ALTER DEFAULT PRIVILEGES` statement for future tables.

## Install

Use Python 3.10 or newer. From this directory create a virtual environment and install requirements:

```powershell
py -m venv .venv
.venv\Scripts\python -m pip install -r requirements.txt
```

Set `POSTGRES_DSN` in the MCP client's environment, for example:

```text
postgresql://timetable_mcp:URL_ENCODED_PASSWORD@localhost:5432/school_timetable
```

## Connect Codex

Add a local stdio MCP server to Codex's MCP configuration. Replace the absolute paths and set the DSN through your operating system or secret manager rather than committing credentials:

```toml
[mcp_servers.school_timetable_db]
command = "C:/absolute/path/to/backend/postgres-mcp/.venv/Scripts/python.exe"
args = ["C:/absolute/path/to/backend/postgres-mcp/server.py"]
env = { POSTGRES_DSN = "postgresql://timetable_mcp:URL_ENCODED_PASSWORD@localhost:5432/school_timetable" }
```

Restart Codex after saving the configuration. The server starts on demand over stdio; it does not open a network port.
