
package lucassena.ninjamanagement.missionhistory;

import lucassena.ninjamanagement.util.Rank;

public record MissionHistoryNinjaResponseDTO(
        Long ninjaId,
        String ninjaName,
        Rank ninjaRank
) {
}
