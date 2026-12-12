
package lucassena.ninjamanagement.mission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper objectMapper;

    @Autowired
    private NinjaRepository ninjaRepository;


    @Test
    void deveListarMissoesComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao1 = criarMissao(
                "Missão de resgate",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        MissionModel missao2 = criarMissao(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.INACTIVE
        );

        // ACT + ASSERT
        mockMvc.perform(get("/missions"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.content.length()").value(2))


// Conferir a primeira missão pelo ID
                .andExpect(jsonPath(
                        "$.content[?(@.id == " + missao1.getId() + ")].name"
                ).value(org.hamcrest.Matchers.hasItem("Missão de resgate")))

// Conferir a segunda missão pelo ID
                .andExpect(jsonPath(
                        "$.content[?(@.id == " + missao2.getId() + ")].name"
                ).value(org.hamcrest.Matchers.hasItem("Missão de reconhecimento")))


                // Conferir paginação padrão
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(1));
    }


    @Test
    void devePaginarMissoesComOrdenacaoPorNome() throws Exception {

        // ARRANGE
        criarMissao(
                "Missão Zeta",
                Rank.S,
                MissionStatus.AVAILABLE
        );

        criarMissao(
                "Missão Alfa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        criarMissao(
                "Missão Beta",
                Rank.A,
                MissionStatus.IN_PROGRESS
        );

        // ACT + ASSERT - Primeira página
        mockMvc.perform(get("/missions")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].name").value("Missão Alfa"))
                .andExpect(jsonPath("$.content[1].name").value("Missão Beta"))
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));

        // ACT + ASSERT - Segunda página
        mockMvc.perform(get("/missions")
                        .param("page", "1")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Missão Zeta"))
                .andExpect(jsonPath("$.page.number").value(1))
                .andExpect(jsonPath("$.page.size").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3))
                .andExpect(jsonPath("$.page.totalPages").value(2));
    }


    @Test
    void deveRetornarListaVaziaQuandoNaoExistiremMissoes() throws Exception {

        // ARRANGE
        assertEquals(0, missionRepository.count());

        // ACT + ASSERT
        mockMvc.perform(get("/missions"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10))
                .andExpect(jsonPath("$.page.totalElements").value(0))
                .andExpect(jsonPath("$.page.totalPages").value(0));
    }


    @Test
    void deveBuscarMissaoPorIdComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de proteção",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", missaoId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name")
                        .value("Missão de proteção"))
                .andExpect(jsonPath("$.rank").value("A"))
                    .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void naoDeveBuscarMissaoPorIdInexistente() throws Exception {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        get("/missions/{id}", missaoIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Verificar que nenhum registro foi criado
        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }


    @Test
    void deveCriarMissaoComStatus201() throws Exception {

        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de resgate",
                Rank.B
        );

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Missão de resgate"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                quantidadeAntes + 1,
                missionRepository.count()
        );

        MissionModel missaoSalva = missionRepository.findAll()
                .stream()
                .filter(missao ->
                        missao.getName().equals("Missão de resgate"))
                .findFirst()
                .orElseThrow();

        assertEquals(Rank.B, missaoSalva.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                missaoSalva.getStatus()
        );
    }

    @Test
    void deveCriarMissaoRankSComStatusInicialDisponivel() throws Exception {

        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de alto risco",
                Rank.S
        );

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Missão de alto risco"))
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository.findAll()
                .stream()
                .filter(missao ->
                        missao.getName().equals("Missão de alto risco"))
                .findFirst()
                .orElseThrow();

        assertEquals(Rank.S, missaoSalva.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                missaoSalva.getStatus()
        );
    }

    @Test
    void naoDeveCriarMissaoSemCamposObrigatorios() throws Exception {

        // ARRANGE
        String json = "{}";

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.rank").exists());

        // ASSERT - Nenhuma missão deve ser criada
        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }

    @Test
    void naoDeveCriarMissaoComNomeInvalido() throws Exception {

        // ARRANGE
        MissionRequestDTO dto = new MissionRequestDTO(
                "AB",
                Rank.A
        );

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        post("/missions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name")
                        .value("Nome deve ter entre 3 e 100 caracteres"));

        // ASSERT - Verificar que nada foi persistido
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }


    @Test
    void deveAtualizarMissaoComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão original",
                Rank.D,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão atualizada",
                Rank.A
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missaoId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name").value("Missão atualizada"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals("Missão atualizada", missaoAtualizada.getName());
        assertEquals(Rank.A, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveAtualizarMissaoInexistente() throws Exception {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(missaoIdInexistente));

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão inexistente",
                Rank.B
        );

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missaoIdInexistente)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isNotFound());

        // ASSERT - Confirmar que nada foi criado
        entityManager.flush();
        entityManager.clear();

        assertEquals(quantidadeAntes, missionRepository.count());
        assertFalse(missionRepository.existsById(missaoIdInexistente));
    }

    @Test
    void naoDeveAtualizarMissaoComDadosInvalidos() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão original",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "AB",
                null
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missaoId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message")
                        .value("Erro de validação"))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.rank").exists());

        // ASSERT - Garantir que nada foi alterado
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals("Missão original", missaoSalva.getName());
        assertEquals(Rank.B, missaoSalva.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                missaoSalva.getStatus()
        );
    }

    @Test
    void deveIniciarMissaoAoDiminuirRankExigidoViaHttp() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de rank alto",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("controller.diminuir.rank@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.B);
        ninja.setMission(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência reduzida",
                Rank.C
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missaoId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name")
                        .value("Missão com exigência reduzida"))
                .andExpect(jsonPath("$.rank").value("C"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(Rank.C, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missaoAtualizada.getStatus()
        );

        // O vínculo deve ser preservado
        assertNotNull(ninjaAtualizado.getMission());
        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );
    }

    @Test
    void deveDisponibilizarMissaoAoAumentarRankExigidoViaHttp() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de exigência baixa",
                Rank.C,
                MissionStatus.IN_PROGRESS
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Rank B");
        ninja.setEmail("controller.aumentar.rank@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.B);
        ninja.setMission(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência maior",
                Rank.A
        );

        // ACT + ASSERT
        mockMvc.perform(
                        put("/missions/{id}", missaoId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(dto))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name")
                        .value("Missão com exigência maior"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(Rank.A, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        // O ninja continua vinculado à missão
        assertNotNull(ninjaAtualizado.getMission());
        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );
    }


    @Test
    void deveExcluirMissaoSemNinjasComStatus204() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        long quantidadeAntes = missionRepository.count();

        assertTrue(missionRepository.existsById(missaoId));
        assertFalse(ninjaRepository.existsByMission_Id(missaoId));

        // ACT + ASSERT
        mockMvc.perform(delete("/missions/{id}", missaoId))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // ASSERT - Confirmar exclusão no banco
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoId));

        assertEquals(
                quantidadeAntes - 1,
                missionRepository.count()
        );
    }

    @Test
    void naoDeveExcluirMissaoComNinjaVinculado() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com ninja vinculado",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setName("Ninja Vinculado");
        ninja.setEmail("exclusao.controller@example.com");
        ninja.setAge(25);
        ninja.setRank(Rank.D);
        ninja.setMission(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(delete("/missions/{id}", missaoId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Não é possível excluir uma missão que possui ninjas vinculados"
                ));

        // ASSERT - Confirmar que nada foi excluído
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoSalva.getStatus()
        );

        assertNotNull(ninjaSalvo.getMission());
        assertEquals(
                missaoId,
                ninjaSalvo.getMission().getId()
        );

        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }

    @Test
    void naoDeveExcluirMissaoInexistente() throws Exception {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(missaoIdInexistente));

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/missions/{id}", missaoIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Nenhum registro deve ser excluído
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );
    }


    @Test
    void deveAtivarMissaoInativaComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para ativação",
                Rank.B,
                MissionStatus.INACTIVE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name")
                        .value("Missão para ativação"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status")
                        .value("AVAILABLE"));

        // ASSERT - Confirmar persistência no banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtivada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtivada.getStatus()
        );

        assertEquals("Missão para ativação", missaoAtivada.getName());
        assertEquals(Rank.B, missaoAtivada.getRank());
    }

    @Test
    void naoDeveAtivarMissaoJaDisponivel() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão já disponível",
                Rank.C,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missaoId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Só é possível ativar uma missão inativa"));

        // ASSERT - Confirmar que o status não mudou
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoSalva.getStatus()
        );

        assertEquals("Missão já disponível", missaoSalva.getName());
        assertEquals(Rank.C, missaoSalva.getRank());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"IN_PROGRESS", "COMPLETED"}
    )
    void naoDeveAtivarMissaoEmAndamentoOuConcluida(
            MissionStatus statusInicial) throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com ativação proibida",
                Rank.A,
                statusInicial
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missions/{id}/activate", missaoId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Só é possível ativar uma missão inativa"));

        // ASSERT - Confirmar que o status foi preservado
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(statusInicial, missaoSalva.getStatus());
        assertEquals(
                "Missão com ativação proibida",
                missaoSalva.getName()
        );
        assertEquals(Rank.A, missaoSalva.getRank());
    }

    @Test
    void naoDeveAtivarMissaoInexistente() throws Exception {

        // ARRANGE - Encontrar um ID inexistente
        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT - Tentar ativar missão inexistente
        mockMvc.perform(
                        patch("/missions/{id}/activate", missaoIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT - Confirmar que nada foi alterado
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );

        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }


    @Test
    void deveRetornarContratoJsonCorretoAoConsultarMissao()
            throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", missaoId))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name")
                        .value("Missão de reconhecimento"))
                .andExpect(jsonPath("$.name").isString())
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.rank").isString())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.status").isString());
    }

    @Test
    void naoDeveConsultarMissaoComIdEmFormatoInvalido()
            throws Exception {

        // ARRANGE
        String idInvalido = "abc";

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        mockMvc.perform(get("/missions/{id}", idInvalido))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));

        // ASSERT
        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }
















    // METODO AUXILIAR
    private MissionModel criarMissao(
            String nome,
            Rank rank,
            MissionStatus status) {

        MissionModel missao = new MissionModel();

        missao.setName(nome);
        missao.setRank(rank);
        missao.setStatus(status);

        return missionRepository.saveAndFlush(missao);
    }


    @Test
    void deveRetornar400QuandoOrdenacaoDeMissoesForInvalida() throws Exception {

        // ACT + ASSERT
        mockMvc.perform(get("/missions")
                        .param("sort", "campoInexistente,asc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message")
                        .value("Campo de ordenação inválido: campoInexistente"));
    }


    @Test
    void deveLimitarPaginacaoDeMissoesA50Registros() throws Exception {

        // ACT + ASSERT
        mockMvc.perform(get("/missions")
                        .param("page", "0")
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(50));
    }


}
