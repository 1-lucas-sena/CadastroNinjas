
package lucassena.ninjamanagement.mission;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lucassena.ninjamanagement.util.Rank;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MissionResponseDTO {

    private Long id;
    private String name;
    private Rank rank;
    private MissionStatus status;
}
