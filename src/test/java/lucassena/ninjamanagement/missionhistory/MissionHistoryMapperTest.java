package lucassena.ninjamanagement.missionhistory;

import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MissionHistoryMapperTest {

    private MissionHistoryMapper mapper;

    private MissionHistoryModel history;

    private OffsetDateTime completedAt;

    @BeforeEach
    void setUp() {
        mapper = new MissionHistoryMapper();

        completedAt = OffsetDateTime.of(
                2026, 12, 12,
                20, 30, 0, 0,
                ZoneOffset.UTC
        );

        history = new MissionHistoryModel();
        history.setId(1L);
        history.setMissionId(10L);
        history.setMissionName("Proteger a Vila da Folha");
        history.setMissionRank(Rank.B);
        history.setCompletedAt(completedAt);
    }

    @Test
    void shouldMapMissionHistoryWithParticipants() {
        // ARRANGE
        MissionHistoryNinjaModel naruto =
                createParticipant(20L, "Naruto", Rank.A);

        MissionHistoryNinjaModel sakura =
                createParticipant(21L, "Sakura", Rank.C);

        history.setParticipants(
                new ArrayList<>(List.of(naruto, sakura))
        );

        // ACT
        MissionHistoryResponseDTO response = mapper.map(history);

        // ASSERT
        assertEquals(1L, response.id());
        assertEquals(10L, response.missionId());
        assertEquals("Proteger a Vila da Folha", response.missionName());
        assertEquals(Rank.B, response.missionRank());
        assertEquals(completedAt, response.completedAt());

        assertEquals(2, response.participants().size());

        assertTrue(response.participants().stream()
                .anyMatch(participant ->
                        participant.ninjaId().equals(20L)
                                && participant.ninjaName().equals("Naruto")
                                && participant.ninjaRank() == Rank.A));

        assertTrue(response.participants().stream()
                .anyMatch(participant ->
                        participant.ninjaId().equals(21L)
                                && participant.ninjaName().equals("Sakura")
                                && participant.ninjaRank() == Rank.C));
    }

    @Test
    void shouldMapMissionHistoryWithoutParticipants() {
        // ARRANGE
        history.setParticipants(new ArrayList<>());

        // ACT
        MissionHistoryResponseDTO response = mapper.map(history);

        // ASSERT
        assertNotNull(response.participants());
        assertTrue(response.participants().isEmpty());
        assertEquals(10L, response.missionId());
    }

    @Test
    void shouldPreserveOriginalHistoricalData() {
        // ARRANGE
        MissionHistoryNinjaModel naruto =
                createParticipant(20L, "Naruto", Rank.A);

        history.setParticipants(
                new ArrayList<>(List.of(naruto))
        );

        // ACT
        MissionHistoryResponseDTO response = mapper.map(history);

        // Mutate original objects after mapping
        history.setMissionName("Nome alterado");
        history.setMissionRank(Rank.S);

        naruto.setNinjaName("Outro nome");
        naruto.setNinjaRank(Rank.D);

        // ASSERT
        assertEquals(
                "Proteger a Vila da Folha",
                response.missionName()
        );

        assertEquals(Rank.B, response.missionRank());
        assertEquals(completedAt, response.completedAt());

        assertEquals(20L, response.participants().get(0).ninjaId());
        assertEquals("Naruto", response.participants().get(0).ninjaName());
        assertEquals(Rank.A, response.participants().get(0).ninjaRank());
    }

    private MissionHistoryNinjaModel createParticipant(
            Long ninjaId,
            String name,
            Rank rank) {
        MissionHistoryNinjaModel participant =
                new MissionHistoryNinjaModel();

        participant.setHistory(history);
        participant.setNinjaId(ninjaId);
        participant.setNinjaName(name);
        participant.setNinjaRank(rank);

        return participant;
    }
}
