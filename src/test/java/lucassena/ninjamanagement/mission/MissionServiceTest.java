package lucassena.ninjamanagement.mission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MissionServiceTest {

    @Autowired
    private MissionService missionService;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private EntityManager entityManager;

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

    @Test
    void shouldListRegisteredMissions() {
        // ARRANGE - Create two missions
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

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT - List missions
        Page<MissionResponseDTO> result =
                missionService.listMissions(pageable);

        // ASSERT - Verify pagination
        assertNotNull(result);
        assertEquals(2, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals(2, result.getContent().size());
        assertEquals(0, result.getNumber());
        assertEquals(10, result.getSize());

        // Check first mission data
        assertTrue(result.getContent().stream()
                .anyMatch(mission ->
                        mission.getId().equals(mission1.getId())
                                && mission.getName().equals("Missão de resgate")
                                && mission.getRank() == Rank.B
                                && mission.getStatus() == MissionStatus.AVAILABLE
                ));

        // Check second mission data
        assertTrue(result.getContent().stream()
                .anyMatch(mission ->
                        mission.getId().equals(mission2.getId())
                                && mission.getName().equals("Missão de reconhecimento")
                                && mission.getRank() == Rank.A
                                && mission.getStatus() == MissionStatus.INACTIVE
                ));
    }

    @Test
    void shouldReturnEmptyListWhenNoMissionsExist() {
        // ARRANGE - Confirm no missions exist
        assertEquals(0, missionRepository.count());

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT
        Page<MissionResponseDTO> result =
                missionService.listMissions(pageable);

        // ASSERT
        assertNotNull(result);
        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
        assertEquals(0, result.getNumber());
        assertEquals(10, result.getSize());
    }

    @Test
    void shouldFindMissionByExistingId() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de proteção",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT
        MissionResponseDTO result =
                missionService.getMissionById(missionId);

        // ASSERT
        assertNotNull(result);

        assertEquals(missionId, result.getId());
        assertEquals("Missão de proteção", result.getName());
        assertEquals(Rank.A, result.getRank());
        assertEquals(MissionStatus.AVAILABLE, result.getStatus());
    }

    @Test
    void shouldNotFindMissionByNonExistentId() {
        // ARRANGE - Get a non-existent ID
        Long nonExistentMissionId = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(nonExistentMissionId));

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.getMissionById(nonExistentMissionId)
        );

        assertEquals(
                "Missão não encontrada",
                exception.getMessage()
        );

        // Confirm query did not create records
        assertFalse(missionRepository.existsById(nonExistentMissionId));
    }

    @Test
    void shouldCreateMissionWithValidData() {
        // ARRANGE - Prepare mission data
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de resgate",
                Rank.B
        );

        long countBefore = missionRepository.count();

        // ACT - Create mission via service
        MissionResponseDTO result =
                missionService.createMission(dto);

        // ASSERT - Verify returned DTO
        assertNotNull(result);
        assertNotNull(result.getId());

        assertEquals("Missão de resgate", result.getName());
        assertEquals(Rank.B, result.getRank());
        assertEquals(MissionStatus.AVAILABLE, result.getStatus());

        // Verify persistence
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore + 1,
                missionRepository.count()
        );

        MissionModel savedMission = missionRepository
                .findById(result.getId())
                .orElseThrow();

        assertEquals("Missão de resgate", savedMission.getName());
        assertEquals(Rank.B, savedMission.getRank());
        assertEquals(MissionStatus.AVAILABLE, savedMission.getStatus());
    }

    @Test
    void shouldCreateMissionsWithInitialStatusAvailable() {
        // ARRANGE - Prepare missions with different ranks
        MissionRequestDTO rankDMission = new MissionRequestDTO(
                "Missão simples",
                Rank.D
        );

        MissionRequestDTO rankSMission = new MissionRequestDTO(
                "Missão extremamente difícil",
                Rank.S
        );

        // ACT - Create both missions
        MissionResponseDTO resultD =
                missionService.createMission(rankDMission);

        MissionResponseDTO resultS =
                missionService.createMission(rankSMission);

        // ASSERT - Verify initial status
        assertEquals(
                MissionStatus.AVAILABLE,
                resultD.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                resultS.getStatus()
        );

        // Confirm persisted data
        entityManager.flush();
        entityManager.clear();

        MissionModel missionD = missionRepository
                .findById(resultD.getId())
                .orElseThrow();

        MissionModel missionS = missionRepository
                .findById(resultS.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missionD.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                missionS.getStatus()
        );

        assertEquals(Rank.D, missionD.getRank());
        assertEquals(Rank.S, missionS.getRank());
    }

    @Test
    void shouldUpdateMissionNameAndRank() {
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

        // ACT
        MissionResponseDTO result =
                missionService.updateMission(missionId, dto);

        // ASSERT - Verify DTO
        assertEquals(missionId, result.getId());
        assertEquals("Missão atualizada", result.getName());
        assertEquals(Rank.A, result.getRank());
        assertEquals(MissionStatus.AVAILABLE, result.getStatus());

        // Verify persisted data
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
    void shouldNotUpdateNonExistentMission() {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll().stream()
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
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.updateMission(
                        nonExistentMissionId, dto
                )
        );

        assertEquals("Missão não encontrada", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore, missionRepository.count());
        assertFalse(missionRepository.existsById(nonExistentMissionId));
    }

    @Test
    void shouldStartMissionWhenRequiredRankDecreases() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de rank alto",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("missao.diminuir.rank@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.B);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        assertEquals(
                MissionStatus.AVAILABLE,
                mission.getStatus()
        );

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência reduzida",
                Rank.C
        );

        // ACT
        missionService.updateMission(missionId, dto);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals(Rank.C, updatedMission.getRank());
        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());
    }

    @Test
    void shouldMakeMissionAvailableWhenRequiredRankIncreases() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de exigência baixa",
                Rank.C,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("missao.aumentar.rank@example.com");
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

        // ACT
        missionService.updateMission(missionId, dto);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals(Rank.A, updatedMission.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Ninja remains linked
        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());
    }

    @Test
    void shouldKeepMissionInProgressWhenNinjaRemainsQualified() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão em andamento",
                Rank.C,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank A");
        ninja.setEmail("missao.mantem.qualificado@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.A);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão atualizada com ninja qualificado",
                Rank.B
        );

        // ACT
        MissionResponseDTO result =
                missionService.updateMission(missionId, dto);

        // ASSERT - Verify returned DTO
        assertEquals(
                MissionStatus.IN_PROGRESS,
                result.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals("Missão atualizada com ninja qualificado",
                updatedMission.getName());

        assertEquals(Rank.B, updatedMission.getRank());

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());
    }

    @Test
    void shouldUpdateInactiveMissionWithoutChangingStatus() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão inativa original",
                Rank.D,
                MissionStatus.INACTIVE
        );

        Long missionId = mission.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão inativa atualizada",
                Rank.A
        );

        // ACT
        MissionResponseDTO result =
                missionService.updateMission(missionId, dto);

        // ASSERT
        assertEquals(
                MissionStatus.INACTIVE,
                result.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals("Missão inativa atualizada", updatedMission.getName());
        assertEquals(Rank.A, updatedMission.getRank());
        assertEquals(MissionStatus.INACTIVE, updatedMission.getStatus());
    }

    @Test
    void shouldUpdateCompletedMissionWithoutChangingStatus() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão concluída original",
                Rank.B,
                MissionStatus.COMPLETED
        );

        Long missionId = mission.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão concluída atualizada",
                Rank.S
        );

        // ACT
        MissionResponseDTO result =
                missionService.updateMission(missionId, dto);

        // ASSERT
        assertEquals(
                MissionStatus.COMPLETED,
                result.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals("Missão concluída atualizada", updatedMission.getName());
        assertEquals(Rank.S, updatedMission.getRank());
        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldDeleteMissionWithoutAssignedNinjas() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        assertTrue(missionRepository.existsById(missionId));
        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        long countBefore = missionRepository.count();

        // ACT
        assertDoesNotThrow(
                () -> missionService.deleteMission(missionId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missionId));

        assertEquals(
                countBefore - 1,
                missionRepository.count()
        );
    }

    @Test
    void shouldNotDeleteMissionWithAssignedNinjas() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com ninja vinculado",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja vinculado");
        ninja.setEmail("ninja.exclusao.bloqueada@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.D);
        ninja.setMission(mission);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> missionService.deleteMission(missionId)
        );

        assertEquals(
                "Não é possível excluir uma missão que possui ninjas vinculados",
                exception.getMessage()
        );

        // ASSERT - Query database again
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                countBefore,
                missionRepository.count()
        );
    }

    @Test
    void shouldNotDeleteNonExistentMission() {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(nonExistentMissionId));

        long countBefore = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.deleteMission(nonExistentMissionId)
        );

        assertEquals(
                "Missão não encontrada",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(nonExistentMissionId));
        assertEquals(countBefore, missionRepository.count());
    }

    @Test
    void shouldActivateInactiveMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para ativação",
                Rank.A,
                MissionStatus.INACTIVE
        );

        Long missionId = mission.getId();

        // ACT
        MissionResponseDTO result =
                missionService.activateMission(missionId);

        // ASSERT - Verify returned DTO
        assertEquals(missionId, result.getId());
        assertEquals("Missão para ativação", result.getName());
        assertEquals(Rank.A, result.getRank());

        assertEquals(
                MissionStatus.AVAILABLE,
                result.getStatus()
        );

        // Confirm persistence
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertEquals("Missão para ativação", updatedMission.getName());
        assertEquals(Rank.A, updatedMission.getRank());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"AVAILABLE", "IN_PROGRESS", "COMPLETED"}
    )
    void shouldNotActivateMissionThatIsNotInactive(MissionStatus initialStatus) {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com ativação proibida",
                Rank.B,
                initialStatus
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> missionService.activateMission(missionId)
        );

        assertEquals(
                "Só é possível ativar uma missão inativa",
                exception.getMessage()
        );

        // ASSERT - Verify status was preserved
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                initialStatus,
                updatedMission.getStatus()
        );
    }

    @Test
    void shouldNotActivateNonExistentMission() {
        // ARRANGE
        Long nonExistentMissionId = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(nonExistentMissionId));

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.activateMission(nonExistentMissionId)
        );

        assertEquals(
                "Missão não encontrada",
                exception.getMessage()
        );

        assertFalse(missionRepository.existsById(nonExistentMissionId));
    }
}
