package lucassena.ninjamanagement.missionstatus;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MissionStatusServiceTest {

    @Autowired
    private MissionStatusService missionStatusService;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldConsiderNinjaQualifiedWhenRankIsHigher() {
        // ARRANGE - Create Rank A ninja
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.A);

        // Create mission requiring Rank B
        MissionModel mission = new MissionModel();
        mission.setRank(Rank.B);

        // ACT - Check qualification
        boolean qualified = missionStatusService
                .isNinjaQualifiedForMission(ninja, mission);

        // ASSERT - Ninja should be qualified
        assertTrue(qualified);
    }

    @Test
    void shouldConsiderNinjaQualifiedWhenRankIsEqual() {
        // ARRANGE - Create Rank B ninja
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.B);

        // Create mission requiring Rank B
        MissionModel mission = new MissionModel();
        mission.setRank(Rank.B);

        // ACT - Check qualification
        boolean qualified = missionStatusService
                .isNinjaQualifiedForMission(ninja, mission);

        // ASSERT - Equal rank is also sufficient
        assertTrue(qualified);
    }

    @Test
    void shouldNotConsiderNinjaQualifiedWhenRankIsLower() {
        // ARRANGE - Create Rank D ninja
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.D);

        // Create mission requiring Rank A
        MissionModel mission = new MissionModel();
        mission.setRank(Rank.A);

        // ACT - Check qualification
        boolean qualified = missionStatusService
                .isNinjaQualifiedForMission(ninja, mission);

        // ASSERT - Ninja does not have a high enough rank
        assertFalse(qualified);
    }

    @Test
    void shouldStartMissionWhenQualifiedNinjaExists() {
        // ARRANGE - Create available mission
        MissionModel mission = createMission(
                "Missão com ninja qualificado",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja qualificado",
                "status.qualificado@example.com",
                Rank.A
        );

        Long missionId = mission.getId();

        // Assign ninja directly to mission
        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        // ACT - Reevaluate status
        missionStatusService.reevaluateStatus(mission);

        // ASSERT - Query database again
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldKeepMissionAvailableWhenNoNinjaIsQualified() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão sem ninja qualificado",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = createNinja(
                "Ninja não qualificado",
                "status.naoqualificado@example.com",
                Rank.D
        );

        Long missionId = mission.getId();

        // Assign unqualified ninja
        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        // ACT
        missionStatusService.reevaluateStatus(mission);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Ninja remains assigned even without qualification
        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldMakeMissionAvailableWhenNoNinjasAreAssigned() {
        // ARRANGE - Create mission initially in progress
        MissionModel mission = createMission(
                "Missão sem ninjas",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        Long missionId = mission.getId();

        // Confirm no ninjas are assigned
        assertFalse(ninjaRepository.existsByMission_Id(missionId));

        // ACT - Reevaluate status
        missionStatusService.reevaluateStatus(mission);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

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
    void shouldPreserveInactiveMissionStatus() {
        // ARRANGE - Create inactive mission
        MissionModel mission = createMission(
                "Missão inativa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        NinjaModel ninja = createNinja(
                "Ninja qualificado",
                "status.inativa@example.com",
                Rank.A
        );

        Long missionId = mission.getId();

        // Assign directly to test status protection
        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        // ACT - Try to reevaluate inactive mission
        missionStatusService.reevaluateStatus(mission);

        // ASSERT - Re-query database
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.INACTIVE,
                updatedMission.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldPreserveCompletedMissionStatus() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão concluída",
                Rank.B,
                MissionStatus.COMPLETED
        );

        NinjaModel ninja = createNinja(
                "Ninja qualificado",
                "status.concluida@example.com",
                Rank.A
        );

        Long missionId = mission.getId();

        // Assign directly to test protection
        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        // ACT
        missionStatusService.reevaluateStatus(mission);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.COMPLETED,
                updatedMission.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missionId));
    }

    @Test
    void shouldStartMissionWhenAtLeastOneNinjaIsQualified() {
        // ARRANGE
        MissionModel mission = createMission(
                "Missão com múltiplos ninjas",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = createNinja(
                "Ninja Rank D",
                "status.multiplo.d@example.com",
                Rank.D
        );

        NinjaModel ninja2 = createNinja(
                "Ninja Rank C",
                "status.multiplo.c@example.com",
                Rank.C
        );

        NinjaModel ninja3 = createNinja(
                "Ninja Rank A",
                "status.multiplo.a@example.com",
                Rank.A
        );

        Long missionId = mission.getId();

        // Assign all three ninjas
        ninja1.setMission(mission);
        ninja2.setMission(mission);
        ninja3.setMission(mission);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);
        ninjaRepository.saveAndFlush(ninja3);

        // ACT - Reevaluate status
        missionStatusService.reevaluateStatus(mission);

        // ASSERT - Query database again
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertEquals(
                3,
                ninjaRepository.findByMission_Id(missionId).size()
        );
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void shouldNotReevaluateStatusWithoutActiveTransaction() {
        // ARRANGE - Create mission only in memory
        MissionModel mission = new MissionModel();
        mission.setName("Missão sem transação");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.AVAILABLE);

        // ACT + ASSERT - Verify transaction requirement
        assertThrows(
                IllegalTransactionStateException.class,
                () -> missionStatusService.reevaluateStatus(mission)
        );

        // Status must not have been changed
        assertEquals(
                MissionStatus.AVAILABLE,
                mission.getStatus()
        );
    }

    @Test
    void shouldKeepMissionInProgressWhenQualifiedNinjaExists() {
        // ARRANGE - Create mission in progress
        MissionModel mission = createMission(
                "Missão em andamento com ninja qualificado",
                Rank.B,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = createNinja(
                "Ninja qualificado",
                "status.mantem.andamento@example.com",
                Rank.A
        );

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        // Assign ninja to mission
        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        // Confirm initial state
        assertEquals(
                MissionStatus.IN_PROGRESS,
                mission.getStatus()
        );

        // ACT - Reevaluate status
        missionStatusService.reevaluateStatus(mission);

        // ASSERT - Query database again
        entityManager.flush();
        entityManager.clear();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        // Mission stays in progress
        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        // Ninja remains assigned
        assertNotNull(updatedNinja.getMission());

        assertEquals(
                missionId,
                updatedNinja.getMission().getId()
        );
    }

    @Test
    void shouldMakeMissionAvailableWhenOnlyUnqualifiedNinjasRemain() {
        // ARRANGE - Create mission in progress
        MissionModel mission = createMission(
                "Missão sem qualificados restantes",
                Rank.A,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja1 = createNinja(
                "Ninja Rank D",
                "status.restante.d@example.com",
                Rank.D
        );

        NinjaModel ninja2 = createNinja(
                "Ninja Rank C",
                "status.restante.c@example.com",
                Rank.C
        );

        Long missionId = mission.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        // Assign unqualified ninjas
        ninja1.setMission(mission);
        ninja2.setMission(mission);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);

        // Confirm initial state
        assertEquals(
                MissionStatus.IN_PROGRESS,
                mission.getStatus()
        );

        assertEquals(
                2,
                ninjaRepository.findByMission_Id(missionId).size()
        );

        // ACT - Reevaluate status
        missionStatusService.reevaluateStatus(mission);

        // ASSERT - Query database again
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

        // Mission returns to available
        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Both ninjas remain assigned
        assertNotNull(updatedNinja1.getMission());
        assertNotNull(updatedNinja2.getMission());

        assertEquals(
                missionId,
                updatedNinja1.getMission().getId()
        );

        assertEquals(
                missionId,
                updatedNinja2.getMission().getId()
        );

        // Both assignments remain in database
        assertEquals(
                2,
                ninjaRepository.findByMission_Id(missionId).size()
        );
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
            Rank rank) {
        NinjaModel ninja = new NinjaModel();
        ninja.setName(name);
        ninja.setEmail(email);
        ninja.setAge(25);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }
}
