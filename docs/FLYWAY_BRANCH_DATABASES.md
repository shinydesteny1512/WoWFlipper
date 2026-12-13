# Flyway and Feature-Branch Databases

Flyway tracks applied migrations in `flyway_schema_history`. Branch migrations can make a shared database incompatible with another branch or put local data at risk. Use a separate database and volume for schema work. Give each migration a unique version; never edit an applied migration—add a new one to correct it.

## Start a branch database

From a feature branch, choose a free port and run:

```powershell
.\db-branch.ps1 -Action up -Port 5433
```

The helper creates a branch-specific Compose project and volume. PostgreSQL binds to `127.0.0.1`; regular Compose continues using the shared database. Set the printed JDBC URL as `WOWFLIPPER_DB_URL` in the IntelliJ run configuration, for example:

```text
jdbc:postgresql://localhost:5433/wowflipper
```

Keep the existing `WOWFLIPPER_DB_USER` and `WOWFLIPPER_DB_PASSWORD`. Flyway applies the branch migrations when the backend starts. Regular `docker compose up -d postgres` uses the shared database on port 5432.

## Stop and resume

Stop it without deleting its data:

```powershell
.\db-branch.ps1 -Action down -Port 5433
```

Run `up` again to resume it or `status` to inspect it. `down` preserves the volume. Deleting the volume permanently removes its data.

Use distinct ports for concurrent databases; stopped ones can reuse a port. Before merging, update from `master`, check migration versions, and verify against a fresh or updated branch database. Never test experimental migrations against data you need to preserve.
