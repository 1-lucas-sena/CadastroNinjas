package lucassena.ninjamanagement.missionstatus;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MissionStatusServiceTest {

    @Autowired
    private MissionStatusService missionStatusService;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void deveConsiderarNinjaQualificadoQuandoRankForSuperior() {

        // ARRANGE - Criar ninja de Rank A
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.A);

        // Criar missão que exige Rank B
        MissionModel missao = new MissionModel();
        missao.setRank(Rank.B);

        // ACT - Verificar a qualificação
        boolean qualificado = missionStatusService
                .isNinjaQualifiedForMission(ninja, missao);

        // ASSERT - Ninja deve ser qualificado
        assertTrue(qualificado);
    }

    @Test
    void deveConsiderarNinjaQualificadoQuandoRankForIgual() {

        // ARRANGE - Criar ninja de Rank B
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.B);

        // Criar missão que exige Rank B
        MissionModel missao = new MissionModel();
        missao.setRank(Rank.B);

        // ACT - Verificar a qualificação
        boolean qualificado = missionStatusService
                .isNinjaQualifiedForMission(ninja, missao);

        // ASSERT - Rank igual também é suficiente
        assertTrue(qualificado);
    }

    @Test
    void naoDeveConsiderarNinjaQualificadoQuandoRankForInferior() {

        // ARRANGE - Criar ninja de Rank D
        NinjaModel ninja = new NinjaModel();
        ninja.setRank(Rank.D);

        // Criar missão que exige Rank A
        MissionModel missao = new MissionModel();
        missao.setRank(Rank.A);

        // ACT - Verificar a qualificação
        boolean qualificado = missionStatusService
                .isNinjaQualifiedForMission(ninja, missao);

        // ASSERT - Ninja não possui rank suficiente
        assertFalse(qualificado);
    }

    @Test
    void deveIniciarMissaoQuandoExistirNinjaQualificado() {

        // ARRANGE - Criar missão disponível
        MissionModel missao = criarMissao(
                "Missão com ninja qualificado",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "status.qualificado@example.com",
                Rank.A
        );

        Long missaoId = missao.getId();

        // Vincular ninja diretamente à missão
        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        // ACT - Reavaliar status
        missionStatusService.reevaluateStatus(missao);

        // ASSERT - Consultar novamente o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveManterMissaoDisponivelQuandoNenhumNinjaForQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão sem ninja qualificado",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = criarNinja(
                "Ninja não qualificado",
                "status.naoqualificado@example.com",
                Rank.D
        );

        Long missaoId = missao.getId();

        // Vincular ninja não qualificado
        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        // ACT
        missionStatusService.reevaluateStatus(missao);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        // O ninja continua vinculado, mesmo sem qualificação
        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveDisponibilizarMissaoQuandoNaoExistiremNinjasVinculados() {

        // ARRANGE - Criar missão inicialmente em andamento
        MissionModel missao = criarMissao(
                "Missão sem ninjas",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        Long missaoId = missao.getId();

        // Confirmar que não existem ninjas vinculados
        assertFalse(ninjaRepository.existsByMission_Id(missaoId));

        // ACT - Reavaliar o status
        missionStatusService.reevaluateStatus(missao);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertFalse(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void devePreservarStatusDeMissaoInativa() {

        // ARRANGE - Criar missão inativa
        MissionModel missao = criarMissao(
                "Missão inativa",
                Rank.B,
                MissionStatus.INATIVA
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "status.inativa@example.com",
                Rank.A
        );

        Long missaoId = missao.getId();

        // Criar vínculo diretamente para testar a proteção do status
        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        // ACT - Tentar reavaliar missão inativa
        missionStatusService.reevaluateStatus(missao);

        // ASSERT - Reconsultar o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.INATIVA,
                missaoAtualizada.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void devePreservarStatusDeMissaoConcluida() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão concluída",
                Rank.B,
                MissionStatus.CONCLUIDA
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "status.concluida@example.com",
                Rank.A
        );

        Long missaoId = missao.getId();

        // Criar vínculo diretamente para testar a proteção
        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        // ACT
        missionStatusService.reevaluateStatus(missao);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );

        assertTrue(ninjaRepository.existsByMission_Id(missaoId));
    }

    @Test
    void deveIniciarMissaoQuandoPeloMenosUmNinjaForQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com múltiplos ninjas",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja Rank D",
                "status.multiplo.d@example.com",
                Rank.D
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja Rank C",
                "status.multiplo.c@example.com",
                Rank.C
        );

        NinjaModel ninja3 = criarNinja(
                "Ninja Rank A",
                "status.multiplo.a@example.com",
                Rank.A
        );

        Long missaoId = missao.getId();

        // Vincular os três ninjas
        ninja1.setMission(missao);
        ninja2.setMission(missao);
        ninja3.setMission(missao);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);
        ninjaRepository.saveAndFlush(ninja3);

        // ACT - Reavaliar o status
        missionStatusService.reevaluateStatus(missao);

        // ASSERT - Consultar novamente o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertEquals(
                3,
                ninjaRepository.findByMission_Id(missaoId).size()
        );
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void naoDeveReavaliarStatusSemTransacaoAtiva() {

        // ARRANGE - Criar uma missão apenas em memória
        MissionModel missao = new MissionModel();
        missao.setName("Missão sem transação");
        missao.setRank(Rank.B);
        missao.setStatus(MissionStatus.DISPONIVEL);

        // ACT + ASSERT - Verificar exigência de transação
        assertThrows(
                IllegalTransactionStateException.class,
                () -> missionStatusService.reevaluateStatus(missao)
        );

        // O status não deve ter sido alterado
        assertEquals(
                MissionStatus.DISPONIVEL,
                missao.getStatus()
        );
    }

    @Test
    void deveManterMissaoEmAndamentoQuandoExisteNinjaQualificado() {

        // ARRANGE - Criar missão em andamento
        MissionModel missao = criarMissao(
                "Missão em andamento com ninja qualificado",
                Rank.B,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = criarNinja(
                "Ninja qualificado",
                "status.mantem.andamento@example.com",
                Rank.A
        );

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        // Vincular ninja à missão
        ninja.setMission(missao);
        ninjaRepository.saveAndFlush(ninja);

        // Confirmar a situação inicial
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missao.getStatus()
        );

        // ACT - Reavaliar status
        missionStatusService.reevaluateStatus(missao);

        // ASSERT - Consultar novamente o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        // Missão permanece em andamento
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        // Ninja continua vinculado
        assertNotNull(ninjaAtualizado.getMission());

        assertEquals(
                missaoId,
                ninjaAtualizado.getMission().getId()
        );
    }

    @Test
    void deveDisponibilizarMissaoQuandoRestamApenasNinjasNaoQualificados() {

        // ARRANGE - Criar missão em andamento
        MissionModel missao = criarMissao(
                "Missão sem qualificados restantes",
                Rank.A,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja1 = criarNinja(
                "Ninja Rank D",
                "status.restante.d@example.com",
                Rank.D
        );

        NinjaModel ninja2 = criarNinja(
                "Ninja Rank C",
                "status.restante.c@example.com",
                Rank.C
        );

        Long missaoId = missao.getId();
        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        // Vincular os ninjas não qualificados
        ninja1.setMission(missao);
        ninja2.setMission(missao);

        ninjaRepository.saveAndFlush(ninja1);
        ninjaRepository.saveAndFlush(ninja2);

        // Confirmar a situação inicial
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missao.getStatus()
        );

        assertEquals(
                2,
                ninjaRepository.findByMission_Id(missaoId).size()
        );

        // ACT - Reavaliar status
        missionStatusService.reevaluateStatus(missao);

        // ASSERT - Consultar novamente o banco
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

        // Missão volta a ficar disponível
        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        // Ambos os ninjas continuam vinculados
        assertNotNull(ninja1Atualizado.getMission());
        assertNotNull(ninja2Atualizado.getMission());

        assertEquals(
                missaoId,
                ninja1Atualizado.getMission().getId()
        );

        assertEquals(
                missaoId,
                ninja2Atualizado.getMission().getId()
        );

        // Os dois vínculos permanecem no banco
        assertEquals(
                2,
                ninjaRepository.findByMission_Id(missaoId).size()
        );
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
            Rank rank) {

        NinjaModel ninja = new NinjaModel();
        ninja.setName(nome);
        ninja.setEmail(email);
        ninja.setAge(25);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

}