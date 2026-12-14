package lucassena.ninjamanagement.ninjamission;

import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.missionhistory.MissionHistoryService;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NinjaMissionHistoryFailureTest {

    @Autowired
    private NinjaMissionService ninjaMissionService;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private NinjaRepository ninjaRepository;

    @MockitoBean
    private MissionHistoryService missionHistoryService;

    @Test
    void shouldNotCompleteMissionWhenHistoryRecordingFails() {
        // ARRANGE
        MissionModel mission = new MissionModel();
        mission.setName("Missão com falha no histórico");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.IN_PROGRESS);
        mission = missionRepository.saveAndFlush(mission);

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja de teste");
        ninja.setEmail("ninja.falha.historico@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.A);
        ninja.setMission(mission);
        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missionId = mission.getId();
        Long ninjaId = ninja.getId();

        doThrow(new IllegalStateException("Falha ao registrar histórico"))
                .when(missionHistoryService)
                .recordCompletedMission(any(), anyList());

        // ACT + ASSERT
        assertThrows(
                IllegalStateException.class,
                () -> ninjaMissionService.completeMission(missionId)
        );

        verify(missionHistoryService)
                .recordCompletedMission(any(), anyList());

        // Since the failure occurs before committing changes:
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missionId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                missionId,
                ninjaRepository.findById(ninjaId)
                        .orElseThrow()
                        .getMission()
                        .getId()
        );
    }
}
