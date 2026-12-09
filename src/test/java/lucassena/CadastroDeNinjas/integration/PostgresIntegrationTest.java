
package lucassena.CadastroDeNinjas.integration;


import org.springframework.dao.DataIntegrityViolationException;
import java.sql.SQLException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.concurrent.Callable;

import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.*;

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
    void deveInicializarPostgreSQLEAplicarMigrationV1() {


        String versaoBanco = jdbcTemplate.queryForObject(
                "SELECT version()",
                String.class
        );

        assertNotNull(versaoBanco);
        assertTrue(versaoBanco.contains("PostgreSQL"));

        Integer migrationsAplicadas = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE version = '1'
                  AND success = true
                """,
                Integer.class
        );

        assertEquals(1, migrationsAplicadas);

        for (String tabela : new String[]{"tb_cadastro", "tb_missoes"}) {

            Boolean existe = jdbcTemplate.queryForObject(
                    "SELECT to_regclass('public." + tabela + "') IS NOT NULL",
                    Boolean.class
            );

            assertEquals(Boolean.TRUE, existe);
        }
    }


    @Test
    void devePermitirApenasUmCadastroComMesmoEmailEmRequisicoesSimultaneas()
            throws Exception {

        String email = "concorrencia-" + UUID.randomUUID() + "@teste.com";

        String corpo = """
            {
                "nome": "Ninja Concorrente",
                "email": "%s",
                "idade": 20,
                "rank": "A"
            }
            """.formatted(email);

        CountDownLatch preparados = new CountDownLatch(2);
        CountDownLatch iniciar = new CountDownLatch(1);

        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {

            java.util.concurrent.Callable<Integer> cadastro = () -> {
                preparados.countDown();

                if (!iniciar.await(10, TimeUnit.SECONDS)) {
                    throw new IllegalStateException(
                            "Tempo excedido aguardando início das requisições"
                    );
                }

                return mockMvc.perform(
                        post("/ninjas")
                                .contentType("application/json")
                                .content(corpo)
                ).andReturn().getResponse().getStatus();
            };

            Future<Integer> primeira = executor.submit(cadastro);
            Future<Integer> segunda = executor.submit(cadastro);

            assertTrue(preparados.await(10, TimeUnit.SECONDS));

            iniciar.countDown();

            int statusPrimeira = primeira.get(30, TimeUnit.SECONDS);
            int statusSegunda = segunda.get(30, TimeUnit.SECONDS);

            assertTrue(
                    (statusPrimeira == 201 && statusSegunda == 409)
                            || (statusPrimeira == 409 && statusSegunda == 201),
                    "Esperado um HTTP 201 e um HTTP 409, mas recebidos: "
                            + statusPrimeira + " e " + statusSegunda
            );
        }

        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, quantidade);
    }



    @Test
    void deveImpedirEmailDuplicadoEmTransacoesConcorrentes()
            throws Exception {

        String email = "transacoes-" + UUID.randomUUID() + "@teste.com";

        CountDownLatch consultasConcluidas = new CountDownLatch(2);
        CountDownLatch iniciarInsercoes = new CountDownLatch(1);

        Callable<Integer> cadastro = () -> {

            try (Connection connection = dataSource.getConnection()) {

                connection.setAutoCommit(false);

                try {

                    try (PreparedStatement consulta = connection.prepareStatement(
                            "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?"
                    )) {
                        consulta.setString(1, email);

                        try (var resultado = consulta.executeQuery()) {
                            resultado.next();
                            assertEquals(0, resultado.getInt(1));
                        }
                    }

                    consultasConcluidas.countDown();

                    if (!iniciarInsercoes.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Tempo excedido aguardando as inserções"
                        );
                    }


                    try (PreparedStatement insercao = connection.prepareStatement(
                            """
                            INSERT INTO tb_cadastro
                                (nome, email, idade, rank)
                            VALUES (?, ?, ?, ?)
                            """
                    )) {
                        insercao.setString(1, "Ninja Concorrente");
                        insercao.setString(2, email);
                        insercao.setInt(3, 20);
                        insercao.setString(4, "A");

                        insercao.executeUpdate();
                    }

                    connection.commit();


                    return 1;

                } catch (SQLException exception) {

                    connection.rollback();

                    // 23505 é o SQLSTATE de violação de unicidade.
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

            Future<Integer> primeira = executor.submit(cadastro);
            Future<Integer> segunda = executor.submit(cadastro);


            boolean ambasConsultaram =
                    consultasConcluidas.await(10, TimeUnit.SECONDS);

            iniciarInsercoes.countDown();

            assertTrue(
                    ambasConsultaram,
                    "As duas transações deveriam concluir a consulta inicial"
            );

            int resultadoPrimeira = primeira.get(30, TimeUnit.SECONDS);
            int resultadoSegunda = segunda.get(30, TimeUnit.SECONDS);

            assertEquals(
                    1,
                    resultadoPrimeira + resultadoSegunda,
                    "Exatamente uma transação deve confirmar o cadastro"
            );
        }

        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, quantidade);
    }


    @Test
    void deveImpedirCadastroComMissaoInexistente() {

        // ARRANGE
        String email = "fk-" + UUID.randomUUID() + "@teste.com";
        long missaoInexistente = -1L;

        // ACT
        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO tb_cadastro
                            (nome, email, idade, rank, missoes_id)
                        VALUES (?, ?, ?, ?, ?)
                        """,
                        "Ninja Teste FK",
                        email,
                        20,
                        "A",
                        missaoInexistente
                )
        );

        // ASSERT
        SQLException erroSql =
                (SQLException) exception.getMostSpecificCause();

        assertEquals("23503", erroSql.getSQLState());

        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(0, quantidade);
    }


    @Test
    void deveImpedirEmailDuplicadoDiretamenteNoBanco() {

        // ARRANGE
        String email = "unique-" + UUID.randomUUID() + "@teste.com";

        // Primeiro cadastro: deve funcionar.
        int inseridos = jdbcTemplate.update(
                """
                INSERT INTO tb_cadastro
                    (nome, email, idade, rank)
                VALUES (?, ?, ?, ?)
                """,
                "Primeiro Ninja",
                email,
                20,
                "A"
        );

        assertEquals(1, inseridos);

        // ACT
        // Segundo cadastro: mesmo e-mail, sem passar pelo NinjaService.
        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> jdbcTemplate.update(
                        """
                        INSERT INTO tb_cadastro
                            (nome, email, idade, rank)
                        VALUES (?, ?, ?, ?)
                        """,
                        "Segundo Ninja",
                        email,
                        25,
                        "S"
                )
        );

        // ASSERT
        SQLException erroSql =
                (SQLException) exception.getMostSpecificCause();

        assertEquals("23505", erroSql.getSQLState());

        Integer quantidade = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tb_cadastro WHERE email = ?",
                Integer.class,
                email
        );

        assertEquals(1, quantidade);
    }



}