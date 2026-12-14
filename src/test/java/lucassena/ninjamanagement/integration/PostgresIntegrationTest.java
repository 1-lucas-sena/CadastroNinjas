package lucassena.ninjamanagement.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class PostgresIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres =
            new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @Test
    void shouldStartPostgreSqlAndApplyMigrationV1() {
        String databaseVersion = jdbcTemplate.queryForObject(
                "SELECT version()",
                String.class
        );

        assertNotNull(databaseVersion);
        assertTrue(databaseVersion.contains("PostgreSQL"));

        Integer appliedMigrations = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE version = '1'
                  AND success = true
                """,
                Integer.class
        );

        assertEquals(1, appliedMigrations);

        for (String table : new String[]{"tb_cadastro", "tb_missoes"}) {
            Boolean exists = jdbcTemplate.queryForObject(
                    "SELECT to_regclass('public." + table + "') IS NOT NULL",
                    Boolean.class
            );

            assertEquals(Boolean.TRUE, exists);
        }
    }

    @Test
    void shouldAllowOnlyOneRegistrationWithSameEmailInConcurrentRequests()
            throws Exception {
        String email = "concurrency-" + UUID.randomUUID() + "@test.com";

        String payload = """
            {
                "name": "Concurrent Ninja",
                "email": "%s",
                "age": 20,
                "rank": "A"
            }
            """.formatted(email);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<Integer> registration = () -> {
                ready.countDown();

                if (!start.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Timeout waiting for requests to start"
                    );
                }

                return mockMvc.perform(
                        post("/ninjas")
                                .contentType("application/json")
                                .content(payload)
                ).andReturn().getResponse().getStatus();
            };

            Future<Integer> first = executor.submit(registration);
            Future<Integer> second = executor.submit(registration);

            assertTrue(ready.await(10, TimeUnit.SECONDS));

            start.countDown();

            int firstStatus = first.get(30, TimeUnit.SECONDS);
            int secondStatus = second.get(30, TimeUnit.SECONDS);

            assertTrue(
                    (firstStatus == 201 && secondStatus == 409)
                            || (firstStatus == 409 && secondStatus == 201),
                    "Expected one HTTP 201 and one HTTP 409, but received: "
                            + firstStatus + " and " + secondStatus
            );
        }

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, count);
    }

    @Test
    void shouldPreventDuplicateEmailInConcurrentTransactions()
            throws Exception {
        String email = "transactions-" + UUID.randomUUID() + "@test.com";

        CountDownLatch queriesCompleted = new CountDownLatch(2);
        CountDownLatch startInsertions = new CountDownLatch(1);

        Callable<Integer> registration = () -> {
            try (Connection connection = dataSource.getConnection()) {
                connection.setAutoCommit(false);

                try {
                    try (PreparedStatement query = connection.prepareStatement(
                            "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?"
                    )) {
                        query.setString(1, email);

                        try (var resultSet = query.executeQuery()) {
                            resultSet.next();
                            assertEquals(0, resultSet.getInt(1));
                        }
                    }

                    queriesCompleted.countDown();

                    if (!startInsertions.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Timeout waiting for insertions"
                        );
                    }

                    try (PreparedStatement insertion = connection.prepareStatement(
                            """
                            INSERT INTO tb_cadastro
                                (nome, email, idade, rank)
                            VALUES (?, ?, ?, ?)
                            """
                    )) {
                        insertion.setString(1, "Concurrent Ninja");
                        insertion.setString(2, email);
                        insertion.setInt(3, 20);
                        insertion.setString(4, "A");

                        insertion.executeUpdate();
                    }

                    connection.commit();

                    return 1;
                } catch (SQLException exception) {
                    connection.rollback();

                    // 23505 is the SQLSTATE for unique violation.
                    if ("23505".equals(exception.getSQLState())) {
                        return 0;
                    }

                    throw exception;
                } catch (Exception exception) {
                    connection.rollback();
                    throw exception;
                }
            }
        };

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Future<Integer> first = executor.submit(registration);
            Future<Integer> second = executor.submit(registration);

            boolean bothQueried =
                    queriesCompleted.await(10, TimeUnit.SECONDS);

            startInsertions.countDown();

            assertTrue(
                    bothQueried,
                    "Both transactions should complete the initial query"
            );

            int firstResult = first.get(30, TimeUnit.SECONDS);
            int secondResult = second.get(30, TimeUnit.SECONDS);

            assertEquals(
                    1,
                    firstResult + secondResult,
                    "Exactly one transaction should commit the registration"
            );
        }

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, count);
    }

    @Test
    void shouldPreventRegistrationWithNonExistentMission() {
        // ARRANGE
        String email = "fk-" + UUID.randomUUID() + "@test.com";
        long nonExistentMissionId = -1L;

        // ACT
        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO tb_cadastro
                            (nome, email, idade, rank, missoes_id)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                        "FK Test Ninja",
                        email,
                        20,
                        "A",
                        nonExistentMissionId
                )
        );

        // ASSERT
        SQLException sqlError =
                (SQLException) exception.getMostSpecificCause();

        assertEquals("23503", sqlError.getSQLState());

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(0, count);
    }

    @Test
    void shouldPreventDuplicateEmailDirectlyInDatabase() {
        // ARRANGE
        String email = "unique-" + UUID.randomUUID() + "@test.com";

        // First insert: should succeed.
        int insertedRows = jdbcTemplate.update(
                """
                INSERT INTO tb_cadastro
                    (nome, email, idade, rank)
                VALUES (?, ?, ?, ?)
                """,
                "First Ninja",
                email,
                20,
                "A"
        );

        assertEquals(1, insertedRows);

        // ACT
        // Second insert: same email, bypassing NinjaService.
        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO tb_cadastro
                            (nome, email, idade, rank)
                        VALUES (?, ?, ?, ?)
                        """,
                        "Second Ninja",
                        email,
                        25,
                        "S"
                )
        );

        // ASSERT
        SQLException sqlError =
                (SQLException) exception.getMostSpecificCause();

        assertEquals("23505", sqlError.getSQLState());

        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, count);
    }
}
