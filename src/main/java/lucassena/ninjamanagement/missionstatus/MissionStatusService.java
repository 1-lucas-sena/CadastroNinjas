
package lucassena.ninjamanagement.missionstatus;

import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MissionStatusService {

    private final NinjaRepository ninjaRepository;
    private final MissionRepository missionRepository;

    public MissionStatusService(
            NinjaRepository ninjaRepository,
            MissionRepository missionRepository) {

        this.ninjaRepository = ninjaRepository;
        this.missionRepository = missionRepository;
    }

    // =========================
    // QUALIFICAÇÃO
    // =========================

    public boolean isNinjaQualifiedForMission(
            NinjaModel ninja,
            MissionModel mission) {

        return ninja.getRank()
                .isGreaterThanOrEqualTo(mission.getRank());
    }

    // =========================
    // REAVALIAÇÃO DE STATUS
    // =========================

    @Transactional(propagation = Propagation.MANDATORY)
    public void reevaluateStatus(MissionModel mission) {

        if (mission.getStatus() == MissionStatus.INATIVA
                || mission.getStatus() == MissionStatus.CONCLUIDA) {
            return;
        }

        List<NinjaModel> ninjas =
                ninjaRepository.findByMission_Id(mission.getId());

        boolean hasQualifiedNinja = ninjas.stream()
                .anyMatch(ninja ->
                        isNinjaQualifiedForMission(ninja, mission));

        if (hasQualifiedNinja) {
            mission.setStatus(MissionStatus.EM_ANDAMENTO);
        } else {
            mission.setStatus(MissionStatus.DISPONIVEL);
        }

        missionRepository.save(mission);
    }
}
