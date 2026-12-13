
package lucassena.ninjamanagement.missionhistory;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.ninjamission.NinjaMissionService;
import lucassena.ninjamanagement.util.Rank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissionHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private NinjaMissionService ninjaMissionService;

    @Autowired
    private MissionHistoryRepository missionHistoryRepository;

    @Autowired
    private EntityManager entityManager;

    // =====================================================
    // 1. LISTAR HISTÓRICOS COM REGISTROS
    // =====================================================

    @Test
    void deveListarHistoricosComParticipantes() throws Exception {

        MissionModel missao = criarMissao(
                "Proteção da Vila da Folha",
                Rank.B
        );

        NinjaModel naruto = criarNinja(
                "Naruto",
                "naruto.controller.lista@example.com",
                Rank.A
        );

        NinjaModel sakura = criarNinja(
                "Sakura",
                "sakura.controller.lista@example.com",
                Rank.C
        );

        Long missaoId = missao.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        concluirMissao(missaoId, List.of(narutoId, sakuraId));

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/mission-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.missionId == %s)]",
                        missaoId).exists())
                .andExpect(jsonPath("$[?(@.missionName == 'Proteção da Vila da Folha')]")
                        .exists());

        MissionHistoryModel historico =
                buscarHistoricoDaMissao(missaoId);

        mockMvc.perform(get("/mission-history/{id}", historico.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missaoId))
                .andExpect(jsonPath("$.missionName")
                        .value("Proteção da Vila da Folha"))
                .andExpect(jsonPath("$.missionRank").value("B"))
                .andExpect(jsonPath("$.completedAt").exists())
                .andExpect(jsonPath("$.participants.length()").value(2));
    }

    // =====================================================
    // 2. LISTAR HISTÓRICO VAZIO
    // =====================================================

    @Test
    void deveRetornarListaVaziaQuandoNaoExistemHistoricos()
            throws Exception {

        assertEquals(0, missionHistoryRepository.count());

        mockMvc.perform(get("/mission-history"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // =====================================================
    // 3. CONSULTAR HISTÓRICO POR ID
    // =====================================================

    @Test
    void deveConsultarHistoricoPorId() throws Exception {

        MissionModel missao = criarMissao(
                "Resgatar pergaminho",
                Rank.A
        );

        NinjaModel ninja = criarNinja(
                "Kakashi",
                "kakashi.controller.id@example.com",
                Rank.S
        );

        concluirMissao(missao.getId(), List.of(ninja.getId()));

        entityManager.flush();
        entityManager.clear();

        MissionHistoryModel historico =
                buscarHistoricoDaMissao(missao.getId());

        mockMvc.perform(get(
                        "/mission-history/{id}",
                        historico.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(historico.getId()))
                .andExpect(jsonPath("$.missionId")
                        .value(missao.getId()))
                .andExpect(jsonPath("$.missionName")
                        .value("Resgatar pergaminho"))
                .andExpect(jsonPath("$.missionRank").value("A"))
                .andExpect(jsonPath("$.participants.length()").value(1))
                .andExpect(jsonPath("$.participants[0].ninjaId")
                        .value(ninja.getId()))
                .andExpect(jsonPath("$.participants[0].ninjaName")
                        .value("Kakashi"))
                .andExpect(jsonPath("$.participants[0].ninjaRank")
                        .value("S"));
    }

    // =====================================================
    // 4. HISTÓRICO INEXISTENTE
    // =====================================================

    @Test
    void deveRetornar404QuandoHistoricoNaoExiste()
            throws Exception {

        mockMvc.perform(get("/mission-history/{id}", 999999999L))
                .andExpect(status().isNotFound());
    }

    // =====================================================
    // 5. CONSULTAR HISTÓRICO POR NINJA
    // =====================================================

    @Test
    void deveConsultarHistoricoPorNinjaComTodosOsParticipantes()
            throws Exception {

        MissionModel missao = criarMissao(
                "Defender a aldeia",
                Rank.B
        );

        NinjaModel naruto = criarNinja(
                "Naruto",
                "naruto.controller.ninja@example.com",
                Rank.A
        );

        NinjaModel sakura = criarNinja(
                "Sakura",
                "sakura.controller.ninja@example.com",
                Rank.C
        );

        Long missaoId = missao.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        concluirMissao(missaoId, List.of(narutoId, sakuraId));

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get(
                        "/ninjas/{id}/mission-history",
                        narutoId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].missionId")
                        .value(missaoId))
                .andExpect(jsonPath("$[0].missionName")
                        .value("Defender a aldeia"))
                .andExpect(jsonPath("$[0].participants.length()")
                        .value(2))
                .andExpect(jsonPath(
                        "$[0].participants[?(@.ninjaId == %s)]",
                        narutoId
                ).exists())
                .andExpect(jsonPath(
                        "$[0].participants[?(@.ninjaId == %s)]",
                        sakuraId
                ).exists());
    }

    // =====================================================
    // 6. NINJA SEM HISTÓRICO
    // =====================================================

    @Test
    void deveRetornarListaVaziaQuandoNinjaNaoPossuiHistorico()
            throws Exception {

        NinjaModel ninja = criarNinja(
                "Ninja sem missões",
                "ninja.sem.historico.controller@example.com",
                Rank.D
        );

        mockMvc.perform(get(
                        "/ninjas/{id}/mission-history",
                        ninja.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // =====================================================
    // MÉTODOS AUXILIARES
    // =====================================================

    private MissionModel criarMissao(String nome, Rank rank) {

        MissionModel missao = new MissionModel();
        missao.setName(nome);
        missao.setRank(rank);
        missao.setStatus(MissionStatus.AVAILABLE);

        return missionRepository.saveAndFlush(missao);
    }

    private NinjaModel criarNinja(
            String nome,
            String email,
            Rank rank) {

        NinjaModel ninja = new NinjaModel();
        ninja.setName(nome);
        ninja.setEmail(email);
        ninja.setAge(25);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

    private void concluirMissao(
            Long missaoId,
            List<Long> ninjaIds) {

        for (Long ninjaId : ninjaIds) {
            ninjaMissionService.assignMission(ninjaId, missaoId);
        }

        ninjaMissionService.completeMission(missaoId);
    }

    private MissionHistoryModel buscarHistoricoDaMissao(
            Long missaoId) {

        return missionHistoryRepository
                .findAllWithParticipants()
                .stream()
                .filter(history ->
                        history.getMissionId().equals(missaoId))
                .findFirst()
                .orElseThrow();
    }
}
