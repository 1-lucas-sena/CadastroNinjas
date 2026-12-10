
package lucassena.ninjamanagement.mission;

import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.missionstatus.MissionStatusService;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
public class MissionService {

    private final MissionRepository missionRepository;
    private final MissionMapper missionMapper;
    private final NinjaRepository ninjaRepository;
    private final MissionStatusService missionStatusService;

    public MissionService(
            MissionRepository missionRepository,
            MissionMapper missionMapper,
            NinjaRepository ninjaRepository,
            MissionStatusService missionStatusService) {

        this.missionRepository = missionRepository;
        this.missionMapper = missionMapper;
        this.ninjaRepository = ninjaRepository;
        this.missionStatusService = missionStatusService;
    }

    // =========================
    // CONSULTAS
    // =========================


    @Transactional(readOnly = true)
    public Page<MissionResponseDTO> listarMissoes(Pageable pageable) {

        return missionRepository.findAll(pageable)
                .map(missionMapper::map);
    }


    @Transactional(readOnly = true)
    public MissionResponseDTO listarMissoesPorId(Long id) {

        MissionModel missao = buscarPorId(id);

        return missionMapper.map(missao);
    }

    // =========================
    // CRUD
    // =========================

    public MissionResponseDTO criarMissao(
            MissionRequestDTO missaoDTO) {

        MissionModel missao = missionMapper.map(missaoDTO);

        missao.setStatus(MissionStatus.DISPONIVEL);

        MissionModel missaoSalva =
                missionRepository.save(missao);

        return missionMapper.map(missaoSalva);
    }

    @Transactional
    public MissionResponseDTO atualizarMissao(
            Long id,
            MissionRequestDTO missaoDTO) {

        MissionModel missao = buscarPorId(id);

        missao.setNome(missaoDTO.getNome());
        missao.setRank(missaoDTO.getRank());

        MissionModel missaoSalva =
                missionRepository.save(missao);

        missionStatusService.reavaliarStatus(missaoSalva);

        return missionMapper.map(missaoSalva);
    }

    @Transactional
    public void deletarMissao(Long id) {

        MissionModel missao = buscarPorId(id);

        if (ninjaRepository.existsByMissoes_Id(id)) {
            throw new BusinessRuleException(
                    "Não é possível excluir uma missão que possui ninjas vinculados");
        }

        missionRepository.delete(missao);
    }

    // =========================
    // ATIVAÇÃO
    // =========================

    @Transactional
    public MissionResponseDTO ativarMissao(Long id) {

        MissionModel missao = buscarPorId(id);

        if (missao.getStatus() != MissionStatus.INATIVA) {
            throw new BusinessRuleException(
                    "Só é possível ativar uma missão inativa");
        }

        missao.setStatus(MissionStatus.DISPONIVEL);

        MissionModel missaoAtivada =
                missionRepository.save(missao);

        return missionMapper.map(missaoAtivada);
    }

    // =========================
    // MÉTODOS INTERNOS
    // =========================

    private MissionModel buscarPorId(Long id) {

        return missionRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Missão não encontrada"));
    }
}
