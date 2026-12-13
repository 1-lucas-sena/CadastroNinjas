
package lucassena.ninjamanagement.missionhistory;

import lucassena.ninjamanagement.util.Rank;

import java.time.OffsetDateTime;
import java.util.List;

public record MissionHistoryResponseDTO(
        Long id,
        Long missionId,
        String missionName,
        Rank missionRank,
        OffsetDateTime completedAt,
        List<MissionHistoryNinjaResponseDTO> participants
) {
}
