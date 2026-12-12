
package lucassena.ninjamanagement.mission;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springdoc.core.annotations.ParameterObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.media.Content;




@RestController
@RequestMapping("/missions")

@Tag(
        name = "Missões",
        description = "Operações de cadastro, consulta, atualização, exclusão e ativação de missões"
)

public class MissionController {

    private final MissionService missionService;

    public MissionController(MissionService missionService) {
        this.missionService = missionService;
    }

    // =========================
    // CONSULTAS
    // =========================

    @Operation(
            summary = "Listar missões",
            description = "Retorna uma lista paginada de missões, permitindo controlar a página, a quantidade de registros e a ordenação."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Missões listadas com sucesso"
            )
    })

    @GetMapping
    public ResponseEntity<Page<MissionResponseDTO>> listMissions(
            @ParameterObject
            @PageableDefault(size = 10, sort = "id") Pageable pageable) {

        Page<MissionResponseDTO> missions =
                missionService.listMissions(pageable);

        return ResponseEntity.ok(missions);
    }




    @Operation(
            summary = "Consultar missão por ID",
            description = "Retorna os dados de uma missão cadastrada a partir do seu identificador."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Missão encontrada"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Missão não encontrada",
                    content = @Content
            )
    })

    @GetMapping("/{id}")
    public ResponseEntity<MissionResponseDTO> getMissionById(
            @PathVariable Long id) {

        MissionResponseDTO mission =
                missionService.getMissionById(id);

        return ResponseEntity.ok(mission);
    }

    // =========================
    // CRUD
    // =========================

    @Operation(
            summary = "Cadastrar missão",
            description = "Cadastra uma nova missão, validando nome e rank. Toda missão é criada com status AVAILABLE."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "201",
                    description = "Missão cadastrada com sucesso"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Dados inválidos ou erro de validação",
                    content = @Content
            )
    })
    @PostMapping
    public ResponseEntity<MissionResponseDTO> createMission(
            @Valid @RequestBody MissionRequestDTO missionRequest) {

        MissionResponseDTO createdMission =
                missionService.createMission(missionRequest);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(createdMission);
    }

    @Operation(
            summary = "Atualizar missão",
            description = "Atualiza o nome e o rank de uma missão existente. Alterações no rank podem provocar a reavaliação automática do status da missão, conforme a qualificação dos ninjas vinculados."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Missão atualizada com sucesso"
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Dados inválidos ou erro de validação",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Missão não encontrada",
                    content = @Content
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<MissionResponseDTO> updateMission(
            @PathVariable Long id,
            @Valid @RequestBody MissionRequestDTO missionRequest) {

        MissionResponseDTO updatedMission =
                missionService.updateMission(id, missionRequest);

        return ResponseEntity.ok(updatedMission);
    }

    @Operation(
            summary = "Excluir missão",
            description = "Exclui uma missão cadastrada, desde que não possua ninjas vinculados."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "204",
                    description = "Missão excluída com sucesso",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Missão não encontrada",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Não é possível excluir uma missão que possui ninjas vinculados",
                    content = @Content
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMission(
            @PathVariable Long id) {

        missionService.deleteMission(id);

        return ResponseEntity.noContent().build();
    }

    // =========================
    // ATIVAÇÃO
    // =========================

    @Operation(
            summary = "Ativar missão",
            description = "Ativa uma missão com status INACTIVE, alterando seu status para AVAILABLE. Missões com outros status não podem ser ativadas."
    )
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "Missão ativada com sucesso"
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Missão não encontrada",
                    content = @Content
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "A missão não está inativa",
                    content = @Content
            )
    })
    @PatchMapping("/{id}/activate")
    public ResponseEntity<MissionResponseDTO> activateMission(
            @PathVariable Long id) {

        MissionResponseDTO activatedMission =
                missionService.activateMission(id);

        return ResponseEntity.ok(activatedMission);
    }
}
