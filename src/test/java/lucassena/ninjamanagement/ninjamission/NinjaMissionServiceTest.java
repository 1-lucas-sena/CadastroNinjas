package lucassena.ninjamanagement.ninjamission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.missionhistory.MissionHistoryModel;
import lucassena.ninjamanagement.missionhistory.MissionHistoryRepository;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.ninja.NinjaResponseDTO;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NinjaMissionServiceTest {

    @Autowired
    private NinjaMissionService ninjaMissionService;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private MissionHistoryRepository missionHistoryRepository;

    @Test
    void shouldStartMissionWhenNinjaIsQualified() {
        // ARRANGE - Prepare data
        MissionModel mission = createMission(
                "Missão de teste",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja de teste",
                "ninja.teste.integracao@example.com",
                25,
                Rank.A
        );

        // ACT - Execute operation
        ninjaMissionService.assignMission(
                ninja.getId(),
                mission.getId()
        );

        // ASSERT - Verify persisted result
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(mission.getId())
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                updatedMission.getId(),
                updatedNinja.getMission().getId()
        );
    }

    @Test
    void shouldKeepMissionAvailableWhenNinjaIsNotQualified() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de Rank A",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja Rank D",
                "ninja.rank.d@example.com",
                22,
                Rank.D
        );

        // ACT
        ninjaMissionService.assignMission(
                ninja.getId(),
                mission.getId()
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(mission.getId())
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                updatedMission.getId(),
                updatedNinja.getMission().getId()
        );
    }

    @Test
    void shouldMakeMissionAvailableWhenRemovingLastQualifiedNinja() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de remoção",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja qualificado",
                "ninja.remocao@example.com",
                25,
                Rank.A
        );

        ninjaMissionService.assignMission(
                ninja.getId(),
                mission.getId()
        );

        // Confirm precondition
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(mission.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removeMission(ninja.getId());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(mission.getId())
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertNull(updatedNinja.getMission());
    }

    @Test
    void shouldKeepMissionInProgressWhenAnotherQualifiedNinjaRemains() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com dois ninjas",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja Rank A",
                "ninja1.remocao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja Rank S",
                "ninja2.remocao@example.com",
                28,
                Rank.S
        );

        ninjaMissionService.assignMission(ninja1.getId(), mission.getId());
        ninjaMissionService.assignMission(ninja2.getId(), mission.getId());

        // Confirm precondition
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(mission.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removeMission(ninja1.getId());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(mission.getId())
                .orElseThrow();

        NinjaModel updatedNinja1 = ninjaRepository
                .findById(ninja1.getId())
                .orElseThrow();

        NinjaModel updatedNinja2 = ninjaRepository
                .findById(ninja2.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertNull(updatedNinja1.getMission());

        assertNotNull(updatedNinja2.getMission());

        assertEquals(
                updatedMission.getId(),
                updatedNinja2.getMission().getId()
        );
    }

    @Test
    void shouldNotTransferLastQualifiedNinjaFromInProgressMission() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original", Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel targetMission = createMission(
                "Missão destino", Rank.A, MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja de transferência",
                "ninja.transferencia.bloqueada@example.com",
                25, Rank.A
        );

        ninjaMissionService.assignMission(
                ninja.getId(), originalMission.getId()
        );

        Long ninjaId = ninja.getId();
        Long targetMissionId = targetMission.getId();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMission.getId())
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, targetMissionId
                )
        );

        assertEquals(
                "Transferência não permitida: o ninja é o último qualificado da missão em andamento",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedOriginal = missionRepository
                .findById(originalMission.getId()).orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId).orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                updatedOriginal.getId(),
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedOriginal.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedTarget.getStatus()
        );
    }

    @Test
    void shouldTransferNinjaWhenAnotherQualifiedNinjaRemainsInOriginalMission() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original de transferência",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel targetMission = createMission(
                "Missão destino de transferência",
                Rank.A, MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja transferido",
                "ninja.transferido@example.com",
                25, Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja que permanece",
                "ninja.permanece@example.com",
                28, Rank.S
        );

        ninjaMissionService.assignMission(
                ninja1.getId(), originalMission.getId()
        );

        ninjaMissionService.assignMission(
                ninja2.getId(), originalMission.getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMission.getId())
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.transferMission(
                ninja1.getId(), targetMission.getId()
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja1 = ninjaRepository
                .findById(ninja1.getId()).orElseThrow();

        NinjaModel updatedNinja2 = ninjaRepository
                .findById(ninja2.getId()).orElseThrow();

        MissionModel updatedOriginal = missionRepository
                .findById(originalMission.getId()).orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMission.getId()).orElseThrow();

        assertNotNull(updatedNinja1.getMission());
        assertEquals(
                updatedTarget.getId(),
                updatedNinja1.getMission().getId()
        );

        assertNotNull(updatedNinja2.getMission());
        assertEquals(
                updatedOriginal.getId(),
                updatedNinja2.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedOriginal.getStatus()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedTarget.getStatus()
        );
    }

    @Test
    void shouldNotTransferNinjaWithoutMission() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Ninja sem missão",
                "ninja.sem.missao@example.com",
                25, Rank.A
        );

        MissionModel targetMission = createMission(
                "Missão destino", Rank.B, MissionStatus.AVAILABLE
        );

        Long ninjaId = ninja.getId();
        Long targetMissionId = targetMission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, targetMissionId
                )
        );

        assertEquals(
                "Ninja não possui uma missão",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId).orElseThrow();

        assertNull(updatedNinja.getMission());

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedTarget.getStatus()
        );
    }

    @Test
    void shouldNotTransferNinjaToSameMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de origem e destino",
                Rank.B, MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja da mesma missão",
                "ninja.mesma.missao@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        ninjaMissionService.assignMission(ninjaId, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, missionId
                )
        );

        assertEquals(
                "Ninja já está atribuído a esta missão",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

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
    void shouldNotTransferNinjaToInactiveMission() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original ativa",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel targetMission = createMission(
                "Missão destino inativa",
                Rank.A, MissionStatus.INACTIVE
        );

        NinjaModel ninja = createNinja(
                "Ninja transferencia inativa",
                "ninja.transferencia.inativa@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long originalMissionId = originalMission.getId();
        Long targetMissionId = targetMission.getId();

        ninjaMissionService.assignMission(ninjaId, originalMissionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMissionId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, targetMissionId
                )
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão inativa",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedOriginal = missionRepository
                .findById(originalMissionId).orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId).orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                originalMissionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedOriginal.getStatus()
        );

        assertEquals(
                MissionStatus.INACTIVE,
                updatedTarget.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMission_Id(targetMissionId)
        );
    }

    @Test
    void shouldNotTransferNinjaToCompletedMission() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original para transferência",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel targetMission = createMission(
                "Missão destino concluída",
                Rank.A, MissionStatus.COMPLETED
        );

        NinjaModel ninja = createNinja(
                "Ninja transferencia concluida",
                "ninja.transferencia.concluida@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long originalMissionId = originalMission.getId();
        Long targetMissionId = targetMission.getId();

        ninjaMissionService.assignMission(ninjaId, originalMissionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMissionId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, targetMissionId
                )
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão concluída",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedOriginal = missionRepository
                .findById(originalMissionId).orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId).orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                originalMissionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedOriginal.getStatus()
        );

        assertEquals(
                MissionStatus.COMPLETED,
                updatedTarget.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMission_Id(targetMissionId)
        );
    }

    @Test
    void shouldMakeMissionAvailableWhenDeletingLastQualifiedNinja() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão de exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja para exclusão",
                "ninja.exclusao.qualificado@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        ninjaMissionService.assignMission(ninjaId, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deleteNinja(ninjaId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldKeepMissionInProgressWhenDeletingNinjaIfAnotherQualifiedRemains() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com dois ninjas para exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja para excluir",
                "ninja.exclusao.primeiro@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja que permanece",
                "ninja.exclusao.segundo@example.com",
                28,
                Rank.S
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.assignMission(ninja1Id, missionId);
        ninjaMissionService.assignMission(ninja2Id, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deleteNinja(ninja1Id);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninja1Id));

        NinjaModel remainingNinja = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertNotNull(remainingNinja.getMission());

        assertEquals(
                missionId,
                remainingNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldDeactivateMissionAndUnassignAllNinjas() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para inativação",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja qualificado",
                "ninja.inativacao.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja não qualificado",
                "ninja.inativacao.d@example.com",
                22,
                Rank.D
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.assignMission(ninja1Id, missionId);
        ninjaMissionService.assignMission(ninja2Id, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deactivateMission(missionId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja1 = ninjaRepository
                .findById(ninja1Id)
                .orElseThrow();

        NinjaModel updatedNinja2 = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        assertEquals(
                MissionStatus.INACTIVE,
                updatedMission.getStatus()
        );

        assertNull(updatedNinja1.getMission());
        assertNull(updatedNinja2.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void shouldNotDeactivateCompletedMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão já concluída",
                Rank.B,
                MissionStatus.COMPLETED
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.deactivateMission(missionId)
        );

        assertEquals(
                "Não é possível inativar uma missão concluída",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );

        assertTrue(missionRepository.existsById(missionId));
    }

    @Test
    void shouldCompleteMissionAndUnassignAllNinjas() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para conclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja qualificado",
                "ninja.conclusao.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja não qualificado",
                "ninja.conclusao.d@example.com",
                22,
                Rank.D
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.assignMission(ninja1Id, missionId);
        ninjaMissionService.assignMission(ninja2Id, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.completeMission(missionId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja1 = ninjaRepository
                .findById(ninja1Id)
                .orElseThrow();

        NinjaModel updatedNinja2 = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );

        assertNull(updatedNinja1.getMission());
        assertNull(updatedNinja2.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void shouldNotCompleteAvailableMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão disponível",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missionId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertTrue(missionRepository.existsById(missionId));
    }

    @Test
    void shouldNotAssignNinjaToInactiveMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão inativa para atribuição",
                Rank.B,
                MissionStatus.INACTIVE
        );

        NinjaModel ninja = createNinja(
                "Ninja sem missão",
                "ninja.atribuicao.inativa@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.assignMission(ninjaId, missionId)
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão inativa",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertNull(updatedNinja.getMission());

        assertEquals(
                MissionStatus.INACTIVE,
                updatedMission.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldNotAssignNinjaToCompletedMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão concluída para atribuição",
                Rank.B,
                MissionStatus.COMPLETED
        );

        NinjaModel ninja = createNinja(
                "Ninja para missão concluída",
                "ninja.atribuicao.concluida@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.assignMission(ninjaId, missionId)
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão concluída",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertNull(updatedNinja.getMission());

        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldNotAssignAnotherMissionToNinjaAlreadyAssigned() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original do ninja",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        MissionModel secondMission = createMission(
                "Segunda missão",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja com missão existente",
                "ninja.atribuicao.duplicada@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long originalMissionId = originalMission.getId();
        Long secondMissionId = secondMission.getId();

        ninjaMissionService.assignMission(ninjaId, originalMissionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMissionId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.assignMission(
                        ninjaId, secondMissionId
                )
        );

        assertEquals(
                "Ninja já possui uma missão",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedOriginal = missionRepository
                .findById(originalMissionId).orElseThrow();

        MissionModel updatedSecond = missionRepository
                .findById(secondMissionId).orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                originalMissionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedOriginal.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedSecond.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(secondMissionId));
    }

    @Test
    void shouldNotRemoveMissionFromUnassignedNinja() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Ninja sem vínculo",
                "ninja.sem.vinculo@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();

        assertNull(ninja.getMission());

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.removeMission(ninjaId)
        );

        assertEquals(
                "Ninja não possui uma missão",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(updatedNinja.getMission());
    }

    @Test
    void shouldNotCompleteInactiveMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão inativa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missionId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals(
                MissionStatus.INACTIVE,
                updatedMission.getStatus()
        );

        assertTrue(missionRepository.existsById(missionId));
    }

    @Test
    void shouldNotCompleteAlreadyCompletedMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão já concluída",
                Rank.B,
                MissionStatus.COMPLETED
        );

        Long missionId = mission.getId();

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missionId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                exception.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );

        assertTrue(missionRepository.existsById(missionId));
    }

    @Test
    void shouldDeleteNinjaWithoutMission() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Ninja sem missão para exclusão",
                "ninja.exclusao.sem.missao@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(ninja.getMission());

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.deleteNinja(ninjaId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));
    }

    @Test
    void shouldAllowDeactivatingAlreadyInactiveMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão já inativa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        Long missionId = mission.getId();

        assertEquals(
                MissionStatus.INACTIVE,
                mission.getStatus()
        );

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.deactivateMission(missionId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals(
                MissionStatus.INACTIVE,
                updatedMission.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldNotAssignMissionToNonExistentNinja() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão para ninja inexistente",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();
        Long nonExistentNinjaId = getNonExistentNinjaId();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.assignMission(
                        nonExistentNinjaId, missionId
                )
        );

        assertEquals("Ninja não encontrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId).orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldNotAssignNonExistentMission() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Ninja para missão inexistente",
                "ninja.missao.inexistente@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long nonExistentMissionId = getNonExistentMissionId();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.assignMission(
                        ninjaId, nonExistentMissionId
                )
        );

        assertEquals("Missão não encontrada", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(updatedNinja.getMission());
    }

    @Test
    void shouldNotRemoveMissionFromNonExistentNinja() {
        // ARRANGE
        Long nonExistentNinjaId = getNonExistentNinjaId();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.removeMission(nonExistentNinjaId)
        );

        assertEquals("Ninja não encontrado", exception.getMessage());

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
    }

    @Test
    void shouldNotTransferNonExistentNinja() {
        // ARRANGE
        MissionModel targetMission = createMission(
                "Missão destino para ninja inexistente",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long targetMissionId = targetMission.getId();
        Long nonExistentNinjaId = getNonExistentNinjaId();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferMission(
                        nonExistentNinjaId, targetMissionId
                )
        );

        assertEquals("Ninja não encontrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId).orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedTarget.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(targetMissionId));
    }

    @Test
    void shouldNotTransferNinjaToNonExistentMission() {
        // ARRANGE
        MissionModel originalMission = createMission(
                "Missão original válida",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja para transferência inexistente",
                "ninja.transferencia.inexistente@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long originalMissionId = originalMission.getId();

        ninjaMissionService.assignMission(ninjaId, originalMissionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(originalMissionId)
                        .orElseThrow().getStatus()
        );

        Long targetMissionId = getNonExistentMissionId();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaId, targetMissionId
                )
        );

        assertEquals("Missão não encontrada", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(originalMissionId).orElseThrow();

        assertNotNull(updatedNinja.getMission());

        assertEquals(
                originalMissionId,
                updatedNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertFalse(missionRepository.existsById(targetMissionId));
    }

    @Test
    void shouldNotDeleteNonExistentNinja() {
        // ARRANGE
        Long nonExistentNinjaId = getNonExistentNinjaId();
        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.deleteNinja(nonExistentNinjaId)
        );

        assertEquals("Ninja não encontrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldNotDeactivateNonExistentMission() {
        // ARRANGE
        Long nonExistentMissionId = getNonExistentMissionId();
        long countBefore = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.deactivateMission(nonExistentMissionId)
        );

        assertEquals("Missão não encontrada", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(nonExistentMissionId));
        assertEquals(countBefore, missionRepository.count());
    }

    @Test
    void shouldNotCompleteNonExistentMission() {
        // ARRANGE
        Long nonExistentMissionId = getNonExistentMissionId();
        long countBefore = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.completeMission(nonExistentMissionId)
        );

        assertEquals("Missão não encontrada", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(nonExistentMissionId));
        assertEquals(countBefore, missionRepository.count());
    }

    @Test
    void shouldMakeMissionAvailableWhenOnlyUnqualifiedNinjaRemains() {
        // ARRANGE - Create Rank B mission
        MissionModel mission = createMission(
                "Missão com ninja não qualificado restante",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel qualifiedNinja = createNinja(
                "Ninja qualificado",
                "ninja.qualificado.restante@example.com",
                25,
                Rank.A
        );

        NinjaModel unqualifiedNinja = createNinja(
                "Ninja não qualificado",
                "ninja.nao.qualificado.restante@example.com",
                22,
                Rank.D
        );

        Long missionId = mission.getId();
        Long qualifiedNinjaId = qualifiedNinja.getId();
        Long unqualifiedNinjaId = unqualifiedNinja.getId();

        // Assign both ninjas to the mission
        ninjaMissionService.assignMission(
                qualifiedNinjaId,
                missionId
        );

        ninjaMissionService.assignMission(
                unqualifiedNinjaId,
                missionId
        );

        // Confirm mission is in progress
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );

        // ACT - Remove only the qualified ninja
        ninjaMissionService.removeMission(qualifiedNinjaId);

        // ASSERT - Re-query database
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedQualified = ninjaRepository
                .findById(qualifiedNinjaId)
                .orElseThrow();

        NinjaModel updatedUnqualified = ninjaRepository
                .findById(unqualifiedNinjaId)
                .orElseThrow();

        // Mission becomes available again
        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Qualified ninja was unassigned
        assertNull(updatedQualified.getMission());

        // Unqualified ninja remains assigned
        assertNotNull(updatedUnqualified.getMission());

        assertEquals(
                missionId,
                updatedUnqualified.getMission().getId()
        );

        // Ninja still assigned to the mission
        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldAllowTransferringUnqualifiedNinjaFromInProgressMission() {
        // ARRANGE
        MissionModel sourceMission = new MissionModel();
        sourceMission.setName("Missão de origem");
        sourceMission.setRank(Rank.B);
        sourceMission.setStatus(MissionStatus.IN_PROGRESS);
        sourceMission = missionRepository.saveAndFlush(sourceMission);

        MissionModel targetMission = new MissionModel();
        targetMission.setName("Missão de destino");
        targetMission.setRank(Rank.C);
        targetMission.setStatus(MissionStatus.AVAILABLE);
        targetMission = missionRepository.saveAndFlush(targetMission);

        NinjaModel qualifiedNinja = new NinjaModel();
        qualifiedNinja.setName("Ninja Qualificado");
        qualifiedNinja.setEmail("qualificado.cobertura@example.com");
        qualifiedNinja.setAge(25);
        qualifiedNinja.setRank(Rank.A);
        qualifiedNinja.setMission(sourceMission);
        ninjaRepository.saveAndFlush(qualifiedNinja);

        NinjaModel unqualifiedNinja = new NinjaModel();
        unqualifiedNinja.setName("Ninja Não Qualificado");
        unqualifiedNinja.setEmail("naoqualificado.cobertura@example.com");
        unqualifiedNinja.setAge(20);
        unqualifiedNinja.setRank(Rank.D);
        unqualifiedNinja.setMission(sourceMission);
        unqualifiedNinja = ninjaRepository.saveAndFlush(unqualifiedNinja);

        Long ninjaId = unqualifiedNinja.getId();
        Long sourceMissionId = sourceMission.getId();
        Long targetMissionId = targetMission.getId();

        // ACT
        NinjaResponseDTO result = ninjaMissionService.transferMission(
                ninjaId,
                targetMissionId
        );

        // ASSERT - Verify response
        assertEquals(ninjaId, result.getId());
        assertEquals(targetMissionId, result.getMissionId());

        // Confirm persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel transferredNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedSource = missionRepository
                .findById(sourceMissionId)
                .orElseThrow();

        MissionModel updatedTarget = missionRepository
                .findById(targetMissionId)
                .orElseThrow();

        assertEquals(
                targetMissionId,
                transferredNinja.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedSource.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedTarget.getStatus()
        );
    }

    @Test
    void shouldRecordHistoryWhenCompletingMission() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com histórico",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja qualificado",
                "historico.ninja.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Ninja não qualificado",
                "historico.ninja.d@example.com",
                22,
                Rank.D
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.assignMission(ninja1Id, missionId);
        ninjaMissionService.assignMission(ninja2Id, missionId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.completeMission(missionId);

        entityManager.flush();
        entityManager.clear();

        // ASSERT
        List<MissionHistoryModel> histories =
                missionHistoryRepository.findAll();

        MissionHistoryModel history = histories.stream()
                .filter(h -> h.getMissionId().equals(missionId))
                .findFirst()
                .orElseThrow();

        assertEquals("Missão com histórico", history.getMissionName());
        assertEquals(Rank.B, history.getMissionRank());
        assertNotNull(history.getCompletedAt());

        assertEquals(2, history.getParticipants().size());

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(ninja1Id)
                                && participant.getNinjaName().equals("Ninja qualificado")
                                && participant.getNinjaRank() == Rank.A));

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(ninja2Id)
                                && participant.getNinjaName().equals("Ninja não qualificado")
                                && participant.getNinjaRank() == Rank.D));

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
    }

    @Test
    void shouldNotRecordHistoryWhenMissionIsNotInProgress() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão disponível sem conclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missionId = mission.getId();

        long historiesCountBefore =
                missionHistoryRepository.count();

        // ACT + ASSERT
        assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missionId)
        );

        entityManager.flush();
        entityManager.clear();

        // ASSERT
        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        assertEquals(
                historiesCountBefore,
                missionHistoryRepository.count()
        );
    }

    @Test
    void shouldQueryNinjaHistoryWithAllParticipants() {
        // ARRANGE
        MissionModel mission = createMission(
                "Proteção da Vila da Folha",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel naruto = createNinja(
                "Naruto",
                "naruto.consulta.historico@example.com",
                25,
                Rank.A
        );

        NinjaModel sakura = createNinja(
                "Sakura",
                "sakura.consulta.historico@example.com",
                22,
                Rank.C
        );

        Long missionId = mission.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        ninjaMissionService.assignMission(narutoId, missionId);
        ninjaMissionService.assignMission(sakuraId, missionId);

        // ACT
        ninjaMissionService.completeMission(missionId);

        entityManager.flush();
        entityManager.clear();

        List<MissionHistoryModel> histories =
                missionHistoryRepository
                        .findByNinjaIdWithParticipants(narutoId);

        // ASSERT
        MissionHistoryModel history = histories.stream()
                .filter(h -> h.getMissionId().equals(missionId))
                .findFirst()
                .orElseThrow();

        assertEquals(
                "Proteção da Vila da Folha",
                history.getMissionName()
        );

        assertEquals(Rank.B, history.getMissionRank());

        assertEquals(2, history.getParticipants().size());

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(narutoId)));

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(sakuraId)));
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

    private Long getNonExistentNinjaId() {
        Long id = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(id));

        return id;
    }

    private Long getNonExistentMissionId() {
        Long id = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(id));

        return id;
    }
}
