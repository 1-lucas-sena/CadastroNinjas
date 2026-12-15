package lucassena.ninjamanagement.ninja;

import lucassena.ninjamanagement.util.Rank;

public record NinjaResponseDTO(
        Long id,
        String name,
        String email,
        Integer age,
        Rank rank,
        Long missionId
) {
}
