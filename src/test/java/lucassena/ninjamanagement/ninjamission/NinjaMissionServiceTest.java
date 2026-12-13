package lucassena.ninjamanagement.ninjamission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.missionhistory.MissionHistoryModel;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.ninja.NinjaResponseDTO;
import lucassena.ninjamanagement.util.Rank;
import lucassena.ninjamanagement.missionhistory.MissionHistoryRepository;


import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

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

    @Autowired
    private MissionHistoryRepository missionHistoryRepository;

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
        ninja.setName(nome);
        ninja.setEmail(email);
        ninja.setAge(idade);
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
    void deveIniciarMissaoQuandoNinjaForQualificado() {

        // ARRANGE - Preparar os dados
        MissionModel missao = criarMissao(
                "Missão de teste",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja de teste",
                "ninja.teste.integracao@example.com",
                25,
                Rank.A
        );

        // ACT - Executar a operação
        ninjaMissionService.assignMission(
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
                MissionStatus.IN_PROGRESS,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoAtualizada.getId(),
                ninjaAtualizado.getMission().getId()
        );
    }

    @Test
    void deveManterMissaoDisponivelQuandoNinjaNaoForQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de Rank A",
                Rank.A,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja Rank D",
                "ninja.rank.d@example.com",
                22,
                Rank.D
        );

        // ACT
        ninjaMissionService.assignMission(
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
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoAtualizada.getId(),
                ninjaAtualizado.getMission().getId()
        );
    }

    @Test
    void deveDisponibilizarMissaoAoRemoverUltimoNinjaQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de remoção",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "ninja.remocao@example.com",
                25,
                Rank.A
        );

        ninjaMissionService.assignMission(
                ninja.getId(),
                missao.getId()
        );

        // Confirmar a pré-condição
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missao.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removeMission(ninja.getId());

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
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        assertNull(ninjaAtualizado.getMission());
    }

    @Test
    void deveManterMissaoEmAndamentoQuandoOutroNinjaQualificadoPermanece() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com dois ninjas",
                Rank.B,
                MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(ninja1.getId(), missao.getId());
        ninjaMissionService.assignMission(ninja2.getId(), missao.getId());

        // Confirmar a pré-condição
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missao.getId())
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.removeMission(ninja1.getId());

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
                MissionStatus.IN_PROGRESS,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMission());

        assertNotNull(ninja2Atualizado.getMission());

        assertEquals(
                missaoAtualizada.getId(),
                ninja2Atualizado.getMission().getId()
        );
    }

    @Test
    void naoDeveTransferirUltimoNinjaQualificadoDeMissaoEmAndamento() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original", Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino", Rank.A, MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja de transferência",
                "ninja.transferencia.bloqueada@example.com",
                25, Rank.A
        );

        ninjaMissionService.assignMission(
                ninja.getId(), missaoOriginal.getId()
        );

        Long ninjaId = ninja.getId();
        Long missaoDestinoId = missaoDestino.getId();

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginal.getId())
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                originalAtualizada.getId(),
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void deveTransferirNinjaQuandoOutroQualificadoPermaneceNaMissaoOriginal() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original de transferência",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino de transferência",
                Rank.A, MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(
                ninja1.getId(), missaoOriginal.getId()
        );

        ninjaMissionService.assignMission(
                ninja2.getId(), missaoOriginal.getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginal.getId())
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.transferMission(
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

        assertNotNull(ninja1Atualizado.getMission());
        assertEquals(
                destinoAtualizada.getId(),
                ninja1Atualizado.getMission().getId()
        );

        assertNotNull(ninja2Atualizado.getMission());
        assertEquals(
                originalAtualizada.getId(),
                ninja2Atualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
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
                "Missão destino", Rank.B, MissionStatus.AVAILABLE
        );

        Long ninjaId = ninja.getId();
        Long missaoDestinoId = missaoDestino.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNull(ninjaAtualizado.getMission());

        assertEquals(
                MissionStatus.AVAILABLE,
                destinoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMesmaMissao() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de origem e destino",
                Rank.B, MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja da mesma missão",
                "ninja.mesma.missao@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        ninjaMissionService.assignMission(ninjaId, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoInativa() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original ativa",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino inativa",
                Rank.A, MissionStatus.INACTIVE
        );

        NinjaModel ninja = criarNinja(
                "Ninja transferencia inativa",
                "ninja.transferencia.inativa@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();
        Long missaoDestinoId = missaoDestino.getId();

        ninjaMissionService.assignMission(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.INACTIVE,
                destinoAtualizada.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMission_Id(missaoDestinoId)
        );
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoConcluida() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original para transferência",
                Rank.B, MissionStatus.AVAILABLE
        );

        MissionModel missaoDestino = criarMissao(
                "Missão destino concluída",
                Rank.A, MissionStatus.COMPLETED
        );

        NinjaModel ninja = criarNinja(
                "Ninja transferencia concluida",
                "ninja.transferencia.concluida@example.com",
                25, Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();
        Long missaoDestinoId = missaoDestino.getId();

        ninjaMissionService.assignMission(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.COMPLETED,
                destinoAtualizada.getStatus()
        );

        assertFalse(
                ninjaRepository.existsByMission_Id(missaoDestinoId)
        );
    }

    @Test
    void deveDisponibilizarMissaoAoExcluirUltimoNinjaQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja para exclusão",
                "ninja.exclusao.qualificado@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoId = missao.getId();

        ninjaMissionService.assignMission(ninjaId, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deleteNinja(ninjaId);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(ninjaRepository.existsById(ninjaId));

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveManterMissaoEmAndamentoAoExcluirNinjaSeOutroQualificadoPermanece() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com dois ninjas para exclusão",
                Rank.B,
                MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(ninja1Id, missaoId);
        ninjaMissionService.assignMission(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deleteNinja(ninja1Id);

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

        assertNotNull(ninjaRestante.getMission());

        assertEquals(
                missaoId,
                ninjaRestante.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missaoAtualizada.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveInativarMissaoEDesvincularTodosOsNinjas() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para inativação",
                Rank.B,
                MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(ninja1Id, missaoId);
        ninjaMissionService.assignMission(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.deactivateMission(missaoId);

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
                MissionStatus.INACTIVE,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMission());
        assertNull(ninja2Atualizado.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void naoDeveInativarMissaoConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão já concluída",
                Rank.B,
                MissionStatus.COMPLETED
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.deactivateMission(missaoId)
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
                MissionStatus.COMPLETED,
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
                MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(ninja1Id, missaoId);
        ninjaMissionService.assignMission(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow().getStatus()
        );

        // ACT
        ninjaMissionService.completeMission(missaoId);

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
                MissionStatus.COMPLETED,
                missaoAtualizada.getStatus()
        );

        assertNull(ninja1Atualizado.getMission());
        assertNull(ninja2Atualizado.getMission());

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));

        assertTrue(ninjaRepository.existsById(ninja1Id));
        assertTrue(ninjaRepository.existsById(ninja2Id));
    }

    @Test
    void naoDeveConcluirMissaoDisponivel() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão disponível",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missaoId)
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
                MissionStatus.AVAILABLE,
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
                MissionStatus.INACTIVE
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
                () -> ninjaMissionService.assignMission(ninjaId, missaoId)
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

        assertNull(ninjaAtualizado.getMission());

        assertEquals(
                MissionStatus.INACTIVE,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirNinjaAMissaoConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão concluída para atribuição",
                Rank.B,
                MissionStatus.COMPLETED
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
                () -> ninjaMissionService.assignMission(ninjaId, missaoId)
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

        assertNull(ninjaAtualizado.getMission());

        assertEquals(
                MissionStatus.COMPLETED,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirOutraMissaoParaNinjaJaVinculado() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original do ninja",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        MissionModel segundaMissao = criarMissao(
                "Segunda missão",
                Rank.A,
                MissionStatus.AVAILABLE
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

        ninjaMissionService.assignMission(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.assignMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                originalAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                segundaAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(segundaMissaoId));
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

        assertNull(ninja.getMission());

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.removeMission(ninjaId)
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
        assertNull(ninjaAtualizado.getMission());
    }

    @Test
    void naoDeveConcluirMissaoInativa() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão inativa",
                Rank.B,
                MissionStatus.INACTIVE
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missaoId)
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
                MissionStatus.INACTIVE,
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
                MissionStatus.COMPLETED
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missaoId)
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
                MissionStatus.COMPLETED,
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
        assertNull(ninja.getMission());

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.deleteNinja(ninjaId)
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
                MissionStatus.INACTIVE
        );

        Long missaoId = missao.getId();

        assertEquals(
                MissionStatus.INACTIVE,
                missao.getStatus()
        );

        // ACT
        assertDoesNotThrow(
                () -> ninjaMissionService.deactivateMission(missaoId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.INACTIVE,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void naoDeveAtribuirMissaoParaNinjaInexistente() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para ninja inexistente",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.assignMission(
                        ninjaIdInexistente, missaoId
                )
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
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
                () -> ninjaMissionService.assignMission(
                        ninjaId, missaoIdInexistente
                )
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertTrue(ninjaRepository.existsById(ninjaId));
        assertNull(ninjaAtualizado.getMission());
    }

    @Test
    void naoDeveRemoverMissaoDeNinjaInexistente() {

        // ARRANGE
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.removeMission(ninjaIdInexistente)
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
                MissionStatus.AVAILABLE
        );

        Long missaoDestinoId = missaoDestino.getId();
        Long ninjaIdInexistente = obterNinjaIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferMission(
                        ninjaIdInexistente, missaoDestinoId
                )
        );

        assertEquals("Ninja não encontrado", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        MissionModel destinoAtualizada = missionRepository
                .findById(missaoDestinoId).orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                destinoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoDestinoId));
    }

    @Test
    void naoDeveTransferirNinjaParaMissaoInexistente() {

        // ARRANGE
        MissionModel missaoOriginal = criarMissao(
                "Missão original válida",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja = criarNinja(
                "Ninja para transferência inexistente",
                "ninja.transferencia.inexistente@example.com",
                25,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missaoOriginalId = missaoOriginal.getId();

        ninjaMissionService.assignMission(ninjaId, missaoOriginalId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoOriginalId)
                        .orElseThrow().getStatus()
        );

        Long missaoDestinoId = obterMissaoIdInexistente();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaMissionService.transferMission(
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

        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoOriginalId,
                ninjaAtualizado.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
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
                () -> ninjaMissionService.deleteNinja(ninjaIdInexistente)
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
                () -> ninjaMissionService.deactivateMission(missaoIdInexistente)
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
                () -> ninjaMissionService.completeMission(missaoIdInexistente)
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
                MissionStatus.AVAILABLE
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
        ninjaMissionService.assignMission(
                ninjaQualificadoId,
                missaoId
        );

        ninjaMissionService.assignMission(
                ninjaNaoQualificadoId,
                missaoId
        );

        // Confirmar que a missão está em andamento
        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        // ACT - Remover apenas o ninja qualificado
        ninjaMissionService.removeMission(ninjaQualificadoId);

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
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        // Ninja qualificado foi desvinculado
        assertNull(qualificadoAtualizado.getMission());

        // Ninja não qualificado permanece vinculado
        assertNotNull(naoQualificadoAtualizado.getMission());

        assertEquals(
                missaoId,
                naoQualificadoAtualizado.getMission().getId()
        );

        // Ainda existe ninja na missão
        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }


    @Test
    void devePermitirTransferenciaDeNinjaNaoQualificadoDeMissaoEmAndamento() {

        // ARRANGE
        MissionModel missaoOrigem = new MissionModel();
        missaoOrigem.setName("Missão de origem");
        missaoOrigem.setRank(Rank.B);
        missaoOrigem.setStatus(MissionStatus.IN_PROGRESS);
        missaoOrigem = missionRepository.saveAndFlush(missaoOrigem);

        MissionModel missaoDestino = new MissionModel();
        missaoDestino.setName("Missão de destino");
        missaoDestino.setRank(Rank.C);
        missaoDestino.setStatus(MissionStatus.AVAILABLE);
        missaoDestino = missionRepository.saveAndFlush(missaoDestino);

        NinjaModel ninjaQualificado = new NinjaModel();
        ninjaQualificado.setName("Ninja Qualificado");
        ninjaQualificado.setEmail("qualificado.cobertura@example.com");
        ninjaQualificado.setAge(25);
        ninjaQualificado.setRank(Rank.A);
        ninjaQualificado.setMission(missaoOrigem);
        ninjaRepository.saveAndFlush(ninjaQualificado);

        NinjaModel ninjaNaoQualificado = new NinjaModel();
        ninjaNaoQualificado.setName("Ninja Não Qualificado");
        ninjaNaoQualificado.setEmail("naoqualificado.cobertura@example.com");
        ninjaNaoQualificado.setAge(20);
        ninjaNaoQualificado.setRank(Rank.D);
        ninjaNaoQualificado.setMission(missaoOrigem);
        ninjaNaoQualificado = ninjaRepository.saveAndFlush(ninjaNaoQualificado);

        Long ninjaId = ninjaNaoQualificado.getId();
        Long missaoOrigemId = missaoOrigem.getId();
        Long missaoDestinoId = missaoDestino.getId();

        // ACT
        NinjaResponseDTO resultado = ninjaMissionService.transferMission(
                ninjaId,
                missaoDestinoId
        );

        // ASSERT - Verificar retorno
        assertEquals(ninjaId, resultado.getId());
        assertEquals(missaoDestinoId, resultado.getMissionId());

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
                ninjaTransferido.getMission().getId()
        );

        assertEquals(
                MissionStatus.IN_PROGRESS,
                origemAtualizada.getStatus()
        );

        assertEquals(
                MissionStatus.AVAILABLE,
                destinoAtualizada.getStatus()
        );
    }


    @Test
    void deveRegistrarHistoricoAoConcluirMissao() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com histórico",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja qualificado",
                "historico.ninja.a@example.com",
                25,
                Rank.A
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja não qualificado",
                "historico.ninja.d@example.com",
                22,
                Rank.D
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        ninjaMissionService.assignMission(ninja1Id, missaoId);
        ninjaMissionService.assignMission(ninja2Id, missaoId);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        // ACT
        ninjaMissionService.completeMission(missaoId);

        entityManager.flush();
        entityManager.clear();

        // ASSERT
        List<MissionHistoryModel> historicos =
                missionHistoryRepository.findAll();

        MissionHistoryModel historico = historicos.stream()
                .filter(h -> h.getMissionId().equals(missaoId))
                .findFirst()
                .orElseThrow();

        assertEquals("Missão com histórico", historico.getMissionName());
        assertEquals(Rank.B, historico.getMissionRank());
        assertNotNull(historico.getCompletedAt());

        assertEquals(2, historico.getParticipants().size());

        assertTrue(historico.getParticipants().stream()
                .anyMatch(participante ->
                        participante.getNinjaId().equals(ninja1Id)
                                && participante.getNinjaName().equals("Ninja qualificado")
                                && participante.getNinjaRank() == Rank.A));

        assertTrue(historico.getParticipants().stream()
                .anyMatch(participante ->
                        participante.getNinjaId().equals(ninja2Id)
                                && participante.getNinjaName().equals("Ninja não qualificado")
                                && participante.getNinjaRank() == Rank.D));

        assertEquals(
                MissionStatus.COMPLETED,
                missionRepository.findById(missaoId)
                        .orElseThrow()
                        .getStatus()
        );

        assertNull(ninjaRepository.findById(ninja1Id)
                .orElseThrow().getMission());

        assertNull(ninjaRepository.findById(ninja2Id)
                .orElseThrow().getMission());
    }


    @Test
    void naoDeveRegistrarHistoricoQuandoMissaoNaoEstaEmAndamento() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão disponível sem conclusão",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        Long missaoId = missao.getId();

        long quantidadeHistoricosAntes =
                missionHistoryRepository.count();

        // ACT + ASSERT
        assertThrows(
                BusinessRuleException.class,
                () -> ninjaMissionService.completeMission(missaoId)
        );

        entityManager.flush();
        entityManager.clear();

        // ASSERT
        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.AVAILABLE,
                missaoAtualizada.getStatus()
        );

        assertEquals(
                quantidadeHistoricosAntes,
                missionHistoryRepository.count()
        );
    }


    @Test
    void deveConsultarHistoricoDoNinjaComTodosOsParticipantes() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Proteção da Vila da Folha",
                Rank.B,
                MissionStatus.AVAILABLE
        );

        NinjaModel naruto = criarNinja(
                "Naruto",
                "naruto.consulta.historico@example.com",
                25,
                Rank.A
        );

        NinjaModel sakura = criarNinja(
                "Sakura",
                "sakura.consulta.historico@example.com",
                22,
                Rank.C
        );

        Long missaoId = missao.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        ninjaMissionService.assignMission(narutoId, missaoId);
        ninjaMissionService.assignMission(sakuraId, missaoId);

        // ACT
        ninjaMissionService.completeMission(missaoId);

        entityManager.flush();
        entityManager.clear();

        List<MissionHistoryModel> historicos =
                missionHistoryRepository
                        .findByNinjaIdWithParticipants(narutoId);

        // ASSERT
        MissionHistoryModel historico = historicos.stream()
                .filter(h -> h.getMissionId().equals(missaoId))
                .findFirst()
                .orElseThrow();

        assertEquals(
                "Proteção da Vila da Folha",
                historico.getMissionName()
        );

        assertEquals(Rank.B, historico.getMissionRank());

        assertEquals(2, historico.getParticipants().size());

        assertTrue(historico.getParticipants().stream()
                .anyMatch(participante ->
                        participante.getNinjaId().equals(narutoId)));

        assertTrue(historico.getParticipants().stream()
                .anyMatch(participante ->
                        participante.getNinjaId().equals(sakuraId)));
    }





}