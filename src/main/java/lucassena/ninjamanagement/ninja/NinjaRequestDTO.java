package lucassena.ninjamanagement.ninja;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lucassena.ninjamanagement.util.Rank;

public record NinjaRequestDTO(
        @NotBlank(message = "Nome é obrigatório")
        @Size(min = 3, max = 100,
                message = "Nome deve ter entre 3 e 100 caracteres")
        String name,

        @NotBlank(message = "Email é obrigatório")
        @Email(message = "Email deve ser válido")
        String email,

        @NotNull(message = "Idade é obrigatória")
        @Positive(message = "Idade deve ser maior que zero")
        Integer age,

        @NotNull(message = "Rank é obrigatório")
        Rank rank
) {
}
