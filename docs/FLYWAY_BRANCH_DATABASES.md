# Flyway and Feature-Branch Databases

## Why isolate databases

Flyway records applied migrations in `flyway_schema_history`. A feature branch may contain migrations that do not exist on another branch. Switching application code while sharing one database can therefore leave the database ahead of the checked-out code, cause validation failures, or expose valuable local snapshot data to experimental schema changes.

Keep migrations forward-only: assign each new migration a unique version, never edit a migration that has already been applied to a shared database, and create a new migration to correct a change. Isolate feature work in a separate PostgreSQL database and volume.

## Start a branch database

From a named feature branch, choose a free local port and run the helper from the repository root:

```powershell
.\db-branch.ps1 -Action up -Port 5433
```

The helper derives a distinct Docker Compose project and persistent volume from the current branch name. PostgreSQL remains bound to `127.0.0.1`. The normal `docker compose` flow keeps using the existing `newtestcodeproject_wowflipper-postgres` volume, so your current local database remains available. It prints the JDBC URL; set `WOWFLIPPER_DB_URL` to that value in the backend's IntelliJ run configuration, for example:

```text
jdbc:postgresql://localhost:5433/wowflipper
```

Keep the existing `WOWFLIPPER_DB_USER` and `WOWFLIPPER_DB_PASSWORD` values. Flyway will apply the checked-out branch's migrations to this branch-specific database when the backend starts. The default `docker compose up -d postgres` flow continues to use the shared local database and port 5432.

## Stop and resume

Stop a feature database without deleting its data:

```powershell
.\db-branch.ps1 -Action down -Port 5433
```

Run the same `up` command later to resume it. Use `status` to inspect it. `down` deliberately does not pass `-v`; Docker preserves the branch's volume. Removing that volume is destructive and should only be done when its database contents are no longer needed.

Choose a different port for each concurrently running database. A stopped database can reuse its previous port. Before merging, rebase or merge the latest `master`, check that migration versions remain unique, and rerun backend verification against a fresh or updated branch database. Do not point experimental branches at a database containing data you need to preserve.
