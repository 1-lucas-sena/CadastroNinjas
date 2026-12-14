package lucassena.ninjamanagement.missionhistory;

import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MissionHistoryServiceTest {

    @Mock
    private MissionHistoryRepository missionHistoryRepository;

    @Mock
    private MissionHistoryMapper missionHistoryMapper;

    @InjectMocks
    private MissionHistoryService missionHistoryService;

    private MissionModel mission;

    @BeforeEach
    void setUp() {
        mission = new MissionModel();
        mission.setId(1L);
        mission.setName("Proteger a Vila da Folha");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.IN_PROGRESS);
    }

    // =========================
    // MISSION RECORDING
    // =========================

    @Test
    void shouldRecordCompletedMissionData() {
        missionHistoryService.recordCompletedMission(
                mission, List.of());

        ArgumentCaptor<MissionHistoryModel> captor =
                ArgumentCaptor.forClass(MissionHistoryModel.class);

        verify(missionHistoryRepository).save(captor.capture());

        MissionHistoryModel history = captor.getValue();

        assertEquals(1L, history.getMissionId());
        assertEquals("Proteger a Vila da Folha", history.getMissionName());
        assertEquals(Rank.B, history.getMissionRank());
        assertNotNull(history.getCompletedAt());
        assertFalse(history.getCompletedAt().isAfter(OffsetDateTime.now()));
    }

    // =========================
    // PARTICIPANTS
    // =========================

    @Test
    void shouldRecordAllAssignedNinjasRegardlessOfRank() {
        NinjaModel naruto = createNinja(
                10L, "Naruto", Rank.A);

        NinjaModel sakura = createNinja(
                11L, "Sakura", Rank.C);

        missionHistoryService.recordCompletedMission(
                mission, List.of(naruto, sakura));

        ArgumentCaptor<MissionHistoryModel> captor =
                ArgumentCaptor.forClass(MissionHistoryModel.class);

        verify(missionHistoryRepository).save(captor.capture());

        MissionHistoryModel history = captor.getValue();

        assertEquals(2, history.getParticipants().size());

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(10L)
                                && participant.getNinjaName().equals("Naruto")
                                && participant.getNinjaRank() == Rank.A
                                && participant.getHistory() == history));

        assertTrue(history.getParticipants().stream()
                .anyMatch(participant ->
                        participant.getNinjaId().equals(11L)
                                && participant.getNinjaName().equals("Sakura")
                                && participant.getNinjaRank() == Rank.C
                                && participant.getHistory() == history));
    }

    // =========================
    // DATA PRESERVATION
    // =========================

    @Test
    void shouldPreserveHistoricalDataAfterOriginalDataChanges() {
        NinjaModel naruto = createNinja(
                10L, "Naruto", Rank.A);

        missionHistoryService.recordCompletedMission(
                mission, List.of(naruto));

        ArgumentCaptor<MissionHistoryModel> captor =
                ArgumentCaptor.forClass(MissionHistoryModel.class);

        verify(missionHistoryRepository).save(captor.capture());

        MissionHistoryModel history = captor.getValue();

        mission.setName("Missão alterada");
        mission.setRank(Rank.S);

        naruto.setName("Naruto atualizado");
        naruto.setRank(Rank.S);

        assertEquals(
                "Proteger a Vila da Folha",
                history.getMissionName());

        assertEquals(Rank.B, history.getMissionRank());

        MissionHistoryNinjaModel participant =
                history.getParticipants().get(0);

        assertEquals("Naruto", participant.getNinjaName());
        assertEquals(Rank.A, participant.getNinjaRank());
        assertEquals(10L, participant.getNinjaId());
    }

    // =========================
    // EMPTY LIST
    // =========================

    @Test
    void shouldRecordMissionWithoutParticipants() {
        missionHistoryService.recordCompletedMission(
                mission, List.of());

        ArgumentCaptor<MissionHistoryModel> captor =
                ArgumentCaptor.forClass(MissionHistoryModel.class);

        verify(missionHistoryRepository).save(captor.capture());

        MissionHistoryModel history = captor.getValue();

        assertNotNull(history.getParticipants());
        assertTrue(history.getParticipants().isEmpty());
        assertEquals(1L, history.getMissionId());
    }

    // =========================
    // HELPER METHODS
    // =========================

    private NinjaModel createNinja(
            Long id, String name, Rank rank) {
        NinjaModel ninja = new NinjaModel();
        ninja.setId(id);
        ninja.setName(name);
        ninja.setRank(rank);

        return ninja;
    }
}
