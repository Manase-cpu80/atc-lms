# ATC Learning

Run locally (JDK 21 and Maven): `mvn spring-boot:run -Dspring-boot.run.profiles=local`, then open http://localhost:8080.
Local data is lost on restart. Test with `mvn verify`.

Production variables: `DB_URL` (jdbc:postgresql://HOST/DB?sslmode=require), `DB_USER`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.

Optional demo course seeding: set `SEED_DEMO_COURSE=true`, `SEED_INSTRUCTOR_EMAIL`, and `SEED_INSTRUCTOR_PASSWORD` to seed and publish the demonstration Biomedical Equipment course idempotently on startup.

Optional ICT curriculum seeding: set `SEED_ICT_COURSES=true`, `SEED_INSTRUCTOR_EMAIL`, and `SEED_INSTRUCTOR_PASSWORD`. Imported courses remain unpublished, and repeat runs use programme, NTA level, semester, and module name as their identity.

UI: Tabler 1.7.4 (MIT), loaded from jsDelivr.

New registrations start with no application role. On first sign-in, complete the Student or Lecturer profile. Lecturer accounts remain pending until an administrator approves them at `/admin/lecturers`; rejection removes the pending account. Existing seeded and admin-created accounts keep their assigned roles.

Quality checks: `mvn spotless:apply` formats Java sources; `mvn verify` checks formatting and enforces a 70% minimum line coverage for service classes.

Database migrations use Flyway before Hibernate validates the mapped schema. Empty databases apply the versioned schema scripts. Existing non-empty databases are baselined at version 1 and receive additive migrations from version 2 onward; take a PostgreSQL backup before deploying schema changes. See [database backup and restore](docs/database-backup-restore.md) and the [administrator guide](docs/admin-guide.md).
