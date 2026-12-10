
package lucassena.ninjamanagement.ninjamission;

import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.missionstatus.MissionStatusService;
import lucassena.ninjamanagement.mission.*;
import lucassena.ninjamanagement.ninja.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NinjaMissionService {

    private final NinjaRepository ninjaRepository;
    private final MissionRepository missionRepository;
    private final MissionStatusService missionStatusService;
    private final NinjaMapper ninjaMapper;
    private final MissionMapper missionMapper;

    public NinjaMissionService(
            NinjaRepository ninjaRepository,
            MissionRepository missionRepository,
            MissionStatusService missionStatusService,
            NinjaMapper ninjaMapper,
            MissionMapper missionMapper) {

        this.ninjaRepository = ninjaRepository;
        this.missionRepository = missionRepository;
        this.missionStatusService = missionStatusService;
        this.ninjaMapper = ninjaMapper;
        this.missionMapper = missionMapper;
    }

    // =========================
    // ATRIBUIÇÃO
    // =========================

    @Transactional
    public NinjaResponseDTO atribuirMissao(
            Long ninjaId, Long missaoId) {

        NinjaModel ninja = buscarNinja(ninjaId);

        if (ninja.getMissoes() != null) {
            throw new BusinessRuleException(
                    "Ninja já possui uma missão");
        }

        MissionModel missao = buscarMissao(missaoId);

        validarMissaoParaReceberNinja(missao);

        ninja.setMissoes(missao);

        NinjaModel ninjaSalvo =
                ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reavaliarStatus(missao);

        return ninjaMapper.map(ninjaSalvo);
    }

    // =========================
    // REMOÇÃO DE VÍNCULO
    // =========================

    @Transactional
    public NinjaResponseDTO removerMissao(Long ninjaId) {

        NinjaModel ninja = buscarNinja(ninjaId);

        if (ninja.getMissoes() == null) {
            throw new BusinessRuleException(
                    "Ninja não possui uma missão");
        }

        MissionModel missao = ninja.getMissoes();

        ninja.setMissoes(null);

        ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reavaliarStatus(missao);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // TRANSFERÊNCIA
    // =========================

    @Transactional
    public NinjaResponseDTO transferirMissao(
            Long ninjaId, Long novaMissaoId) {

        NinjaModel ninja = buscarNinja(ninjaId);

        if (ninja.getMissoes() == null) {
            throw new BusinessRuleException(
                    "Ninja não possui uma missão");
        }

        MissionModel missaoAtual = ninja.getMissoes();
        MissionModel novaMissao = buscarMissao(novaMissaoId);

        if (missaoAtual.getId().equals(novaMissao.getId())) {
            throw new BusinessRuleException(
                    "Ninja já está atribuído a esta missão");
        }

        validarMissaoParaReceberNinja(novaMissao);

        if (missaoAtual.getStatus() == MissionStatus.EM_ANDAMENTO
                && missionStatusService.ninjaQualificadoParaMissao(
                ninja, missaoAtual)
                && !existeOutroNinjaQualificado(ninja, missaoAtual)) {

            throw new BusinessRuleException(
                    "Transferência não permitida: o ninja é o último qualificado da missão em andamento");
        }

        ninja.setMissoes(novaMissao);

        ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reavaliarStatus(missaoAtual);
        missionStatusService.reavaliarStatus(novaMissao);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // EXCLUSÃO DE NINJA
    // =========================

    @Transactional
    public void deletarNinja(Long id) {

        NinjaModel ninja = buscarNinja(id);

        MissionModel missao = ninja.getMissoes();

        ninjaRepository.delete(ninja);
        ninjaRepository.flush();

        if (missao != null) {
            missionStatusService.reavaliarStatus(missao);
        }
    }

    // =========================
    // INATIVAÇÃO DE MISSÃO
    // =========================

    @Transactional
    public MissionResponseDTO inativarMissao(Long id) {

        MissionModel missao = buscarMissao(id);

        if (missao.getStatus() == MissionStatus.CONCLUIDA) {
            throw new BusinessRuleException(
                    "Não é possível inativar uma missão concluída");
        }

        missao.setStatus(MissionStatus.INATIVA);

        removerTodosOsVinculos(missao.getId());

        MissionModel missaoSalva =
                missionRepository.save(missao);

        return missionMapper.map(missaoSalva);
    }

    // =========================
    // CONCLUSÃO DE MISSÃO
    // =========================

    @Transactional
    public MissionResponseDTO concluirMissao(Long id) {

        MissionModel missao = buscarMissao(id);

        if (missao.getStatus() != MissionStatus.EM_ANDAMENTO) {
            throw new BusinessRuleException(
                    "Só é possível concluir uma missão em andamento");
        }

        missao.setStatus(MissionStatus.CONCLUIDA);

        removerTodosOsVinculos(missao.getId());

        MissionModel missaoSalva =
                missionRepository.save(missao);

        return missionMapper.map(missaoSalva);
    }

    // =========================
    // MÉTODOS AUXILIARES
    // =========================

    private NinjaModel buscarNinja(Long id) {

        return ninjaRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ninja não encontrado"));
    }

    private MissionModel buscarMissao(Long id) {

        return missionRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Missão não encontrada"));
    }

    private void validarMissaoParaReceberNinja(
            MissionModel missao) {

        if (missao.getStatus() == MissionStatus.INATIVA) {
            throw new BusinessRuleException(
                    "Não é possível atribuir ninja a uma missão inativa");
        }

        if (missao.getStatus() == MissionStatus.CONCLUIDA) {
            throw new BusinessRuleException(
                    "Não é possível atribuir ninja a uma missão concluída");
        }
    }

    private boolean existeOutroNinjaQualificado(
            NinjaModel ninja, MissionModel missao) {

        List<NinjaModel> ninjas =
                ninjaRepository.findByMissoes_Id(missao.getId());

        return ninjas.stream()
                .filter(n -> !n.getId().equals(ninja.getId()))
                .anyMatch(n ->
                        missionStatusService.ninjaQualificadoParaMissao(
                                n, missao));
    }

    private void removerTodosOsVinculos(Long missaoId) {

        List<NinjaModel> ninjas =
                ninjaRepository.findByMissoes_Id(missaoId);

        for (NinjaModel ninja : ninjas) {
            ninja.setMissoes(null);
        }

        ninjaRepository.saveAllAndFlush(ninjas);
    }
}
