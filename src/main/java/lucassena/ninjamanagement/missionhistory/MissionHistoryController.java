
package lucassena.ninjamanagement.missionhistory;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping
@Tag(
        name = "Histórico de Missões",
        description = "Consulta ao histórico das missões concluídas e seus participantes."
)
public class MissionHistoryController {

    private final MissionHistoryService missionHistoryService;

    public MissionHistoryController(
            MissionHistoryService missionHistoryService) {

        this.missionHistoryService = missionHistoryService;
    }

    @Operation(
            summary = "Listar histórico de missões",
            description = "Lista todas as missões concluídas, da mais recente "
                    + "para a mais antiga, incluindo os ninjas participantes."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Histórico consultado com sucesso. "
                    + "Retorna uma lista vazia quando não há registros."
    )
    @GetMapping("/mission-history")
    public ResponseEntity<List<MissionHistoryResponseDTO>> findAllHistory() {

        return ResponseEntity.ok(
                missionHistoryService.findAllHistory()
        );
    }

    @Operation(
            summary = "Consultar histórico por ID",
            description = "Consulta um registro histórico específico, "
                    + "incluindo os dados da missão e dos ninjas participantes."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Histórico encontrado."
    )
    @ApiResponse(
            responseCode = "404",
            description = "Histórico de missão não encontrado."
    )
    @GetMapping("/mission-history/{id}")
    public ResponseEntity<MissionHistoryResponseDTO> findHistoryById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                missionHistoryService.findHistoryById(id)
        );
    }

    @Operation(
            summary = "Consultar histórico de um ninja",
            description = "Lista as missões concluídas das quais o ninja "
                    + "participou, incluindo todos os participantes de "
                    + "cada missão. A consulta utiliza o identificador "
                    + "original do ninja, mesmo que seu cadastro tenha "
                    + "sido excluído posteriormente."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Consulta realizada com sucesso. "
                    + "Retorna uma lista vazia quando o ninja "
                    + "não possui participações registradas."
    )
    @GetMapping("/ninjas/{id}/mission-history")
    public ResponseEntity<List<MissionHistoryResponseDTO>> findHistoryByNinjaId(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                missionHistoryService.findHistoryByNinjaId(id)
        );
    }
}
