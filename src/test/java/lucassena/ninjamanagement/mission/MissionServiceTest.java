package lucassena.ninjamanagement.mission;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.util.Rank;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;


import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MissionServiceTest {

    @Autowired
    private MissionService missionService;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private EntityManager entityManager;

    private MissionModel criarMissao(
            String nome,
            Rank rank,
            MissionStatus status) {

        MissionModel missao = new MissionModel();
        missao.setNome(nome);
        missao.setRank(rank);
        missao.setStatus(status);

        return missionRepository.saveAndFlush(missao);
    }


    @Test
    void deveListarMissoesCadastradas() {

        // ARRANGE - Criar duas missões
        MissionModel missao1 = criarMissao(
                "Missão de resgate",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        MissionModel missao2 = criarMissao(
                "Missão de reconhecimento",
                Rank.A,
                MissionStatus.INATIVA
        );

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT - Listar missões
        Page<MissionResponseDTO> resultado =
                missionService.listarMissoes(pageable);

        // ASSERT - Verificar paginação
        assertNotNull(resultado);
        assertEquals(2, resultado.getTotalElements());
        assertEquals(1, resultado.getTotalPages());
        assertEquals(2, resultado.getContent().size());
        assertEquals(0, resultado.getNumber());
        assertEquals(10, resultado.getSize());

        // Verificar os dados da primeira missão
        assertTrue(resultado.getContent().stream()
                .anyMatch(missao ->
                        missao.getId().equals(missao1.getId())
                                && missao.getNome().equals("Missão de resgate")
                                && missao.getRank() == Rank.B
                                && missao.getStatus() == MissionStatus.DISPONIVEL
                ));

        // Verificar os dados da segunda missão
        assertTrue(resultado.getContent().stream()
                .anyMatch(missao ->
                        missao.getId().equals(missao2.getId())
                                && missao.getNome().equals("Missão de reconhecimento")
                                && missao.getRank() == Rank.A
                                && missao.getStatus() == MissionStatus.INATIVA
                ));
    }



    @Test
    void deveRetornarListaVaziaQuandoNaoExistiremMissoes() {

        // ARRANGE - Confirmar que não existem missões
        assertEquals(0, missionRepository.count());

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT
        Page<MissionResponseDTO> resultado =
                missionService.listarMissoes(pageable);

        // ASSERT
        assertNotNull(resultado);
        assertTrue(resultado.isEmpty());
        assertEquals(0, resultado.getTotalElements());
        assertEquals(0, resultado.getTotalPages());
        assertEquals(0, resultado.getNumber());
        assertEquals(10, resultado.getSize());
    }


    @Test
    void deveBuscarMissaoPorIdExistente() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de proteção",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        // ACT
        MissionResponseDTO resultado =
                missionService.listarMissoesPorId(missaoId);

        // ASSERT
        assertNotNull(resultado);

        assertEquals(missaoId, resultado.getId());
        assertEquals("Missão de proteção", resultado.getNome());
        assertEquals(Rank.A, resultado.getRank());
        assertEquals(MissionStatus.DISPONIVEL, resultado.getStatus());
    }

    @Test
    void naoDeveBuscarMissaoPorIdInexistente() {

        // ARRANGE - Obter um ID inexistente
        Long missaoIdInexistente = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(missaoIdInexistente));

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.listarMissoesPorId(missaoIdInexistente)
        );

        assertEquals(
                "Missão não encontrada",
                excecao.getMessage()
        );

        // Confirmar que a consulta não criou registros
        assertFalse(missionRepository.existsById(missaoIdInexistente));
    }

    @Test
    void deveCriarMissaoComDadosValidos() {

        // ARRANGE - Preparar dados da missão
        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão de resgate",
                Rank.B
        );

        long quantidadeAntes = missionRepository.count();

        // ACT - Criar missão pelo service
        MissionResponseDTO resultado =
                missionService.criarMissao(dto);

        // ASSERT - Verificar o retorno
        assertNotNull(resultado);
        assertNotNull(resultado.getId());

        assertEquals("Missão de resgate", resultado.getNome());
        assertEquals(Rank.B, resultado.getRank());
        assertEquals(MissionStatus.DISPONIVEL, resultado.getStatus());

        // Verificar persistência
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                quantidadeAntes + 1,
                missionRepository.count()
        );

        MissionModel missaoSalva = missionRepository
                .findById(resultado.getId())
                .orElseThrow();

        assertEquals("Missão de resgate", missaoSalva.getNome());
        assertEquals(Rank.B, missaoSalva.getRank());
        assertEquals(MissionStatus.DISPONIVEL, missaoSalva.getStatus());
    }

    @Test
    void deveCriarMissoesComStatusInicialDisponivel() {

        // ARRANGE - Preparar missões com ranks diferentes
        MissionRequestDTO missaoRankD = new MissionRequestDTO(
                "Missão simples",
                Rank.D
        );

        MissionRequestDTO missaoRankS = new MissionRequestDTO(
                "Missão extremamente difícil",
                Rank.S
        );

        // ACT - Criar as duas missões
        MissionResponseDTO resultadoD =
                missionService.criarMissao(missaoRankD);

        MissionResponseDTO resultadoS =
                missionService.criarMissao(missaoRankS);

        // ASSERT - Verificar status inicial
        assertEquals(
                MissionStatus.DISPONIVEL,
                resultadoD.getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                resultadoS.getStatus()
        );

        // Confirmar os dados persistidos
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoD = missionRepository
                .findById(resultadoD.getId())
                .orElseThrow();

        MissionModel missaoS = missionRepository
                .findById(resultadoS.getId())
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoD.getStatus()
        );

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoS.getStatus()
        );

        assertEquals(Rank.D, missaoD.getRank());
        assertEquals(Rank.S, missaoS.getRank());
    }

    @Test
    void deveAtualizarNomeERankDaMissao() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão original",
                Rank.D,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão atualizada",
                Rank.A
        );

        // ACT
        MissionResponseDTO resultado =
                missionService.atualizarMissao(missaoId, dto);

        // ASSERT - Verificar o DTO
        assertEquals(missaoId, resultado.getId());
        assertEquals("Missão atualizada", resultado.getNome());
        assertEquals(Rank.A, resultado.getRank());
        assertEquals(MissionStatus.DISPONIVEL, resultado.getStatus());

        // Verificar os dados persistidos
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals("Missão atualizada", missaoAtualizada.getNome());
        assertEquals(Rank.A, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveAtualizarMissaoInexistente() {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll().stream()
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
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.atualizarMissao(
                        missaoIdInexistente, dto
                )
        );

        assertEquals("Missão não encontrada", excecao.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertEquals(quantidadeAntes, missionRepository.count());
        assertFalse(missionRepository.existsById(missaoIdInexistente));
    }

    @Test
    void deveIniciarMissaoAoDiminuirRankExigido() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de rank alto",
                Rank.A,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setNome("Ninja Rank B");
        ninja.setEmail("missao.diminuir.rank@example.com");
        ninja.setIdade(25);
        ninja.setRank(Rank.B);
        ninja.setMissoes(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missao.getStatus()
        );

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência reduzida",
                Rank.C
        );

        // ACT
        missionService.atualizarMissao(missaoId, dto);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals(Rank.C, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMissoes());
        assertEquals(missaoId, ninjaAtualizado.getMissoes().getId());
    }

    @Test
    void deveDisponibilizarMissaoAoAumentarRankExigido() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão de exigência baixa",
                Rank.C,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setNome("Ninja Rank B");
        ninja.setEmail("missao.aumentar.rank@example.com");
        ninja.setIdade(25);
        ninja.setRank(Rank.B);
        ninja.setMissoes(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão com exigência maior",
                Rank.A
        );

        // ACT
        missionService.atualizarMissao(missaoId, dto);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals(Rank.A, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        // O ninja permanece vinculado
        assertNotNull(ninjaAtualizado.getMissoes());
        assertEquals(missaoId, ninjaAtualizado.getMissoes().getId());
    }

    @Test
    void deveManterMissaoEmAndamentoQuandoNinjaContinuaQualificado() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão em andamento",
                Rank.C,
                MissionStatus.EM_ANDAMENTO
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setNome("Ninja Rank A");
        ninja.setEmail("missao.mantem.qualificado@example.com");
        ninja.setIdade(25);
        ninja.setRank(Rank.A);
        ninja.setMissoes(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão atualizada com ninja qualificado",
                Rank.B
        );

        // ACT
        MissionResponseDTO resultado =
                missionService.atualizarMissao(missaoId, dto);

        // ASSERT - Verificar retorno
        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                resultado.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId).orElseThrow();

        assertEquals("Missão atualizada com ninja qualificado",
                missaoAtualizada.getNome());

        assertEquals(Rank.B, missaoAtualizada.getRank());

        assertEquals(
                MissionStatus.EM_ANDAMENTO,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMissoes());
        assertEquals(missaoId, ninjaAtualizado.getMissoes().getId());
    }

    @Test
    void deveAtualizarMissaoInativaSemAlterarStatus() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão inativa original",
                Rank.D,
                MissionStatus.INATIVA
        );

        Long missaoId = missao.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão inativa atualizada",
                Rank.A
        );

        // ACT
        MissionResponseDTO resultado =
                missionService.atualizarMissao(missaoId, dto);

        // ASSERT
        assertEquals(
                MissionStatus.INATIVA,
                resultado.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals("Missão inativa atualizada", missaoAtualizada.getNome());
        assertEquals(Rank.A, missaoAtualizada.getRank());
        assertEquals(MissionStatus.INATIVA, missaoAtualizada.getStatus());
    }

    @Test
    void deveAtualizarMissaoConcluidaSemAlterarStatus() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão concluída original",
                Rank.B,
                MissionStatus.CONCLUIDA
        );

        Long missaoId = missao.getId();

        MissionRequestDTO dto = new MissionRequestDTO(
                "Missão concluída atualizada",
                Rank.S
        );

        // ACT
        MissionResponseDTO resultado =
                missionService.atualizarMissao(missaoId, dto);

        // ASSERT
        assertEquals(
                MissionStatus.CONCLUIDA,
                resultado.getStatus()
        );

        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId).orElseThrow();

        assertEquals("Missão concluída atualizada", missaoAtualizada.getNome());
        assertEquals(Rank.S, missaoAtualizada.getRank());
        assertEquals(
                MissionStatus.CONCLUIDA,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void deveExcluirMissaoSemNinjasVinculados() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para exclusão",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        Long missaoId = missao.getId();

        assertTrue(missionRepository.existsById(missaoId));
        assertFalse(ninjaRepository.existsByMissoes_Id(missaoId));

        long quantidadeAntes = missionRepository.count();

        // ACT
        assertDoesNotThrow(
                () -> missionService.deletarMissao(missaoId)
        );

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoId));

        assertEquals(
                quantidadeAntes - 1,
                missionRepository.count()
        );
    }

    @Test
    void naoDeveExcluirMissaoComNinjasVinculados() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com ninja vinculado",
                Rank.B,
                MissionStatus.DISPONIVEL
        );

        NinjaModel ninja = new NinjaModel();
        ninja.setNome("Ninja vinculado");
        ninja.setEmail("ninja.exclusao.bloqueada@example.com");
        ninja.setIdade(25);
        ninja.setRank(Rank.D);
        ninja.setMissoes(missao);

        ninja = ninjaRepository.saveAndFlush(ninja);

        Long missaoId = missao.getId();
        Long ninjaId = ninja.getId();

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> missionService.deletarMissao(missaoId)
        );

        assertEquals(
                "Não é possível excluir uma missão que possui ninjas vinculados",
                excecao.getMessage()
        );

        // ASSERT - Consultar novamente o banco
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        NinjaModel ninjaAtualizado = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertNotNull(ninjaAtualizado.getMissoes());

        assertEquals(
                missaoId,
                ninjaAtualizado.getMissoes().getId()
        );

        assertEquals(
                quantidadeAntes,
                missionRepository.count()
        );
    }

    @Test
    void naoDeveExcluirMissaoInexistente() {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(missaoIdInexistente));

        long quantidadeAntes = missionRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.deletarMissao(missaoIdInexistente)
        );

        assertEquals(
                "Missão não encontrada",
                excecao.getMessage()
        );

        entityManager.flush();
        entityManager.clear();

        assertFalse(missionRepository.existsById(missaoIdInexistente));
        assertEquals(quantidadeAntes, missionRepository.count());
    }

    @Test
    void deveAtivarMissaoInativa() {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão para ativação",
                Rank.A,
                MissionStatus.INATIVA
        );

        Long missaoId = missao.getId();

        // ACT
        MissionResponseDTO resultado =
                missionService.ativarMissao(missaoId);

        // ASSERT - Verificar retorno
        assertEquals(missaoId, resultado.getId());
        assertEquals("Missão para ativação", resultado.getNome());
        assertEquals(Rank.A, resultado.getRank());

        assertEquals(
                MissionStatus.DISPONIVEL,
                resultado.getStatus()
        );

        // Confirmar persistência
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                MissionStatus.DISPONIVEL,
                missaoAtualizada.getStatus()
        );

        assertEquals("Missão para ativação", missaoAtualizada.getNome());
        assertEquals(Rank.A, missaoAtualizada.getRank());
    }

    @ParameterizedTest
    @EnumSource(
            value = MissionStatus.class,
            names = {"DISPONIVEL", "EM_ANDAMENTO", "CONCLUIDA"}
    )
    void naoDeveAtivarMissaoQueNaoEstaInativa(MissionStatus statusInicial) {

        // ARRANGE
        MissionModel missao = criarMissao(
                "Missão com ativação proibida",
                Rank.B,
                statusInicial
        );

        Long missaoId = missao.getId();

        // ACT + ASSERT
        BusinessRuleException excecao = assertThrows(
                BusinessRuleException.class,
                () -> missionService.ativarMissao(missaoId)
        );

        assertEquals(
                "Só é possível ativar uma missão inativa",
                excecao.getMessage()
        );

        // ASSERT - Verificar que o status foi preservado
        entityManager.flush();
        entityManager.clear();

        MissionModel missaoAtualizada = missionRepository
                .findById(missaoId)
                .orElseThrow();

        assertEquals(
                statusInicial,
                missaoAtualizada.getStatus()
        );
    }

    @Test
    void naoDeveAtivarMissaoInexistente() {

        // ARRANGE
        Long missaoIdInexistente = missionRepository.findAll().stream()
                .map(MissionModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(missionRepository.existsById(missaoIdInexistente));

        // ACT + ASSERT
        ResourceNotFoundException excecao = assertThrows(
                ResourceNotFoundException.class,
                () -> missionService.ativarMissao(missaoIdInexistente)
        );

        assertEquals(
                "Missão não encontrada",
                excecao.getMessage()
        );

        assertFalse(missionRepository.existsById(missaoIdInexistente));
    }









}