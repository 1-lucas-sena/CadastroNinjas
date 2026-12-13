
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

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
    void naoDeveConcluirMissaoQuandoRegistroHistoricoFalha() {

        // ARRANGE
        MissionModel missao = new MissionModel();
        missao.setName("Missão com falha no histórico");
        missao.setRank(Rank.B);
        missao.setStatus(MissionStatus.IN_PROGRESS);
        missao = missionRepository.saveAndFlush(missao);

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja de teste");
        ninja.setEmail("ninja.falha.historico@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.A);
        ninja.setMission(missao);
        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        doThrow(new IllegalStateException("Falha ao registrar histórico"))
                .when(missionHistoryService)
                .recordCompletedMission(any(), anyList());

        // ACT + ASSERT
        assertThrows(
                IllegalStateException.class,
                () -> ninjaMissionService.completeMission(missaoId)
        );

        verify(missionHistoryService)
                .recordCompletedMission(any(), anyList());

        // Como a falha ocorre antes das alterações:
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                missaoId,
                ninjaRepository.findById(ninjaId)
                        .orElseThrow()
                        .getMission()
                        .getId()
        );
    }
}
