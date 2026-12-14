package lucassena.ninjamanagement.ninjamission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NinjaMissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldAssignMissionToQualifiedNinjaWithStatus200() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.atribuicao@example.com",
                25,
                Rank.A
        );

        MissionModel mission = createMission(
                "Missão de resgate",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                ninjaId,
                                missionId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.name").value("Naruto Uzumaki"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.missionId").value(missionId));

        // ASSERT - Confirm persisted changes
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldAssignMissionToUnqualifiedNinjaWithoutStartingMission() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Konohamaru Sarutobi",
                "konohamaru.atribuicao@example.com",
                16,
                Rank.D
        );

        MissionModel mission = createMission(
                "Missão de alto risco",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                ninjaId,
                                missionId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(missionId));

        // ASSERT - Verify persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNotNull(updatedNinja.getMission());
        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldNotAssignMissionToNinjaThatAlreadyHasMission() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sasuke Uchiha",
                "sasuke.atribuido@example.com",
                20,
                Rank.A
        );

        MissionModel currentMission = createMission(
                "Missão atual",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        MissionModel newMission = createMission(
                "Nova missão",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        ninja.setMission(currentMission);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long currentMissionId = currentMission.getId();
        Long newMissionId = newMission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                ninjaId,
                                newMissionId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Ninja já possui uma missão"));

        // ASSERT - Original assignment must remain
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNotNull(savedNinja.getMission());
        assertEquals(
                currentMissionId,
                savedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                missionRepository.findById(newMissionId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldNotAssignMissionToNonExistentNinja() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão disponível",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        Long nonExistentNinjaId = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                nonExistentNinjaId,
                                missionId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldNotAssignNonExistentMission() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sakura Haruno",
                "sakura.missao.inexistente@example.com",
                19,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                ninjaId,
                                nonExistentMissionId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(savedNinja.getMission());

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"INACTIVE", "COMPLETED"}
    )
    void shouldNotAssignInactiveOrCompletedMission(MissionStatus initialStatus) throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Hinata Hyuga",
                "hinata.atribuicao@example.com",
                19,
                Rank.A
        );

        MissionModel mission = createMission(
                "Missão indisponível",
                Rank.B,
                initialStatus
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        String expectedMessage =
                initialStatus == MissionStatus.INACTIVE
                        ? "Não é possível atribuir ninja a uma missão inativa"
                        : "Não é possível atribuir ninja a uma missão concluída";

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missions/{missionId}",
                                ninjaId,
                                missionId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value(expectedMessage));

        // ASSERT - No assignment should be created
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNull(savedNinja.getMission());
        assertEquals(initialStatus, savedMission.getStatus());
    }

    @Test
    void shouldRemoveMissionFromAssignedNinjaWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Konohamaru Sarutobi",
                "konohamaru.remocao@example.com",
                18,
                Rank.D
        );

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/mission", ninjaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.name").value("Konohamaru Sarutobi"))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT - Verify persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNull(updatedNinja.getMission());

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldMakeMissionAvailableWhenRemovingLastQualifiedNinja() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de resgate",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.ultimo.qualificado@example.com",
                25,
                Rank.A
        );

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/mission", ninjaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNull(updatedNinja.getMission());

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldKeepMissionInProgressWhenAnotherNinjaIsQualified() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão em equipe",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel removedNinja = createNinja(
                "Naruto Uzumaki",
                "naruto.equipe@example.com",
                25,
                Rank.A
        );

        NinjaModel remainingNinja = createNinja(
                "Sasuke Uchiha",
                "sasuke.equipe@example.com",
                25,
                Rank.S
        );

        removedNinja.setMission(mission);
        remainingNinja.setMission(mission);

        ninjaRepository.saveAndFlush(removedNinja);
        ninjaRepository.saveAndFlush(remainingNinja);

        Long removedNinjaId = removedNinja.getId();
        Long remainingNinjaId = remainingNinja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/ninjas/{ninjaId}/mission", removedNinjaId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(removedNinjaId))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel unassignedNinja = ninjaRepository
                .findById(removedNinjaId)
                .orElseThrow();

        NinjaModel assignedNinja = ninjaRepository
                .findById(remainingNinjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNull(unassignedNinja.getMission());

        assertNotNull(assignedNinja.getMission());
        assertEquals(
                missionId,
                assignedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldNotRemoveMissionFromUnassignedNinja() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sakura Haruno",
                "sakura.sem.missao@example.com",
                19,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        assertNull(ninja.getMission());

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/mission", ninjaId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Ninja não possui uma missão"));

        // ASSERT - Confirm no assignment was changed
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(savedNinja.getMission());
        assertEquals("Sakura Haruno", savedNinja.getName());
    }

    @Test
    void shouldNotRemoveMissionFromNonExistentNinja() throws Exception {
        // ARRANGE
        Long nonExistentNinjaId = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/ninjas/{ninjaId}/mission", nonExistentNinjaId)
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                ninjaRepository.existsById(nonExistentNinjaId)
        );

        assertEquals(
                countBefore,
                ninjaRepository.count()
        );
    }

    @Test
    void shouldTransferNinjaBetweenMissionsWithStatus200() throws Exception {
        // ARRANGE
        MissionModel sourceMission = createMission(
                "Missão de origem",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        MissionModel targetMission = createMission(
                "Missão de destino",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.transferencia@example.com",
                25,
                Rank.A
        );

        ninja.setMission(sourceMission);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long sourceId = sourceMission.getId();
        Long targetId = targetMission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                targetId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(targetId));

        // ASSERT - Verify persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedSource = missionRepository
                .findById(sourceId)
                .orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetId)
                .orElseThrow();

        assertEquals(
                targetId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedSource.getStatus()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedTarget.getStatus()
        );
    }

    @Test
    void shouldTransferNinjaWhenAnotherQualifiedNinjaExistsInSource() throws Exception {
        // ARRANGE
        MissionModel source = createMission(
                "Missão de origem",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        MissionModel target = createMission(
                "Missão de destino",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        NinjaModel transferredNinja = createNinja(
                "Naruto Uzumaki",
                "naruto.transferido@example.com",
                25,
                Rank.A
        );

        NinjaModel remainingNinja = createNinja(
                "Sasuke Uchiha",
                "sasuke.restante@example.com",
                25,
                Rank.S
        );

        transferredNinja.setMission(source);
        remainingNinja.setMission(source);

        ninjaRepository.saveAndFlush(transferredNinja);
        ninjaRepository.saveAndFlush(remainingNinja);

        Long ninjaId = transferredNinja.getId();
        Long remainingNinjaId = remainingNinja.getId();
        Long sourceId = source.getId();
        Long targetId = target.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                targetId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(targetId));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel transferred = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        NinjaModel remaining = ninjaRepository
                .findById(remainingNinjaId)
                .orElseThrow();

        assertEquals(targetId, transferred.getMission().getId());
        assertEquals(sourceId, remaining.getMission().getId());

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(sourceId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(targetId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldNotTransferLastQualifiedNinjaFromInProgressMission() throws Exception {
        // ARRANGE
        MissionModel source = createMission(
                "Missão em andamento",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        MissionModel target = createMission(
                "Nova missão",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Kakashi Hatake",
                "kakashi.ultimo@example.com",
                30,
                Rank.A
        );

        ninja.setMission(source);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long sourceId = source.getId();
        Long targetId = target.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                targetId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Transferência não permitida: o ninja é o último qualificado da missão em andamento"
                ));

        // ASSERT - Original assignment must remain
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(sourceId, savedNinja.getMission().getId());

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(sourceId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                missionRepository.findById(targetId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldNotTransferNinjaWithoutMission() throws Exception {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sakura Haruno",
                "sakura.sem.transferencia@example.com",
                19,
                Rank.B
        );

        MissionModel target = createMission(
                "Missão de destino",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        Long ninjaId = ninja.getId();
        Long targetId = target.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                targetId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Ninja não possui uma missão"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(savedNinja.getMission());
    }

    @Test
    void shouldNotTransferNinjaToSameMission() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão atual",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.mesma.missao@example.com",
                25,
                Rank.A
        );

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                missionId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Ninja já está atribuído a esta missão"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(missionId, savedNinja.getMission().getId());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"INACTIVE", "COMPLETED"}
    )
    void shouldNotTransferNinjaToInactiveOrCompletedMission(MissionStatus targetStatus) throws Exception {
        // ARRANGE
        MissionModel source = createMission(
                "Missão de origem",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        MissionModel target = createMission(
                "Missão de destino",
                Rank.C,
                targetStatus
        );

        NinjaModel ninja = createNinja(
                "Sasuke Uchiha",
                "sasuke.transferencia.bloqueada@example.com",
                25,
                Rank.A
        );

        ninja.setMission(source);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long sourceId = source.getId();
        Long targetId = target.getId();

        String expectedMessage =
                targetStatus == MissionStatus.INACTIVE
                        ? "Não é possível atribuir ninja a uma missão inativa"
                        : "Não é possível atribuir ninja a uma missão concluída";

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                targetId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(expectedMessage));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(sourceId, savedNinja.getMission().getId());

        assertEquals(
                targetStatus,
                missionRepository.findById(targetId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void shouldNotTransferNonExistentNinja() throws Exception {
        // ARRANGE
        MissionModel target = createMission(
                "Missão de destino",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long targetId = target.getId();

        Long nonExistentNinjaId = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                nonExistentNinjaId,
                                targetId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
    }

    @Test
    void shouldNotTransferNinjaToNonExistentMission() throws Exception {
        // ARRANGE
        MissionModel source = createMission(
                "Missão atual",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.destino.inexistente@example.com",
                25,
                Rank.A
        );

        ninja.setMission(source);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long sourceId = source.getId();

        Long nonExistentMissionId = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(nonExistentMissionId)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transfers/{newMissionId}",
                                ninjaId,
                                nonExistentMissionId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(sourceId, savedNinja.getMission().getId());
    }

    @Test
    void shouldDeactivateAvailableMissionWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão disponível",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/deactivate", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name").value("Missão disponível"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(MissionStatus.INACTIVE, savedMission.getStatus());
    }

    @Test
    void shouldDeactivateInProgressMissionAndRemoveAllAssignments() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão em andamento",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja1 = createNinja(
                "Naruto Uzumaki",
                "naruto.inativacao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Sasuke Uchiha",
                "sasuke.inativacao@example.com",
                25,
                Rank.S
        );

        ninja1.setMission(mission);
        ninja2.setMission(mission);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/deactivate", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId).orElseThrow();

        NinjaModel savedNinja1 = ninjaRepository
                .findById(ninja1Id).orElseThrow();

        NinjaModel savedNinja2 = ninjaRepository
                .findById(ninja2Id).orElseThrow();

        assertEquals(MissionStatus.INACTIVE, savedMission.getStatus());
        assertNull(savedNinja1.getMission());
        assertNull(savedNinja2.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldDeactivateMissionWithoutAssignedNinjas() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão sem participantes",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/deactivate", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                MissionStatus.INACTIVE,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldNotDeactivateCompletedMission() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão concluída",
                Rank.A,
                MissionStatus.COMPLETED
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/deactivate", missionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Não é possível inativar uma missão concluída"
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals(MissionStatus.COMPLETED, savedMission.getStatus());
    }

    @Test
    void shouldNotDeactivateNonExistentMission() throws Exception {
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
                        patch("/missions/{id}/deactivate", nonExistentMissionId)
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(nonExistentMissionId));
        assertEquals(countBefore, missionRepository.count());
    }

    @Test
    void shouldCompleteInProgressMissionWithStatus200() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de resgate",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Naruto Uzumaki",
                "naruto.conclusao@example.com",
                25,
                Rank.A
        );

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/complete", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name").value("Missão de resgate"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // ASSERT - Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel savedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.COMPLETED,
                savedMission.getStatus()
        );

        assertNull(savedNinja.getMission());
    }

    @Test
    void shouldRemoveAllAssignmentsWhenCompletingMission() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão em equipe",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja1 = createNinja(
                "Naruto Uzumaki",
                "naruto.equipe.conclusao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Sasuke Uchiha",
                "sasuke.equipe.conclusao@example.com",
                25,
                Rank.S
        );

        NinjaModel ninja3 = createNinja(
                "Konohamaru Sarutobi",
                "konohamaru.equipe.conclusao@example.com",
                18,
                Rank.D
        );

        ninja1.setMission(mission);
        ninja2.setMission(mission);
        ninja3.setMission(mission);

        ninjaRepository.saveAllAndFlush(
                List.of(ninja1, ninja2, ninja3)
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();
        Long ninja3Id = ninja3.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/complete", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                MissionStatus.COMPLETED,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );

        assertNull(ninjaRepository.findById(ninja1Id)
                .orElseThrow().getMission());

        assertNull(ninjaRepository.findById(ninja2Id)
                .orElseThrow().getMission());

        assertNull(ninjaRepository.findById(ninja3Id)
                .orElseThrow().getMission());

        assertFalse(
                ninjaRepository.existsByMission_Id(missionId)
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"AVAILABLE", "INACTIVE", "COMPLETED"}
    )
    void shouldNotCompleteMissionThatIsNotInProgress(MissionStatus initialStatus) throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com conclusão proibida",
                Rank.A,
                initialStatus
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/complete", missionId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Só é possível concluir uma missão em andamento"
                ));

        // ASSERT - Confirm status was preserved
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(initialStatus, savedMission.getStatus());
        assertEquals(
                "Missão com conclusão proibida",
                savedMission.getName()
        );
        assertEquals(Rank.A, savedMission.getRank());
    }

    @Test
    void shouldNotCompleteNonExistentMission() throws Exception {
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
                        patch("/missions/{id}/complete", nonExistentMissionId)
                )
                .andExpect(status().isNotFound());

        // ASSERT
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
    void shouldPreserveNameAndRankWhenCompletingMission() throws Exception {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão especial de reconhecimento",
                Rank.S,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Kakashi Hatake",
                "kakashi.conclusao.dados@example.com",
                30,
                Rank.S
        );

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/complete", missionId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missionId))
                .andExpect(jsonPath("$.name")
                        .value("Missão especial de reconhecimento"))
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        // ASSERT - Verify persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel savedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                "Missão especial de reconhecimento",
                savedMission.getName()
        );

        assertEquals(Rank.S, savedMission.getRank());
        assertEquals(MissionStatus.COMPLETED, savedMission.getStatus());

        assertFalse(
                ninjaRepository.existsByMission_Id(missionId)
        );
    }

    // HELPER METHODS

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
