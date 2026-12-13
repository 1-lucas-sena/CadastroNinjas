
package lucassena.ninjamanagement.ninjamission;

import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.missionstatus.MissionStatusService;
import lucassena.ninjamanagement.mission.*;
import lucassena.ninjamanagement.ninja.*;
import lucassena.ninjamanagement.missionhistory.MissionHistoryService;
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
    private final MissionHistoryService missionHistoryService;

    public NinjaMissionService(
            NinjaRepository ninjaRepository,
            MissionRepository missionRepository,
            MissionStatusService missionStatusService,
            NinjaMapper ninjaMapper,
            MissionMapper missionMapper,
            MissionHistoryService missionHistoryService) {

        this.ninjaRepository = ninjaRepository;
        this.missionRepository = missionRepository;
        this.missionStatusService = missionStatusService;
        this.ninjaMapper = ninjaMapper;
        this.missionMapper = missionMapper;
        this.missionHistoryService = missionHistoryService;
    }

    // =========================
    // ATRIBUIÇÃO
    // =========================

    @Transactional
    public NinjaResponseDTO assignMission(
            Long ninjaId, Long missionId) {

        NinjaModel ninja = findNinjaById(ninjaId);

        if (ninja.getMission() != null) {
            throw new BusinessRuleException(
                    "Ninja já possui uma missão");
        }

        MissionModel mission = findMissionById(missionId);

        validateMissionForAssignment(mission);

        ninja.setMission(mission);

        NinjaModel savedNinja =
                ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reevaluateStatus(mission);

        return ninjaMapper.map(savedNinja);
    }

    // =========================
    // REMOÇÃO DE VÍNCULO
    // =========================

    @Transactional
    public NinjaResponseDTO removeMission(Long ninjaId) {

        NinjaModel ninja = findNinjaById(ninjaId);

        if (ninja.getMission() == null) {
            throw new BusinessRuleException(
                    "Ninja não possui uma missão");
        }

        MissionModel mission = ninja.getMission();

        ninja.setMission(null);

        ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reevaluateStatus(mission);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // TRANSFERÊNCIA
    // =========================

    @Transactional
    public NinjaResponseDTO transferMission(
            Long ninjaId, Long newMissionId) {

        NinjaModel ninja = findNinjaById(ninjaId);

        if (ninja.getMission() == null) {
            throw new BusinessRuleException(
                    "Ninja não possui uma missão");
        }

        MissionModel currentMission = ninja.getMission();
        MissionModel newMission = findMissionById(newMissionId);

        if (currentMission.getId().equals(newMission.getId())) {
            throw new BusinessRuleException(
                    "Ninja já está atribuído a esta missão");
        }

        validateMissionForAssignment(newMission);

        if (currentMission.getStatus() == MissionStatus.IN_PROGRESS
                && missionStatusService.isNinjaQualifiedForMission(
                ninja, currentMission)
                && !hasAnotherQualifiedNinja(ninja, currentMission)) {

            throw new BusinessRuleException(
                    "Transferência não permitida: o ninja é o último qualificado da missão em andamento");
        }

        ninja.setMission(newMission);

        ninjaRepository.saveAndFlush(ninja);

        missionStatusService.reevaluateStatus(currentMission);
        missionStatusService.reevaluateStatus(newMission);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // EXCLUSÃO DE NINJA
    // =========================

    @Transactional
    public void deleteNinja(Long id) {

        NinjaModel ninja = findNinjaById(id);

        MissionModel mission = ninja.getMission();

        ninjaRepository.delete(ninja);
        ninjaRepository.flush();

        if (mission != null) {
            missionStatusService.reevaluateStatus(mission);
        }
    }

    // =========================
    // INATIVAÇÃO DE MISSÃO
    // =========================

    @Transactional
    public MissionResponseDTO deactivateMission(Long id) {

        MissionModel mission = findMissionById(id);

        if (mission.getStatus() == MissionStatus.COMPLETED) {
            throw new BusinessRuleException(
                    "Não é possível inativar uma missão concluída");
        }

        mission.setStatus(MissionStatus.INACTIVE);

        removeAllMissionAssignments(mission.getId());

        MissionModel savedMission =
                missionRepository.save(mission);

        return missionMapper.map(savedMission);
    }

    // =========================
    // CONCLUSÃO DE MISSÃO
    // =========================


    @Transactional
    public MissionResponseDTO completeMission(Long id) {

        MissionModel mission = findMissionById(id);

        if (mission.getStatus() != MissionStatus.IN_PROGRESS) {
            throw new BusinessRuleException(
                    "Só é possível concluir uma missão em andamento");
        }

        List<NinjaModel> ninjas =
                ninjaRepository.findByMission_Id(mission.getId());

        missionHistoryService.recordCompletedMission(mission, ninjas);

        mission.setStatus(MissionStatus.COMPLETED);

        removeAllMissionAssignments(mission.getId());

        MissionModel savedMission =
                missionRepository.save(mission);

        return missionMapper.map(savedMission);
    }


    // =========================
    // MÉTODOS AUXILIARES
    // =========================

    private NinjaModel findNinjaById(Long id) {

        return ninjaRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ninja não encontrado"));
    }

    private MissionModel findMissionById(Long id) {

        return missionRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Missão não encontrada"));
    }

    private void validateMissionForAssignment(
            MissionModel mission) {

        if (mission.getStatus() == MissionStatus.INACTIVE) {
            throw new BusinessRuleException(
                    "Não é possível atribuir ninja a uma missão inativa");
        }

        if (mission.getStatus() == MissionStatus.COMPLETED) {
            throw new BusinessRuleException(
                    "Não é possível atribuir ninja a uma missão concluída");
        }
    }

    private boolean hasAnotherQualifiedNinja(
            NinjaModel ninja, MissionModel mission) {

        List<NinjaModel> ninjas =
                ninjaRepository.findByMission_Id(mission.getId());

        return ninjas.stream()
                .filter(n -> !n.getId().equals(ninja.getId()))
                .anyMatch(n ->
                        missionStatusService.isNinjaQualifiedForMission(
                                n, mission));
    }

    private void removeAllMissionAssignments(Long missionId) {

        List<NinjaModel> ninjas =
                ninjaRepository.findByMission_Id(missionId);

        for (NinjaModel ninja : ninjas) {
            ninja.setMission(null);
        }

        ninjaRepository.saveAllAndFlush(ninjas);
    }
}
