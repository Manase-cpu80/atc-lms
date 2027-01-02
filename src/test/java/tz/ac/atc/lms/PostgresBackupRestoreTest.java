package tz.ac.atc.lms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

class PostgresBackupRestoreTest {
    @Test
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void migratedPostgresDatabaseCanBeDumpedAndRestoredWithoutLosingRows() throws Exception {
        Path pgDump = pgClient("pg_dump");
        Path pgRestore = pgClient("pg_restore");
        if (!available(pgDump) || !available(pgRestore)) {
            assumeTrue(
                    false,
                    "PostgreSQL 14 client tools are required; CI installs them before mvn verify");
        }
        assertTrue(runAndCapture(pgDump, "--version").output().contains(" 14."));
        assertTrue(runAndCapture(pgRestore, "--version").output().contains(" 14."));

        try (EmbeddedPostgres postgres =
                EmbeddedPostgres.builder().setPGStartupWait(Duration.ofSeconds(30)).start()) {
            String sourceUrl = postgres.getJdbcUrl("postgres", "postgres");
            Flyway.configure()
                    .dataSource(sourceUrl, "postgres", "")
                    .locations("classpath:db/migration")
                    .load()
                    .migrate();

            try (Connection connection = DriverManager.getConnection(sourceUrl);
                    Statement statement = connection.createStatement()) {
                statement.executeUpdate(
                        "INSERT INTO users (role, name, email, password_hash, enabled) "
                                + "VALUES ('STUDENT', 'Backup Probe', 'backup-probe@example.com', "
                                + "'test-only-hash', TRUE)");
            }

            Path dump = Files.createTempFile("atc-lms-postgres-", ".dump");
            try {
                run(
                        pgDump,
                        "--host=127.0.0.1",
                        "--port=" + postgres.getPort(),
                        "--username=postgres",
                        "--dbname=postgres",
                        "--format=custom",
                        "--no-owner",
                        "--file=" + dump);
                assertTrue(Files.size(dump) > 0, "pg_dump should create a non-empty archive");

                try (Connection connection = DriverManager.getConnection(sourceUrl);
                        Statement statement = connection.createStatement()) {
                    statement.execute("CREATE DATABASE restore_probe");
                }

                run(
                        pgRestore,
                        "--host=127.0.0.1",
                        "--port=" + postgres.getPort(),
                        "--username=postgres",
                        "--dbname=restore_probe",
                        "--no-owner",
                        "--exit-on-error",
                        dump.toString());

                String restoredUrl = postgres.getJdbcUrl("postgres", "restore_probe");
                try (Connection connection = DriverManager.getConnection(restoredUrl);
                        Statement statement = connection.createStatement();
                        ResultSet result =
                                statement.executeQuery(
                                        "SELECT name FROM users WHERE email = "
                                                + "'backup-probe@example.com'")) {
                    assertTrue(result.next());
                    assertEquals("Backup Probe", result.getString("name"));
                    assertTrue(!result.next());
                }
            } finally {
                Files.deleteIfExists(dump);
            }
        }
    }

    private static Path pgClient(String name) {
        String directory = System.getenv("ATC_PG_BIN");
        String fileName = executable(name);
        return directory == null || directory.isBlank()
                ? Path.of(fileName)
                : Path.of(directory).resolve(fileName);
    }

    private static boolean available(Path executable) {
        try {
            return execute(executable, "--version").exitCode() == 0;
        } catch (IOException e) {
            return false;
        } catch (Exception e) {
            throw new IllegalStateException("Could not check " + executable, e);
        }
    }

    private static String executable(String name) {
        return System.getProperty("os.name").toLowerCase().contains("win") ? name + ".exe" : name;
    }

    private static void run(Path executable, String... arguments) throws Exception {
        ProcessResult result = execute(executable, arguments);
        assertEquals(
                0, result.exitCode(), executable.getFileName() + " failed: " + result.output());
    }

    private static ProcessResult runAndCapture(Path executable, String... arguments)
            throws Exception {
        ProcessResult result = execute(executable, arguments);
        assertEquals(
                0, result.exitCode(), executable.getFileName() + " failed: " + result.output());
        return result;
    }

    private static ProcessResult execute(Path executable, String... arguments) throws Exception {
        List<String> command =
                Stream.concat(Stream.of(executable.toString()), Stream.of(arguments)).toList();
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        boolean completed = process.waitFor(60, TimeUnit.SECONDS);
        if (!completed) {
            process.destroyForcibly();
            throw new IOException(executable.getFileName() + " timed out");
        }
        String output =
                new String(
                        process.getInputStream().readAllBytes(),
                        java.nio.charset.StandardCharsets.UTF_8);
        return new ProcessResult(process.exitValue(), output);
    }

    private record ProcessResult(int exitCode, String output) {}
}
