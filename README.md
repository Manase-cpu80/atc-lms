# ATC Learning

Run locally (JDK 21 and Maven): `mvn spring-boot:run -Dspring-boot.run.profiles=local`, then open http://localhost:8080.
Local data is lost on restart. Test with `mvn verify`.

Production variables: `DB_URL` (jdbc:postgresql://HOST/DB?sslmode=require), `DB_USER`, `DB_PASSWORD`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`.

UI: Tabler 1.7.4 (MIT), loaded from jsDelivr.

Quality checks: `mvn spotless:apply` formats Java sources; `mvn verify` checks formatting and enforces a 70% minimum line coverage for service classes.
