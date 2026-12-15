package lucassena.ninjamanagement.mission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lucassena.ninjamanagement.util.Rank;

public record MissionRequestDTO(
        @NotBlank(message = "Nome é obrigatório")
        @Size(min = 3, max = 100,
                message = "Nome deve ter entre 3 e 100 caracteres")
        String name,

        @NotNull(message = "Rank é obrigatório")
        Rank rank
) {
}
