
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
    public Page<MissionResponseDTO> listMissions(Pageable pageable) {

        return missionRepository.findAll(pageable)
                .map(missionMapper::map);
    }


    @Transactional(readOnly = true)
    public MissionResponseDTO getMissionById(Long id) {

        MissionModel mission = findById(id);

        return missionMapper.map(mission);
    }

    // =========================
    // CRUD
    // =========================

    public MissionResponseDTO createMission(
            MissionRequestDTO missionDTO) {

        MissionModel mission = missionMapper.map(missionDTO);

        mission.setStatus(MissionStatus.DISPONIVEL);

        MissionModel savedMission =
                missionRepository.save(mission);

        return missionMapper.map(savedMission);
    }

    @Transactional
    public MissionResponseDTO updateMission(
            Long id,
            MissionRequestDTO missionDTO) {

        MissionModel mission = findById(id);

        mission.setName(missionDTO.getName());
        mission.setRank(missionDTO.getRank());

        MissionModel savedMission =
                missionRepository.save(mission);

        missionStatusService.reevaluateStatus(savedMission);

        return missionMapper.map(savedMission);
    }

    @Transactional
    public void deleteMission(Long id) {

        MissionModel mission = findById(id);

        if (ninjaRepository.existsByMission_Id(id)) {
            throw new BusinessRuleException(
                    "Não é possível excluir uma missão que possui ninjas vinculados");
        }

        missionRepository.delete(mission);
    }

    // =========================
    // ATIVAÇÃO
    // =========================

    @Transactional
    public MissionResponseDTO activateMission(Long id) {

        MissionModel mission = findById(id);

        if (mission.getStatus() != MissionStatus.INATIVA) {
            throw new BusinessRuleException(
                    "Só é possível ativar uma missão inativa");
        }

        mission.setStatus(MissionStatus.DISPONIVEL);

        MissionModel activatedMission =
                missionRepository.save(mission);

        return missionMapper.map(activatedMission);
    }

    // =========================
    // MÉTODOS INTERNOS
    // =========================

    private MissionModel findById(Long id) {

        return missionRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Missão não encontrada"));
    }
}
