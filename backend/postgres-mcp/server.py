"""Read-only PostgreSQL MCP server for the school timetable database."""

import os
import re

import psycopg
from mcp.server.fastmcp import FastMCP


mcp = FastMCP("school-timetable-postgres")
MAX_ROWS = int(os.getenv("POSTGRES_MCP_MAX_ROWS", "200"))
BLOCKED_TABLES = {"users"}


def connect():
    return psycopg.connect(os.environ["POSTGRES_DSN"], connect_timeout=5, options="-c default_transaction_read_only=on")


@mcp.tool()
def list_tables() -> list[dict[str, str]]:
    """List accessible application tables and their columns. The users table is hidden."""
    with connect() as conn, conn.cursor() as cur:
        cur.execute("""
            SELECT table_name, column_name, data_type
            FROM information_schema.columns
            WHERE table_schema = 'public' AND table_name <> 'users'
            ORDER BY table_name, ordinal_position
        """)
        return [dict(table=row[0], column=row[1], type=row[2]) for row in cur.fetchall()]


@mcp.tool()
def query_read_only(sql: str, limit: int = 100) -> dict:
    """Run one read-only SELECT query against public tables (maximum 200 rows)."""
    if not 1 <= limit <= MAX_ROWS:
        return {"error": f"limit must be between 1 and {MAX_ROWS}"}
    statement = sql.strip().rstrip(";").strip()
    if not re.match(r"(?is)^select\b", statement) or ";" in statement:
        return {"error": "Only a single SELECT statement is allowed."}
    # users contains password hashes and is intentionally inaccessible through this tool.
    if re.search(r"(?i)(?:\busers\b|\bpg_catalog\b|\binformation_schema\b)", statement):
        return {"error": "Queries against users and system catalogs are not allowed."}
    with connect() as conn, conn.cursor() as cur:
        cur.execute("SET LOCAL statement_timeout = '5s'")
        cur.execute(statement)
        columns = [desc.name for desc in cur.description]
        rows = cur.fetchmany(limit + 1)
        truncated = len(rows) > limit
        rows = rows[:limit]
        return {"columns": columns, "rows": [dict(zip(columns, row)) for row in rows], "truncated": truncated}


if __name__ == "__main__":
    mcp.run()
