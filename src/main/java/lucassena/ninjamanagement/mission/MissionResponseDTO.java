package lucassena.ninjamanagement.mission;

import lucassena.ninjamanagement.util.Rank;

public record MissionResponseDTO(
        Long id,
        String name,
        Rank rank,
        MissionStatus status
) {
}
