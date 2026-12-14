package lucassena.ninjamanagement.mission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper objectMapper;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Test
    void shouldListMissionsWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission1 = createMission(
                "Missão de resgate",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        MissionModel mission2 = createMission(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.INACTIVE
        );

        // ACT + ASSERT
        mockMvc.perform(get("/missions"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.content.length()").value(2))
                // Check first mission by ID
                .andExpect(jsonPath(
                        "$.content[?(@.id == " + mission1.getId() + ")].name"
                ).value(org.hamcrest.Matchers.hasItem("Missão de resgate")))
                // Check second mission by ID
                .andExpect(jsonPath(
                        "$.content[?(@.id == " + mission2.getId() + ")].name"
                ).value(org.hamcrest.Matchers.hasItem("Missão de reconhecimento")))
                // Check default pagination
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }

    @Test
    void shouldPaginateMissionsSortedByName() throws Exception {
        // ARRANGE
        createMission(
                "Missão Zeta",
                Rank.S,
                MissionStatus.AVAILABLE
        );

        createMission(
                "Missão Alfa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        createMission(
                "Missão Beta",
                Rank.A,
                MissionStatus.IN_PROGRESS
        );

        // ACT + ASSERT - First page
        mockMvc.perform(get("/missions")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Missão Alfa"))
                .andExpect(jsonPath("$.content[1].name").value("Missão Beta"))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        // ACT + ASSERT - Second page
        mockMvc.perform(get("/missions")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Missão Zeta"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }

    @Test
    void shouldReturnEmptyListWhenNoMissionsExist() throws Exception {
        // ARRANGE
        assertEquals(0, missionRepository.count());

        // ACT + ASSERT
        mockMvc.perform(get("/missions"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(0))
                .andExpect(jsonPath("$.page.totalPages").value(0));
    }

    @Test
    void shouldFindMissionByIdWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de proteção",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", missionId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name")
                        .value("Missão de proteção"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void shouldNotFindMissionByNonExistentId() throws Exception {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        get("/missions/{id}", nonExistentMissionId)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Verify no record was created
        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldCreateMissionWithStatus201() throws Exception {
        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de resgate",
                Rank.B
        );

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Missão de resgate"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore + 1,
                missionRepository.count()
        );

        MissionModel savedMission = missionRepository.findAll()
                .stream()
                .filter(mission ->
                        mission.getName().equals("Missão de resgate"))
                .findFirst()
                .orElseThrow();

        assertEquals(Rank.B, savedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                savedMission.getStatus()
        );
    }

    @Test
    void shouldCreateRankSMissionWithInitialStatusAvailable() throws Exception {
        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de alto risco",
                Rank.S
        );

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Missão de alto risco"))
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository.findAll()
                .stream()
                .filter(mission ->
                        mission.getName().equals("Missão de alto risco"))
                .findFirst()
                .orElseThrow();

        assertEquals(Rank.S, savedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                savedMission.getStatus()
        );
    }

    @Test
    void shouldNotCreateMissionWithoutRequiredFields() throws Exception {
        // ARRANGE
        String json = "{}";

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.rank").exists());

        // ASSERT - No mission should be created
        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldNotCreateMissionWithInvalidName() throws Exception {
        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "AB",
                Rank.A
        );

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name")
                        .value("Nome deve ter entre 3 e 100 caracteres"));

        // ASSERT - Verify nothing was persisted
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldUpdateMissionWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão original",
                Rank.D,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão atualizada",
                Rank.A
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name").value("Missão atualizada"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals("Missão atualizada", updatedMission.getName());
        assertEquals(Rank.A, updatedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldNotUpdateNonExistentMission() throws Exception {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(nonExistentMissionId));

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão inexistente",
                Rank.B
        );

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", nonExistentMissionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isNotFound());

        // ASSERT - Confirm nothing was created
        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore, missionRepository.count());
        assertFalse(missionRepository.existsById(nonExistentMissionId));
    }

    @Test
    void shouldNotUpdateMissionWithInvalidData() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão original",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "AB",
                null
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.rank").exists());

        // ASSERT - Ensure nothing was changed
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals("Missão original", savedMission.getName());
        assertEquals(Rank.B, savedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                savedMission.getStatus()
        );
    }

    @Test
    void shouldStartMissionWhenRequiredRankDecreasesViaHttp() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de rank alto",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("controller.diminuir.rank@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.B);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência reduzida",
                Rank.C
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name")
                        .value("Missão com exigência reduzida"))
                .andExpect(jsonPath("$.rank").value("C"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(Rank.C, updatedMission.getRank());
        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        // Link must be preserved
        assertNotNull(updatedNinja.getMission());
        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );
    }

    @Test
    void shouldMakeMissionAvailableWhenRequiredRankIncreasesViaHttp() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de exigência baixa",
                Rank.C,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("controller.aumentar.rank@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.B);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência maior",
                Rank.A
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missionId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name")
                        .value("Missão com exigência maior"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(Rank.A, updatedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Ninja remains linked to the mission
        assertNotNull(updatedNinja.getMission());
        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );
    }

    @Test
    void shouldDeleteMissionWithoutNinjasWithStatus204() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        long countBefore = missionRepository.count();

        assertTrue(missionRepository.existsById(missionId));
        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        // ACT + ASSERT
        mockMvc.perform(delete("/missions/{id}", missionId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // ASSERT - Confirm deletion in database
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missionId));

        assertEquals(
                countBefore - 1,
                missionRepository.count()
        );
    }

    @Test
    void shouldNotDeleteMissionWithAssignedNinja() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com ninja vinculado",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Vinculado");
        ninja.setEmail("exclusao.controller@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.D);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(delete("/missions/{id}", missionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Não é possível excluir uma missão que possui ninjas vinculados"
                ));

        // ASSERT - Confirm nothing was deleted
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                savedMission.getStatus()
        );

        assertNotNull(savedNinja.getMission());
        assertEquals(
                missionId,
                savedNinja.getMission().getId()
        );

        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldNotDeleteNonExistentMission() throws Exception {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(nonExistentMissionId));

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/missions/{id}", nonExistentMissionId)
                )
                .andExpect(status().isNotFound());

        // ASSERT - No record should be deleted
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore,
                missionRepository.count()
        );

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );
    }

    @Test
    void shouldActivateInactiveMissionWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para ativação",
                Rank.B,
                MissionStatus.INACTIVE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name")
                        .value("Missão para ativação"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status")
                        .value("AVAILABLE"));

        // ASSERT - Confirm persistence in database
        entityManager.flush();
        entityManager.clear();

        MissionModel activatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                activatedMission.getStatus()
        );

        assertEquals("Missão para ativação", activatedMission.getName());
        assertEquals(Rank.B, activatedMission.getRank());
    }

    @Test
    void shouldNotActivateAlreadyAvailableMission() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão já disponível",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Só é possível ativar uma missão inativa"));

        // ASSERT - Confirm status did not change
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                savedMission.getStatus()
        );

        assertEquals("Missão já disponível", savedMission.getName());
        assertEquals(Rank.C, savedMission.getRank());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"IN_PROGRESS", "COMPLETED"}
    )
    void shouldNotActivateInProgressOrCompletedMission(
            MissionStatus initialStatus) throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com ativação proibida",
                Rank.A,
                initialStatus
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Só é possível ativar uma missão inativa"));

        // ASSERT - Confirm status was preserved
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(initialStatus, savedMission.getStatus());
        assertEquals(
                "Missão com ativação proibida",
                savedMission.getName()
        );
        assertEquals(Rank.A, savedMission.getRank());
    }

    @Test
    void shouldNotActivateNonExistentMission() throws Exception {
        // ARRANGE - Find a non-existent ID
        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );

        long countBefore = missionRepository.count();

        // ACT + ASSERT - Try to activate non-existent mission
        mockMvc.perform(
                        patch("/missions/{id}/activate", nonExistentMissionId)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Confirm nothing was changed
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );

        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldReturnExpectedJsonContractWhenQueryingMission()
            throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", missionId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name")
                        .value("Missão de reconhecimento"))
                .andExpect(jsonPath("$.name").isString())
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.rank").isString())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.status").isString());
    }

    @Test
    void shouldNotQueryMissionWithInvalidIdFormat()
            throws Exception {
        // ARRANGE
        String invalidId = "abc";

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", invalidId))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        // ASSERT
        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldReturn400WhenMissionSortIsInvalid() throws Exception {
        // ACT + ASSERT
        mockMvc.perform(get("/missions")
                        .param("sort", "campoInexistente,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Campo de ordenação inválido: campoInexistente"));
    }

    @Test
    void shouldCapMissionPaginationAt50Records() throws Exception {
        // ACT + ASSERT
        mockMvc.perform(get("/missions")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(50));
    }

    // HELPER METHOD
    private MissionModel createMission(
            String name,
            Rank rank,
            MissionStatus status) {

        MissionModel mission = new MissionModel();

        mission.setName(name);
        mission.setRank(rank);
        mission.setStatus(status);

        return missionRepository.saveAndFlush(mission);
    }
}
