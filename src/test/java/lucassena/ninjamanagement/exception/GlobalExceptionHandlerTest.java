package lucassena.ninjamanagement.exception;

import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NinjaRepository ninjaRepository;

    // HELPER METHOD
    private NinjaModel createNinja(
            String name,
            String email,
            int age,
            Rank rank) {

        NinjaModel ninja = new NinjaModel();
        ninja.setName(name);
        ninja.setEmail(email);
        ninja.setAge(age);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

    @Test
    void shouldReturn404WhenResourceDoesNotExist() throws Exception {
        // ARRANGE
        Long nonExistentNinjaId = 999999999L;

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        get("/ninjas/{id}", nonExistentNinjaId)
                )
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message")
                        .value("Ninja não encontrado"));
    }

    @Test
    void shouldReturn409WhenBusinessRuleIsViolated() throws Exception {
        // ARRANGE
        createNinja(
                "Naruto Uzumaki",
                "naruto.handler@example.com",
                25,
                Rank.A
        );

        String json = """
            {
                "name": "Outro Naruto",
                "email": "NARUTO.HANDLER@example.com",
                "age": 20,
                "rank": "B"
            }
            """;

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message")
                        .value("Email já cadastrado"));

        // ASSERT - Confirm that no new record was created
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldReturn400WithInvalidFieldDetails() throws Exception {
        // ARRANGE
        String json = """
            {
                "nome": "",
                "email": "email-invalido",
                "idade": -5,
                "rank": null
            }
            """;

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Erro de validação"))

                // Invalid fields
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email")
                        .value("Email deve ser válido"))
                .andExpect(jsonPath("$.errors.age").exists())
                .andExpect(jsonPath("$.errors.rank").exists());

        // ASSERT - No ninja should be created
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldReturn409WhenIntegrityViolationOccurs() {
        // ARRANGE
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Database constraint violation"
                );

        // ACT
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(exception);

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse error = response.getBody();

        assertNotNull(error);

        assertEquals(409, error.getStatus());
        assertEquals("Conflict", error.getError());

        assertEquals(
                "Operação não permitida devido a uma restrição de integridade dos dados",
                error.getMessage()
        );

        assertNotNull(error.getTimestamp());
    }

    @Test
    void shouldReturn400WhenJsonIsMalformed() throws Exception {
        // ARRANGE
        String invalidJson = """
            {
                "nome": "Naruto Uzumaki",
                "email": "naruto@example.com",
                "idade": 25,
                "rank": "A"
            """;

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidJson)
                )
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("JSON inválido ou malformado."));

        // ASSERT
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldReturn400WithAllowedValuesWhenRankIsInvalid() throws Exception {
        // ARRANGE
        String json = """
            {
                "nome": "Ninja com rank inválido",
                "email": "rank.invalido@example.com",
                "idade": 25,
                "rank": "X"
            }
            """;

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString(
                                "Valor inválido para Rank."
                        )))
                .andExpect(jsonPath("$.message")
                        .value(org.hamcrest.Matchers.containsString(
                                "Valores permitidos:"
                        )));

        // ASSERT - No ninja should be created
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldReturn400WhenNonEnumFieldTypeIsInvalid()
            throws Exception {
        // ARRANGE
        String json = """
            {
                "name": "Naruto Uzumaki",
                "email": "naruto.tipo.invalido@example.com",
                "age": "vinte",
                "rank": "A"
            }
            """;

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("JSON inválido ou malformado."));

        // ASSERT - No ninja should be created
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldGroupValidationMessagesForTheSameField() {
        // ARRANGE
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        FieldError firstError = new FieldError(
                "ninjaDTO",
                "nome",
                "Nome não pode estar em branco"
        );

        FieldError secondError = new FieldError(
                "ninjaDTO",
                "nome",
                "Nome deve ter entre 3 e 100 caracteres"
        );

        BindingResult bindingResult = mock(BindingResult.class);

        when(bindingResult.getFieldErrors())
                .thenReturn(List.of(firstError, secondError));

        MethodArgumentNotValidException exception =
                mock(MethodArgumentNotValidException.class);

        when(exception.getBindingResult())
                .thenReturn(bindingResult);

        // ACT
        ResponseEntity<ValidationErrorResponse> response =
                handler.handleValidationError(exception);

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        ValidationErrorResponse error = response.getBody();

        assertNotNull(error);
        assertEquals(400, error.getStatus());
        assertEquals("Erro de validação", error.getMessage());

        assertEquals(
                "Nome não pode estar em branco; " +
                        "Nome deve ter entre 3 e 100 caracteres",
                error.getErrors().get("nome")
        );

        assertEquals(1, error.getErrors().size());
    }

    @Test
    void shouldUseDefaultMessageWhenValidationHasNoMessage() {
        // ARRANGE
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        FieldError errorWithoutMessage = new FieldError(
                "ninjaDTO",
                "nome",
                (String) null
        );

        BindingResult bindingResult = mock(BindingResult.class);

        when(bindingResult.getFieldErrors())
                .thenReturn(List.of(errorWithoutMessage));

        MethodArgumentNotValidException exception =
                mock(MethodArgumentNotValidException.class);

        when(exception.getBindingResult())
                .thenReturn(bindingResult);

        // ACT
        ResponseEntity<ValidationErrorResponse> response =
                handler.handleValidationError(exception);

        // ASSERT
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        ValidationErrorResponse error = response.getBody();

        assertNotNull(error);
        assertEquals(400, error.getStatus());

        assertEquals(
                "Valor inválido",
                error.getErrors().get("nome")
        );
    }

    @Test
    void shouldReturn409WithSpecificMessageForDuplicateEmail() {
        // ARRANGE
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        SQLException sqlError = new SQLException(
                "Unique constraint violation",
                "23505"
        );

        ConstraintViolationException violation =
                new ConstraintViolationException(
                        "Email constraint violation",
                        sqlError,
                        "uk_ninja_email"
                );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Integrity error",
                        violation
                );

        // ACT
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(exception);

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse error = response.getBody();

        assertNotNull(error);
        assertEquals(409, error.getStatus());
        assertEquals("Conflict", error.getError());
        assertEquals("Email já cadastrado", error.getMessage());
        assertNotNull(error.getTimestamp());
    }

    @Test
    void shouldReturnGenericMessageForOtherConstraint() {
        // ARRANGE
        GlobalExceptionHandler handler = new GlobalExceptionHandler();

        SQLException sqlError = new SQLException(
                "Foreign key constraint violation",
                "23503"
        );

        ConstraintViolationException violation =
                new ConstraintViolationException(
                        "Integrity violation",
                        sqlError,
                        "fk_cadastro_missao"
                );

        DataIntegrityViolationException exception =
                new DataIntegrityViolationException(
                        "Integrity error",
                        violation
                );

        // ACT
        ResponseEntity<ErrorResponse> response =
                handler.handleDataIntegrityViolation(exception);

        // ASSERT
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());

        ErrorResponse error = response.getBody();

        assertNotNull(error);
        assertEquals(409, error.getStatus());
        assertEquals("Conflict", error.getError());

        assertEquals(
                "Operação não permitida devido a uma restrição de integridade dos dados",
                error.getMessage()
        );
    }
}
