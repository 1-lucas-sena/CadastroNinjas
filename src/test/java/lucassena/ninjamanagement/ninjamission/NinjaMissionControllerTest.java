
package lucassena.ninjamanagement.ninjamission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NinjaMissionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    // MÉTODOS AUXILIARES

    private NinjaModel criarNinja(
            String nome,
            String email,
            int idade,
            Rank rank) {

        NinjaModel ninja = new NinjaModel();
        ninja.setName(nome);
        ninja.setEmail(email);
        ninja.setAge(idade);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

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
    void deveAtribuirMissaoANinjaQualificadoComStatus200() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.atribuicao@example.com",
                25,
                Rank.A
        );

        MissionModel missao = criarMissao(
                "Missão de resgate",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaId,
                                missaoId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.name").value("Naruto Uzumaki"))
                .andExpect(jsonPath("$.rank").value("A"))
                .andExpect(jsonPath("$.missionId").value(missaoId));

        // ASSERT - Confirmar alterações persistidas
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void deveAtribuirMissaoANinjaNaoQualificadoSemIniciarMissao() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Konohamaru Sarutobi",
                "konohamaru.atribuicao@example.com",
                16,
                Rank.D
        );

        MissionModel missao = criarMissao(
                "Missão de alto risco",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaId,
                                missaoId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(missaoId));

        // ASSERT - Verificar persistência
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNotNull(ninjaAtualizado.getMission());
        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveAtribuirMissaoANinjaQueJaPossuiMissao() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Sasuke Uchiha",
                "sasuke.atribuido@example.com",
                20,
                Rank.A
        );

        MissionModel missaoAtual = criarMissao(
                "Missão atual",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        MissionModel novaMissao = criarMissao(
                "Nova missão",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        ninja.setMission(missaoAtual);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missaoAtualId = missaoAtual.getId();
        Long novaMissaoId = novaMissao.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaId,
                                novaMissaoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Ninja já possui uma missão"));

        // ASSERT - O vínculo original deve continuar
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNotNull(ninjaSalvo.getMission());
        assertEquals(
                missaoAtualId,
                ninjaSalvo.getMission().getId()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                missionRepository.findById(novaMissaoId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void naoDeveAtribuirMissaoANinjaInexistente() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão disponível",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        Long ninjaIdInexistente = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                ninjaRepository.existsById(ninjaIdInexistente)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaIdInexistente,
                                missaoId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                ninjaRepository.existsById(ninjaIdInexistente)
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void naoDeveAtribuirMissaoInexistente() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Sakura Haruno",
                "sakura.missao.inexistente@example.com",
                19,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaId,
                                missaoIdInexistente
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(ninjaSalvo.getMission());

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"INATIVA", "CONCLUIDA"}
    )
    void naoDeveAtribuirMissaoInativaOuConcluida(MissionStatus statusInicial) throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Hinata Hyuga",
                "hinata.atribuicao@example.com",
                19,
                Rank.A
        );

        MissionModel missao = criarMissao(
                "Missão indisponível",
                Rank.B,
                statusInicial
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        String mensagemEsperada =
                statusInicial == MissionStatus.INATIVA
                        ? "Não é possível atribuir ninja a uma missão inativa"
                        : "Não é possível atribuir ninja a uma missão concluída";

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/missoes/{missaoId}",
                                ninjaId,
                                missaoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value(mensagemEsperada));

        // ASSERT - Nenhum vínculo deve ser criado
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNull(ninjaSalvo.getMission());
        assertEquals(statusInicial, missaoSalva.getStatus());
    }


    @Test
    void deveRemoverMissaoDeNinjaVinculadoComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Konohamaru Sarutobi",
                "konohamaru.remocao@example.com",
                18,
                Rank.D
        );

        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/missao", ninjaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.name").value("Konohamaru Sarutobi"))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT - Verificar persistência
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNull(ninjaAtualizado.getMission());

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void deveDisponibilizarMissaoAoRemoverUltimoNinjaQualificado() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de resgate",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.ultimo.qualificado@example.com",
                25,
                Rank.A
        );

        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/missao", ninjaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNull(ninjaAtualizado.getMission());

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void deveManterMissaoEmAndamentoQuandoOutroNinjaEstaQualificado() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão em equipe",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninjaRemovido = criarNinja(
                "Naruto Uzumaki",
                "naruto.equipe@example.com",
                25,
                Rank.A
        );

        NinjaModel ninjaRestante = criarNinja(
                "Sasuke Uchiha",
                "sasuke.equipe@example.com",
                25,
                Rank.S
        );

        ninjaRemovido.setMission(missao);
        ninjaRestante.setMission(missao);

        ninjaRepository.saveAndFlush(ninjaRemovido);
        ninjaRepository.saveAndFlush(ninjaRestante);

        Long ninjaRemovidoId = ninjaRemovido.getId();
        Long ninjaRestanteId = ninjaRestante.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/ninjas/{ninjaId}/missao", ninjaRemovidoId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaRemovidoId))
                .andExpect(jsonPath("$.missionId").value(
                        org.hamcrest.Matchers.nullValue()
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSemMissao = ninjaRepository
                .findById(ninjaRemovidoId)
                .orElseThrow();

        NinjaModel ninjaComMissao = ninjaRepository
                .findById(ninjaRestanteId)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNull(ninjaSemMissao.getMission());

        assertNotNull(ninjaComMissao.getMission());
        assertEquals(
                missaoId,
                ninjaComMissao.getMission().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveRemoverMissaoDeNinjaSemVinculo() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Sakura Haruno",
                "sakura.sem.missao@example.com",
                19,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        assertNull(ninja.getMission());

        // ACT + ASSERT
        mockMvc.perform(delete("/ninjas/{ninjaId}/missao", ninjaId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message")
                        .value("Ninja não possui uma missão"));

        // ASSERT - Confirmar que nenhum vínculo foi alterado
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(ninjaSalvo.getMission());
        assertEquals("Sakura Haruno", ninjaSalvo.getName());
    }

    @Test
    void naoDeveRemoverMissaoDeNinjaInexistente() throws Exception {

        // ARRANGE
        Long ninjaIdInexistente = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                ninjaRepository.existsById(ninjaIdInexistente)
        );

        long quantidadeAntes = ninjaRepository.count();

        // ACT + ASSERT
        mockMvc.perform(
                        delete("/ninjas/{ninjaId}/missao", ninjaIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(
                ninjaRepository.existsById(ninjaIdInexistente)
        );

        assertEquals(
                quantidadeAntes,
                ninjaRepository.count()
        );
    }


    @Test
    void deveTransferirNinjaEntreMissoesComStatus200() throws Exception {

        // ARRANGE
        MissionModel missaoOrigem = criarMissao(
                "Missão de origem",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        MissionModel missaoDestino = criarMissao(
                "Missão de destino",
                Rank.C,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.transferencia@example.com",
                25,
                Rank.A
        );

        ninja.setMission(missaoOrigem);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long origemId = missaoOrigem.getId();
        Long destinoId = missaoDestino.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                destinoId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(destinoId));

        // ASSERT - Verificar persistência
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel origemAtualizada = missionRepository
                .findById(origemId)
                .orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(destinoId)
                .orElseThrow();

        assertEquals(
                destinoId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                origemAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void deveTransferirNinjaQuandoExisteOutroQualificadoNaOrigem() throws Exception {

        // ARRANGE
        MissionModel origem = criarMissao(
                "Missão de origem",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        MissionModel destino = criarMissao(
                "Missão de destino",
                Rank.C,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninjaTransferido = criarNinja(
                "Naruto Uzumaki",
                "naruto.transferido@example.com",
                25,
                Rank.A
        );

        NinjaModel ninjaRestante = criarNinja(
                "Sasuke Uchiha",
                "sasuke.restante@example.com",
                25,
                Rank.S
        );

        ninjaTransferido.setMission(origem);
        ninjaRestante.setMission(origem);

        ninjaRepository.saveAndFlush(ninjaTransferido);
        ninjaRepository.saveAndFlush(ninjaRestante);

        Long ninjaId = ninjaTransferido.getId();
        Long ninjaRestanteId = ninjaRestante.getId();
        Long origemId = origem.getId();
        Long destinoId = destino.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                destinoId
                        )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ninjaId))
                .andExpect(jsonPath("$.missionId").value(destinoId));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel transferido = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        NinjaModel restante = ninjaRepository
                .findById(ninjaRestanteId)
                .orElseThrow();

        assertEquals(destinoId, transferido.getMission().getId());
        assertEquals(origemId, restante.getMission().getId());

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(origemId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(destinoId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void naoDeveTransferirUltimoNinjaQualificadoDeMissaoEmAndamento() throws Exception {

        // ARRANGE
        MissionModel origem = criarMissao(
                "Missão em andamento",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        MissionModel destino = criarMissao(
                "Nova missão",
                Rank.C,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Kakashi Hatake",
                "kakashi.ultimo@example.com",
                30,
                Rank.A
        );

        ninja.setMission(origem);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long origemId = origem.getId();
        Long destinoId = destino.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                destinoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Transferência não permitida: o ninja é o último qualificado da missão em andamento"
                ));

        // ASSERT - O vínculo original deve permanecer
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(origemId, ninjaSalvo.getMission().getId());

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(origemId)
                        .orElseThrow()
                        .getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                missionRepository.findById(destinoId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaSemMissao() throws Exception {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Sakura Haruno",
                "sakura.sem.transferencia@example.com",
                19,
                Rank.B
        );

        MissionModel destino = criarMissao(
                "Missão de destino",
                Rank.C,
                MissionStatus.DISPONIVEL
        );

        Long ninjaId = ninja.getId();
        Long destinoId = destino.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                destinoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Ninja não possui uma missão"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertNull(ninjaSalvo.getMission());
    }

    @Test
    void naoDeveTransferirNinjaParaMesmaMissao() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão atual",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.mesma.missao@example.com",
                25,
                Rank.A
        );

        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                missaoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Ninja já está atribuído a esta missão"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(missaoId, ninjaSalvo.getMission().getId());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"INATIVA", "CONCLUIDA"}
    )
    void naoDeveTransferirNinjaParaMissaoInativaOuConcluida(MissionStatus statusDestino) throws Exception {

        // ARRANGE
        MissionModel origem = criarMissao(
                "Missão de origem",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        MissionModel destino = criarMissao(
                "Missão de destino",
                Rank.C,
                statusDestino
        );

        NinjaModel ninja = criarNinja(
                "Sasuke Uchiha",
                "sasuke.transferencia.bloqueada@example.com",
                25,
                Rank.A
        );

        ninja.setMission(origem);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long origemId = origem.getId();
        Long destinoId = destino.getId();

        String mensagemEsperada =
                statusDestino == MissionStatus.INATIVA
                        ? "Não é possível atribuir ninja a uma missão inativa"
                        : "Não é possível atribuir ninja a uma missão concluída";

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                destinoId
                        )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(mensagemEsperada));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(origemId, ninjaSalvo.getMission().getId());

        assertEquals(
                statusDestino,
                missionRepository.findById(destinoId)
                        .orElseThrow()
                        .getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaInexistente() throws Exception {

        // ARRANGE
        MissionModel destino = criarMissao(
                "Missão de destino",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long destinoId = destino.getId();

        Long ninjaIdInexistente = ninjaRepository.findAll()
                .stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(ninjaIdInexistente));

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaIdInexistente,
                                destinoId
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        assertFalse(ninjaRepository.existsById(ninjaIdInexistente));
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoInexistente() throws Exception {

        // ARRANGE
        MissionModel origem = criarMissao(
                "Missão atual",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.destino.inexistente@example.com",
                25,
                Rank.A
        );

        ninja.setMission(origem);
        ninjaRepository.saveAndFlush(ninja);

        Long ninjaId = ninja.getId();
        Long origemId = origem.getId();

        Long missaoIdInexistente = missionRepository.findAll()
                .stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(
                missionRepository.existsById(missaoIdInexistente)
        );

        // ACT + ASSERT
        mockMvc.perform(
                        patch(
                                "/ninjas/{ninjaId}/transferencias/{novaMissaoId}",
                                ninjaId,
                                missaoIdInexistente
                        )
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(origemId, ninjaSalvo.getMission().getId());
    }

    @Test
    void deveInativarMissaoDisponivelComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão disponível",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/inativar", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name").value("Missão disponível"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("INATIVA"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(MissionStatus.INATIVA, missaoSalva.getStatus());
    }

    @Test
    void deveInativarMissaoEmAndamentoERemoverTodosOsVinculos() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão em andamento",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja1 = criarNinja(
                "Naruto Uzumaki",
                "naruto.inativacao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Sasuke Uchiha",
                "sasuke.inativacao@example.com",
                25,
                Rank.S
        );

        ninja1.setMission(missao);
        ninja2.setMission(missao);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/inativar", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.status").value("INATIVA"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId).orElseThrow();

        NinjaModel ninja1Salvo = ninjaRepository
                .findById(ninja1Id).orElseThrow();

        NinjaModel ninja2Salvo = ninjaRepository
                .findById(ninja2Id).orElseThrow();

        assertEquals(MissionStatus.INATIVA, missaoSalva.getStatus());
        assertNull(ninja1Salvo.getMission());
        assertNull(ninja2Salvo.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveInativarMissaoSemNinjasVinculados() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão sem participantes",
                Rank.C,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/inativar", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INATIVA"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                MissionStatus.INATIVA,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void naoDeveInativarMissaoConcluida() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão concluída",
                Rank.A,
                MissionStatus.CONCLUIDA
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/inativar", missaoId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Não é possível inativar uma missão concluída"
                ));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(MissionStatus.CONCLUIDA, missaoSalva.getStatus());
    }

    @Test
    void naoDeveInativarMissaoInexistente() throws Exception {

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
                        patch("/missoes/{id}/inativar", missaoIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoIdInexistente));
        assertEquals(quantidadeAntes, missionRepository.count());
    }


    @Test
    void deveConcluirMissaoEmAndamentoComStatus200() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de resgate",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Naruto Uzumaki",
                "naruto.conclusao@example.com",
                25,
                Rank.A
        );

        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/concluir", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name").value("Missão de resgate"))
                .andExpect(jsonPath("$.rank").value("B"))
                .andExpect(jsonPath("$.status").value("CONCLUIDA"));

        // ASSERT - Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaSalvo = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoSalva.getStatus()
        );

        assertNull(ninjaSalvo.getMission());
    }

    @Test
    void deveRemoverTodosOsVinculosAoConcluirMissao() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão em equipe",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja1 = criarNinja(
                "Naruto Uzumaki",
                "naruto.equipe.conclusao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Sasuke Uchiha",
                "sasuke.equipe.conclusao@example.com",
                25,
                Rank.S
        );

        NinjaModel ninja3 = criarNinja(
                "Konohamaru Sarutobi",
                "konohamaru.equipe.conclusao@example.com",
                18,
                Rank.D
        );

        ninja1.setMission(missao);
        ninja2.setMission(missao);
        ninja3.setMission(missao);

        ninjaRepository.saveAllAndFlush(
                List.of(ninja1, ninja2, ninja3)
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();
        Long ninja3Id = ninja3.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/concluir", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDA"));

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        assertNull(ninjaRepository.findById(ninja1Id)
                .orElseThrow().getMission());

        assertNull(ninjaRepository.findById(ninja2Id)
                .orElseThrow().getMission());

        assertNull(ninjaRepository.findById(ninja3Id)
                .orElseThrow().getMission());

        assertFalse(
                ninjaRepository.existsByMission_Id(missaoId)
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"DISPONIVEL", "INATIVA", "CONCLUIDA"}
    )
    void naoDeveConcluirMissaoQueNaoEstaEmAndamento(MissionStatus statusInicial) throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com conclusão proibida",
                Rank.A,
                statusInicial
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/concluir", missaoId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value(
                        "Só é possível concluir uma missão em andamento"
                ));

        // ASSERT - Confirmar que o status foi preservado
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(statusInicial, missaoSalva.getStatus());
        assertEquals(
                "Missão com conclusão proibida",
                missaoSalva.getName()
        );
        assertEquals(Rank.A, missaoSalva.getRank());
    }

    @Test
    void naoDeveConcluirMissaoInexistente() throws Exception {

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
                        patch("/missoes/{id}/concluir", missaoIdInexistente)
                )
                .andExpect(status().isNotFound());

        // ASSERT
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
    void devePreservarNomeERankAoConcluirMissao() throws Exception {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão especial de reconhecimento",
                Rank.S,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Kakashi Hatake",
                "kakashi.conclusao.dados@example.com",
                30,
                Rank.S
        );

        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();

        // ACT + ASSERT
        mockMvc.perform(patch("/missoes/{id}/concluir", missaoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(missaoId))
                .andExpect(jsonPath("$.name")
                        .value("Missão especial de reconhecimento"))
                .andExpect(jsonPath("$.rank").value("S"))
                .andExpect(jsonPath("$.status").value("CONCLUIDA"));

        // ASSERT - Verificar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoSalva = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                "Missão especial de reconhecimento",
                missaoSalva.getName()
        );

        assertEquals(Rank.S, missaoSalva.getRank());
        assertEquals(MissionStatus.CONCLUIDA, missaoSalva.getStatus());

        assertFalse(
                ninjaRepository.existsByMission_Id(missaoId)
        );
    }


















}
