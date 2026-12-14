package lucassena.ninjamanagement.ninja;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NinjaControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private JsonMapper objectMapper;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldListNinjasWithStatus200() throws Exception {
        // ARRANGE
        NinjaModel ninja1 = createNinja(
                "Naruto",
                "naruto.controller@example.com",
                17,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Sasuke",
                "sasuke.controller@example.com",
                18,
                Rank.S
        );

        // ACT + ASSERT
        mockMvc.perform(get("/ninjas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(ninja1.getId()))
                .andExpect(jsonPath("$.content[0].name").value("Naruto"))
                .andExpect(jsonPath("$.content[1].id").value(ninja2.getId()))
                .andExpect(jsonPath("$.content[1].name").value("Sasuke"))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    void shouldReturnEmptyListWhenNoNinjasExist() throws Exception {
        // ARRANGE
        assertEquals(0, ninjaRepository.count());

        // ACT + ASSERT
        mockMvc.perform(get("/ninjas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(0))
                .andExpect(jsonPath("$.page.totalPages").value(0));
    }

    @Test
    void shouldPaginateNinjasSortedByName() throws Exception {
        // ARRANGE
        createNinja(
                "Sasuke",
                "sasuke.paginacao@example.com",
                18,
                Rank.S
        );

        createNinja(
                "Naruto",
                "naruto.paginacao@example.com",
                17,
                Rank.A
        );

        NinjaModel ninja3 = createNinja(
                "Kakashi",
                "kakashi.paginacao@example.com",
                30,
                Rank.A
        );

        // ACT + ASSERT - First page
        mockMvc.perform(get("/ninjas")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].id").value(ninja3.getId()))
                .andExpect(jsonPath("$.content[0].name").value("Kakashi"))
                .andExpect(jsonPath("$.content[1].name").value("Naruto"))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        // ACT + ASSERT - Second page
        mockMvc.perform(get("/ninjas")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Sasuke"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void shouldNotFindNinjaByNonExistentId() throws Exception {
        // ARRANGE
        Long nonExistentNinjaId = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        // ACT + ASSERT
        mockMvc.perform(get("/ninjas/{id}", nonExistentNinjaId))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldCreateNinjaWithStatus201() throws Exception {
        // ARRANGE
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto Uzumaki",
                "NARUTO.CADASTRO@example.com",
                17,
                Rank.A
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        String response = mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Naruto Uzumaki"))
                .andExpect(jsonPath("$.email")
                        .value("naruto.cadastro@example.com"))
                .andExpect(jsonPath("$.age").value(17))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.missionId").isEmpty())
                .andReturn()
                .getResponse()
                .getContentAsString();

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore + 1, ninjaRepository.count());

        NinjaModel savedNinja = ninjaRepository
                .findAll()
                .stream()
                .filter(ninja ->
                        ninja.getEmail().equals("naruto.cadastro@example.com"))
                .findFirst()
                .orElseThrow();

        assertEquals("Naruto Uzumaki", savedNinja.getName());
        assertEquals(17, savedNinja.getAge());
        assertEquals(Rank.A, savedNinja.getRank());
    }

    @Test
    void shouldNotCreateNinjaWithoutRequiredFields() throws Exception {
        // ARRANGE
        String json = "{}";

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        // Confirm no ninja was created
        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldNotCreateNinjaWithInvalidName() throws Exception {
        // ARRANGE
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Na",
                "nome.invalido@example.com",
                17,
                Rank.A
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest());

        // ASSERT
        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldNotCreateNinjaWithInvalidEmail() throws Exception {
        // ARRANGE
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sakura Haruno",
                "email-invalido",
                18,
                Rank.B
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest());

        // ASSERT
        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldNotCreateNinjaWithDuplicateEmail() throws Exception {
        // ARRANGE
        NinjaModel existingNinja = createNinja(
                "Sasuke Uchiha",
                "sasuke.duplicado@example.com",
                18,
                Rank.A
        );

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Outro Sasuke",
                "SASUKE.DUPLICADO@example.com",
                20,
                Rank.B
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/ninjas")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isConflict());

        // ASSERT - Confirm no duplicate was created
        assertEquals(countBefore, ninjaRepository.count());

        NinjaModel savedNinja = ninjaRepository
                .findById(existingNinja.getId())
                .orElseThrow();

        assertEquals("Sasuke Uchiha", savedNinja.getName());
        assertEquals(
                "sasuke.duplicado@example.com",
                savedNinja.getEmail()
        );
    }

    @Test
    void shouldUpdateNinjaWithStatus200() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.original@example.com",
                17,
                Rank.D
        );

        Long ninjaId = ninja.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto Hokage",
                "NARUTO.ATUALIZADO@example.com",
                30,
                Rank.S
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/ninjas/{id}", ninjaId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.name").value("Naruto Hokage"))
                .andExpect(jsonPath("$.email")
                        .value("naruto.atualizado@example.com"))
                .andExpect(jsonPath("$.age").value(30))
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.missionId").isEmpty());

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals("Naruto Hokage", updatedNinja.getName());
        assertEquals(
                "naruto.atualizado@example.com",
                updatedNinja.getEmail()
        );
        assertEquals(30, updatedNinja.getAge());
        assertEquals(Rank.S, updatedNinja.getRank());
    }

    @Test
    void shouldNotUpdateNonExistentNinja() throws Exception {
        // ARRANGE
        Long nonExistentNinjaId = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Ninja Inexistente",
                "inexistente@example.com",
                25,
                Rank.A
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        put("/ninjas/{id}", nonExistentNinjaId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isNotFound());

        // ASSERT - Confirm nothing was created
        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore, ninjaRepository.count());
        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
    }

    @Test
    void shouldNotUpdateNinjaWithInvalidData() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sakura Haruno",
                "sakura.original@example.com",
                18,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sakura Atualizada",
                "sakura.atualizada@example.com",
                -5,
                Rank.A
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/ninjas/{id}", ninjaId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest());

        // ASSERT - Confirm data did not change
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals("Sakura Haruno", savedNinja.getName());
        assertEquals(
                "sakura.original@example.com",
                savedNinja.getEmail()
        );
        assertEquals(18, savedNinja.getAge());
        assertEquals(Rank.B, savedNinja.getRank());
    }

    @Test
    void shouldNotUpdateNinjaWithAnotherNinjaEmail() throws Exception {
        // ARRANGE
        NinjaModel existingNinja = createNinja(
                "Sasuke Uchiha",
                "sasuke.conflito@example.com",
                20,
                Rank.A
        );

        NinjaModel ninjaToUpdate = createNinja(
                "Naruto Uzumaki",
                "naruto.sem.conflito@example.com",
                19,
                Rank.B
        );

        Long existingNinjaId = existingNinja.getId();
        Long ninjaToUpdateId = ninjaToUpdate.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto Atualizado",
                "SASUKE.CONFLITO@example.com",
                25,
                Rank.S
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        put("/ninjas/{id}", ninjaToUpdateId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isConflict());

        // ASSERT - Confirm no record was changed
        entityManager.flush();
        entityManager.clear();

        NinjaModel originalNinja = ninjaRepository
                .findById(existingNinjaId)
                .orElseThrow();

        NinjaModel untouchedNinja = ninjaRepository
                .findById(ninjaToUpdateId)
                .orElseThrow();

        assertEquals(
                "sasuke.conflito@example.com",
                originalNinja.getEmail()
        );

        assertEquals(
                "Naruto Uzumaki",
                untouchedNinja.getName()
        );

        assertEquals(
                "naruto.sem.conflito@example.com",
                untouchedNinja.getEmail()
        );

        assertEquals(19, untouchedNinja.getAge());
        assertEquals(Rank.B, untouchedNinja.getRank());

        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldDeleteNinjaWithStatus204() throws Exception {
        // ARRANGE - Create a ninja
        NinjaModel ninja = createNinja(
                "Neji Hyuga",
                "neji.exclusao@example.com",
                18,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        long countBefore = ninjaRepository.count();

        assertTrue(ninjaRepository.existsById(ninjaId));

        // ACT + ASSERT - Execute deletion
        mockMvc.perform(
                        delete("/ninjas/{id}", ninjaId)
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // ASSERT - Confirm deletion in database
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));

        assertEquals(
                countBefore - 1,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldNotDeleteNonExistentNinja() throws Exception {
        // ARRANGE - Find a non-existent ID
        Long nonExistentNinjaId = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/ninjas/{id}", nonExistentNinjaId)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Verify no ninja was deleted
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore,
                ninjaRepository.count()
        );

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );
    }

    @Test
    void shouldReturnExpectedJsonContractWhenQueryingNinja() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Minato Namikaze",
                "minato.contrato@example.com",
                24,
                Rank.S
        );

        Long ninjaId = ninja.getId();

        // ACT + ASSERT
        mockMvc.perform(get("/ninjas/{id}", ninjaId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                // Identification
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.id").isNumber())
                // Name
                .andExpect(jsonPath("$.name").value("Minato Namikaze"))
                .andExpect(jsonPath("$.name").isString())
                // Email
                .andExpect(jsonPath("$.email")
                        .value("minato.contrato@example.com"))
                .andExpect(jsonPath("$.email").isString())
                // Age
                .andExpect(jsonPath("$.age").value(24))
                .andExpect(jsonPath("$.age").isNumber())
                // Rank
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.rank").isString())
                // Unassigned mission
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));
    }

    @Test
    void shouldNotQueryNinjaWithInvalidIdFormat() throws Exception {
        // ARRANGE
        String invalidId = "abc";

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(get("/ninjas/{id}", invalidId))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        // ASSERT - Confirm no record was modified
        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldReturn400WhenNinjaSortIsInvalid() throws Exception {
        // ACT + ASSERT
        mockMvc.perform(get("/ninjas")
                        .param("sort", "campoInexistente,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Campo de ordenação inválido: campoInexistente"));
    }

    @Test
    void shouldCapNinjaPaginationAt50Records() throws Exception {
        // ACT + ASSERT
        mockMvc.perform(get("/ninjas")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(50));
    }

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
}
