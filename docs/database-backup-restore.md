# Database backup and restore

These commands are for a PostgreSQL database such as the application’s Neon database. They require PostgreSQL client tools (`pg_dump`, `pg_restore`, and `psql`). Use the direct connection details from the Neon console. Do not put a password in command history or commit a backup. Store backups encrypted and restrict access because they contain personal and learning data.

## Backup

In PowerShell, enter the host, database, and role from Neon’s **Connect** panel. `pg_dump` will prompt for the role password:

```powershell
$pgHost = Read-Host 'Neon host'
$pgDatabase = Read-Host 'Neon database name'
$pgRole = Read-Host 'Neon database role'
$env:PGSSLMODE = 'require'
$backupPath = Join-Path $env:USERPROFILE ('atc-lms-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.dump')
pg_dump --host $pgHost --username $pgRole --dbname $pgDatabase --format=custom --no-owner --file $backupPath
if ((Get-Item -LiteralPath $backupPath).Length -le 0) { throw 'Backup file is empty' }
```

Use the connection’s SSL requirement when prompted/configuring libpq. Keep the backup on an encrypted drive or approved encrypted storage, not in this repository.

## Restore rehearsal

Restore only into a disposable PostgreSQL database, never into production as a test. Create the empty target database first. Then run:

```powershell
$restoreDatabase = Read-Host 'Disposable restore database name'
pg_restore --host $pgHost --username $pgRole --dbname $restoreDatabase --no-owner --exit-on-error $backupPath
psql --host $pgHost --username $pgRole --dbname $restoreDatabase --command 'select count(*) as users from users; select count(*) as courses from courses; select count(*) as lessons from lessons;'
```

Compare the counts with the source counts recorded when the backup was taken. A successful restore and matching counts are the rehearsal evidence. This repository change does not connect to or restore any live database.

The `PostgresBackupRestoreTest` test starts a disposable embedded PostgreSQL 14 instance, runs the application Flyway migrations, writes a synthetic row, creates a custom-format dump with `pg_dump`, restores it into a fresh database with `pg_restore`, and checks the restored row. CI installs PostgreSQL 14 client tools before running `mvn verify`. On Windows, set `ATC_PG_BIN` to the PostgreSQL 14 `bin` directory or add that directory to `PATH` to run this test locally. If the client tools are unavailable, the test is skipped locally; CI installs them so it runs there.

## Migration deployment

The application runs Flyway before Hibernate schema validation. Existing non-empty databases are baselined at version 1; version 2 adds the audit and announcement tables/index if they are missing, version 3 makes lecturer assignment nullable, and version 4 removes only the obsolete single-column unique module-title constraint. New empty databases execute all four versions. Take and retain a backup before deploying a migration, inspect Render’s migration/startup logs, and verify the dashboard and existing course content after deployment. Never use a destructive schema edit to make validation pass.
