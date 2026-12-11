package lucassena.ninjamanagement.ninjamission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.ninja.NinjaResponseDTO;
import lucassena.ninjamanagement.util.Rank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NinjaMissionServiceTest {

    @Autowired
    private NinjaMissionService ninjaMissionService;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void deveIniciarMissaoQuandoNinjaForQualificado() {

        // ARRANGE - Preparar os dados
        MissionModel missao = criarMissao(
                "Missão de teste",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja de teste",
                "ninja.teste.integracao@example.com",
                25,
                Rank.A
        );

        // ACT - Executar a operação
        ninjaMissionService.atribuirMissao(
                ninja.getId(),
                missao.getId()
        );

        // ASSERT - Verificar o resultado persistido
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missao.getId())
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoAtualizada.getId(),
                ninjaAtualizado.getMissoes().getId()
        );
    }

    @Test
    void deveManterMissaoDisponivelQuandoNinjaNaoForQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de Rank A",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja Rank D",
                "ninja.rank.d@example.com",
                22,
                Rank.D
        );

        // ACT
        ninjaMissionService.atribuirMissao(
                ninja.getId(),
                missao.getId()
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missao.getId())
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoAtualizada.getId(),
                ninjaAtualizado.getMissoes().getId()
        );
    }

    @Test
    void deveDisponibilizarMissaoAoRemoverUltimoNinjaQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de remoção",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "ninja.remocao@example.com",
                25,
                Rank.A
        );

        ninjaMissionService.atribuirMissao(
                ninja.getId(),
                missao.getId()
        );

        // Confirmar a pré-condição
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missao.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removerMissao(ninja.getId());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missao.getId())
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninja.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertNull(ninjaAtualizado.getMissoes());
    }

    @Test
    void deveManterMissaoEmAndamentoQuandoOutroNinjaQualificadoPermanece() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com dois ninjas",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja Rank A",
                "ninja1.remocao@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja Rank S",
                "ninja2.remocao@example.com",
                28,
                Rank.S
        );

        ninjaMissionService.atribuirMissao(ninja1.getId(), missao.getId());
        ninjaMissionService.atribuirMissao(ninja2.getId(), missao.getId());

        // Confirmar a pré-condição
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missao.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removerMissao(ninja1.getId());

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missao.getId())
                .orElseThrow();

        NinjaModel ninja1Atualizado = ninjaRepository
                .findById(ninja1.getId())
                .orElseThrow();

        NinjaModel ninja2Atualizado = ninjaRepository
                .findById(ninja2.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMissoes());

        assertNotNull(ninja2Atualizado.getMissoes());

        assertEquals(
                missaoAtualizada.getId(),
                ninja2Atualizado.getMissoes().getId()
        );
    }

    @Test
    void naoDeveTransferirUltimoNinjaQualificadoDeMissaoEmAndamento() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original", Rank.B, MissionStatus.DISPONIVEL
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino", Rank.A, MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja de transferência",
                "ninja.transferencia.bloqueada@example.com",
                25, Rank.A
        );

        ninjaMissionService.atribuirMissao(
                ninja.getId(), missaoOriginal.getId()
        );

        Long ninjaId = ninja.getId();
        Long missaoDestinoId = missaoDestino.getId();

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginal.getId())
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoDestinoId
                )
        );

        assertEquals(
                "Transferência não permitida: o ninja é o último qualificado da missão em andamento",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel originalAtualizada = missionRepository
                .findById(missaoOriginal.getId()).orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                originalAtualizada.getId(),
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void deveTransferirNinjaQuandoOutroQualificadoPermaneceNaMissaoOriginal() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original de transferência",
                Rank.B, MissionStatus.DISPONIVEL
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino de transferência",
                Rank.A, MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja transferido",
                "ninja.transferido@example.com",
                25, Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja que permanece",
                "ninja.permanece@example.com",
                28, Rank.S
        );

        ninjaMissionService.atribuirMissao(
                ninja1.getId(), missaoOriginal.getId()
        );

        ninjaMissionService.atribuirMissao(
                ninja2.getId(), missaoOriginal.getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginal.getId())
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.transferirMissao(
                ninja1.getId(), missaoDestino.getId()
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninja1Atualizado = ninjaRepository
                .findById(ninja1.getId()).orElseThrow();

        NinjaModel ninja2Atualizado = ninjaRepository
                .findById(ninja2.getId()).orElseThrow();

        MissionModel originalAtualizada = missionRepository
                .findById(missaoOriginal.getId()).orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestino.getId()).orElseThrow();

        assertNotNull(ninja1Atualizado.getMissoes());
        assertEquals(
                destinoAtualizada.getId(),
                ninja1Atualizado.getMissoes().getId()
        );

        assertNotNull(ninja2Atualizado.getMissoes());
        assertEquals(
                originalAtualizada.getId(),
                ninja2Atualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaSemMissao() {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Ninja sem missão",
                "ninja.sem.missao@example.com",
                25, Rank.A
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino", Rank.B, MissionStatus.DISPONIVEL
        );

        Long ninjaId = ninja.getId();
        Long missaoDestinoId = missaoDestino.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoDestinoId
                )
        );

        assertEquals(
                "Ninja não possui uma missão",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertNull(ninjaAtualizado.getMissoes());

        assertEquals(
                MissionStatus.DISPONIVEL,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMesmaMissao() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de origem e destino",
                Rank.B, MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja da mesma missão",
                "ninja.mesma.missao@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoId
                )
        );

        assertEquals(
                "Ninja já está atribuído a esta missão",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoInativa() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original ativa",
                Rank.B, MissionStatus.DISPONIVEL
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino inativa",
                Rank.A, MissionStatus.INATIVA
        );

        NinjaModel ninja = criarNinja(
                "Ninja transferencia inativa",
                "ninja.transferencia.inativa@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();
        Long missaoDestinoId = missaoDestino.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoDestinoId
                )
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão inativa",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel originalAtualizada = missionRepository
                .findById(missaoOriginalId).orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.INATIVA,
                destinoAtualizada.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMissoes_Id(missaoDestinoId)
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoConcluida() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original para transferência",
                Rank.B, MissionStatus.DISPONIVEL
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino concluída",
                Rank.A, MissionStatus.CONCLUIDA
        );

        NinjaModel ninja = criarNinja(
                "Ninja transferencia concluida",
                "ninja.transferencia.concluida@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();
        Long missaoDestinoId = missaoDestino.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoDestinoId
                )
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão concluída",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel originalAtualizada = missionRepository
                .findById(missaoOriginalId).orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.CONCLUIDA,
                destinoAtualizada.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMissoes_Id(missaoDestinoId)
        );
    }

    @Test
    void deveDisponibilizarMissaoAoExcluirUltimoNinjaQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de exclusão",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja para exclusão",
                "ninja.exclusao.qualificado@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deletarNinja(ninjaId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void deveManterMissaoEmAndamentoAoExcluirNinjaSeOutroQualificadoPermanece() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com dois ninjas para exclusão",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja para excluir",
                "ninja.exclusao.primeiro@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja que permanece",
                "ninja.exclusao.segundo@example.com",
                28,
                Rank.S
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.atribuirMissao(ninja1Id, missaoId);
        ninjaMissionService.atribuirMissao(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deletarNinja(ninja1Id);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninja1Id));

        NinjaModel ninjaRestante = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertNotNull(ninjaRestante.getMissoes());

        assertEquals(
                missaoId,
                ninjaRestante.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertTrue(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void deveInativarMissaoEDesvincularTodosOsNinjas() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para inativação",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja qualificado",
                "ninja.inativacao.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja não qualificado",
                "ninja.inativacao.d@example.com",
                22,
                Rank.D
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.atribuirMissao(ninja1Id, missaoId);
        ninjaMissionService.atribuirMissao(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.inativarMissao(missaoId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninja1Atualizado = ninjaRepository
                .findById(ninja1Id)
                .orElseThrow();

        NinjaModel ninja2Atualizado = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        assertEquals(
                MissionStatus.INATIVA,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMissoes());
        assertNull(ninja2Atualizado.getMissoes());

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void naoDeveInativarMissaoConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão já concluída",
                Rank.B,
                MissionStatus.CONCLUIDA
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.inativarMissao(missaoId)
        );

        assertEquals(
                "Não é possível inativar uma missão concluída",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );

        assertTrue(missionRepository.existsById(missaoId));
    }

    @Test
    void deveConcluirMissaoEDesvincularTodosOsNinjas() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para conclusão",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja qualificado",
                "ninja.conclusao.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja não qualificado",
                "ninja.conclusao.d@example.com",
                22,
                Rank.D
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.atribuirMissao(ninja1Id, missaoId);
        ninjaMissionService.atribuirMissao(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.concluirMissao(missaoId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninja1Atualizado = ninjaRepository
                .findById(ninja1Id)
                .orElseThrow();

        NinjaModel ninja2Atualizado = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMissoes());
        assertNull(ninja2Atualizado.getMissoes());

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void naoDeveConcluirMissaoDisponivel() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão disponível",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.concluirMissao(missaoId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertTrue(missionRepository.existsById(missaoId));
    }

    @Test
    void naoDeveAtribuirNinjaAMissaoInativa() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão inativa para atribuição",
                Rank.B,
                MissionStatus.INATIVA
        );

        NinjaModel ninja = criarNinja(
                "Ninja sem missão",
                "ninja.atribuicao.inativa@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.atribuirMissao(ninjaId, missaoId)
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão inativa",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertNull(ninjaAtualizado.getMissoes());

        assertEquals(
                MissionStatus.INATIVA,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirNinjaAMissaoConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão concluída para atribuição",
                Rank.B,
                MissionStatus.CONCLUIDA
        );

        NinjaModel ninja = criarNinja(
                "Ninja para missão concluída",
                "ninja.atribuicao.concluida@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.atribuirMissao(ninjaId, missaoId)
        );

        assertEquals(
                "Não é possível atribuir ninja a uma missão concluída",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertNull(ninjaAtualizado.getMissoes());

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirOutraMissaoParaNinjaJaVinculado() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original do ninja",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        MissionModel segundaMissao = criarMissao(
                "Segunda missão",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja com missão existente",
                "ninja.atribuicao.duplicada@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();
        Long segundaMissaoId = segundaMissao.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.atribuirMissao(
                        ninjaId, segundaMissaoId
                )
        );

        assertEquals(
                "Ninja já possui uma missão",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel originalAtualizada = missionRepository
                .findById(missaoOriginalId).orElseThrow();

        MissionModel segundaAtualizada = missionRepository
                .findById(segundaMissaoId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                segundaAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(segundaMissaoId));
    }

    @Test
    void naoDeveRemoverMissaoDeNinjaSemVinculo() {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Ninja sem vínculo",
                "ninja.sem.vinculo@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();

        assertNull(ninja.getMissoes());

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.removerMissao(ninjaId)
        );

        assertEquals(
                "Ninja não possui uma missão",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(ninjaAtualizado.getMissoes());
    }

    @Test
    void naoDeveConcluirMissaoInativa() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão inativa",
                Rank.B,
                MissionStatus.INATIVA
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.concluirMissao(missaoId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.INATIVA,
                missaoAtualizada.getStatus()
        );

        assertTrue(missionRepository.existsById(missaoId));
    }

    @Test
    void naoDeveConcluirMissaoJaConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão já concluída",
                Rank.B,
                MissionStatus.CONCLUIDA
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.concluirMissao(missaoId)
        );

        assertEquals(
                "Só é possível concluir uma missão em andamento",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );

        assertTrue(missionRepository.existsById(missaoId));
    }


    @Test
    void deveExcluirNinjaSemMissao() {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Ninja sem missão para exclusão",
                "ninja.exclusao.sem.missao@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(ninja.getMissoes());

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.deletarNinja(ninjaId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));
    }


    @Test
    void devePermitirInativarMissaoJaInativa() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão já inativa",
                Rank.B,
                MissionStatus.INATIVA
        );

        Long missaoId = missao.getId();

        assertEquals(
                MissionStatus.INATIVA,
                missao.getStatus()
        );

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.inativarMissao(missaoId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.INATIVA,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirMissaoParaNinjaInexistente() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para ninja inexistente",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.atribuirMissao(
                        ninjaIdInexistente, missaoId
                )
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirMissaoInexistente() {

        // ARRANGE
        NinjaModel ninja = criarNinja(
                "Ninja para missão inexistente",
                "ninja.missao.inexistente@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoIdInexistente = obterMissaoIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.atribuirMissao(
                        ninjaId, missaoIdInexistente
                )
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(ninjaAtualizado.getMissoes());
    }

    @Test
    void naoDeveRemoverMissaoDeNinjaInexistente() {

        // ARRANGE
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.removerMissao(ninjaIdInexistente)
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        assertFalse(ninjaRepository.existsById(ninjaIdInexistente));
    }

    @Test
    void naoDeveTransferirNinjaInexistente() {

        // ARRANGE
        MissionModel missaoDestino = criarMissao(
                "Missão destino para ninja inexistente",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoDestinoId = missaoDestino.getId();
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaIdInexistente, missaoDestinoId
                )
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                destinoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMissoes_Id(missaoDestinoId));
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoInexistente() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original válida",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja para transferência inexistente",
                "ninja.transferencia.inexistente@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();

        ninjaMissionService.atribuirMissao(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        Long missaoDestinoId = obterMissaoIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferirMissao(
                        ninjaId, missaoDestinoId
                )
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoOriginalId).orElseThrow();

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertFalse(missionRepository.existsById(missaoDestinoId));
    }

    @Test
    void naoDeveExcluirNinjaInexistente() {

        // ARRANGE
        Long ninjaIdInexistente = obterNinjaIdInexistente();
        long quantidadeAntes = ninjaRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.deletarNinja(ninjaIdInexistente)
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaIdInexistente));
        assertEquals(quantidadeAntes, ninjaRepository.count());
    }

    @Test
    void naoDeveInativarMissaoInexistente() {

        // ARRANGE
        Long missaoIdInexistente = obterMissaoIdInexistente();
        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.inativarMissao(missaoIdInexistente)
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoIdInexistente));
        assertEquals(quantidadeAntes, missionRepository.count());
    }

    @Test
    void naoDeveConcluirMissaoInexistente() {

        // ARRANGE
        Long missaoIdInexistente = obterMissaoIdInexistente();
        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.concluirMissao(missaoIdInexistente)
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoIdInexistente));
        assertEquals(quantidadeAntes, missionRepository.count());
    }

    @Test
    void deveDisponibilizarMissaoQuandoRestaApenasNinjaNaoQualificado() {

        // ARRANGE - Criar missão de Rank B
        MissionModel missao = criarMissao(
                "Missão com ninja não qualificado restante",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninjaQualificado = criarNinja(
                "Ninja qualificado",
                "ninja.qualificado.restante@example.com",
                25,
                Rank.A
        );

        NinjaModel ninjaNaoQualificado = criarNinja(
                "Ninja não qualificado",
                "ninja.nao.qualificado.restante@example.com",
                22,
                Rank.D
        );

        Long missaoId = missao.getId();
        Long ninjaQualificadoId = ninjaQualificado.getId();
        Long ninjaNaoQualificadoId = ninjaNaoQualificado.getId();

        // Vincular os dois ninjas à missão
        ninjaMissionService.atribuirMissao(
                ninjaQualificadoId,
                missaoId
        );

        ninjaMissionService.atribuirMissao(
                ninjaNaoQualificadoId,
                missaoId
        );

        // Confirmar que a missão está em andamento
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        // ACT - Remover apenas o ninja qualificado
        ninjaMissionService.removerMissao(ninjaQualificadoId);

        // ASSERT - Consultar novamente o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel qualificadoAtualizado = ninjaRepository
                .findById(ninjaQualificadoId)
                .orElseThrow();

        NinjaModel naoQualificadoAtualizado = ninjaRepository
                .findById(ninjaNaoQualificadoId)
                .orElseThrow();

        // Missão volta a ficar disponível
        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        // Ninja qualificado foi desvinculado
        assertNull(qualificadoAtualizado.getMissoes());

        // Ninja não qualificado permanece vinculado
        assertNotNull(naoQualificadoAtualizado.getMissoes());

        assertEquals(
                missaoId,
                naoQualificadoAtualizado.getMissoes().getId()
        );

        // Ainda existe ninja na missão
        assertTrue(ninjaRepository.existsByMissoes_Id(missaoId));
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

    private NinjaModel criarNinja(
            String nome,
            String email,
            int idade,
            Rank rank) {

        NinjaModel ninja = new NinjaModel();
        ninja.setNome(nome);
        ninja.setEmail(email);
        ninja.setIdade(idade);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

    private Long obterNinjaIdInexistente() {
        Long id = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(id));

        return id;
    }

    private Long obterMissaoIdInexistente() {
        Long id = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(id));

        return id;
    }


    @Test
    void devePermitirTransferenciaDeNinjaNaoQualificadoDeMissaoEmAndamento() {

        // ARRANGE
        MissionModel missaoOrigem = new MissionModel();
        missaoOrigem.setName("Missão de origem");
        missaoOrigem.setRank(Rank.B);
        missaoOrigem.setStatus(MissionStatus.EM_ANDAMENTO);
        missaoOrigem = missionRepository.saveAndFlush(missaoOrigem);

        MissionModel missaoDestino = new MissionModel();
        missaoDestino.setName("Missão de destino");
        missaoDestino.setRank(Rank.C);
        missaoDestino.setStatus(MissionStatus.DISPONIVEL);
        missaoDestino = missionRepository.saveAndFlush(missaoDestino);

        NinjaModel ninjaQualificado = new NinjaModel();
        ninjaQualificado.setNome("Ninja Qualificado");
        ninjaQualificado.setEmail("qualificado.cobertura@example.com");
        ninjaQualificado.setIdade(25);
        ninjaQualificado.setRank(Rank.A);
        ninjaQualificado.setMissoes(missaoOrigem);
        ninjaRepository.saveAndFlush(ninjaQualificado);

        NinjaModel ninjaNaoQualificado = new NinjaModel();
        ninjaNaoQualificado.setNome("Ninja Não Qualificado");
        ninjaNaoQualificado.setEmail("naoqualificado.cobertura@example.com");
        ninjaNaoQualificado.setIdade(20);
        ninjaNaoQualificado.setRank(Rank.D);
        ninjaNaoQualificado.setMissoes(missaoOrigem);
        ninjaNaoQualificado = ninjaRepository.saveAndFlush(ninjaNaoQualificado);

        Long ninjaId = ninjaNaoQualificado.getId();
        Long missaoOrigemId = missaoOrigem.getId();
        Long missaoDestinoId = missaoDestino.getId();

        // ACT
        NinjaResponseDTO resultado = ninjaMissionService.transferirMissao(
                ninjaId,
                missaoDestinoId
        );

        // ASSERT - Verificar retorno
        assertEquals(ninjaId, resultado.getId());
        assertEquals(missaoDestinoId, resultado.getMissaoId());

        // Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaTransferido = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel origemAtualizada = missionRepository
                .findById(missaoOrigemId)
                .orElseThrow();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId)
                .orElseThrow();

        assertEquals(
                missaoDestinoId,
                ninjaTransferido.getMissoes().getId()
        );

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                origemAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                destinoAtualizada.getStatus()
        );
    }

}
