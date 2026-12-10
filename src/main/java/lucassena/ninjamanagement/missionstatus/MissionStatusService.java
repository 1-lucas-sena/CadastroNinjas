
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

    public boolean ninjaQualificadoParaMissao(
            NinjaModel ninja,
            MissionModel missao) {

        return ninja.getRank()
                .eMaiorOuIgual(missao.getRank());
    }

    // =========================
    // REAVALIAÇÃO DE STATUS
    // =========================

    @Transactional(propagation = Propagation.MANDATORY)
    public void reavaliarStatus(MissionModel missao) {

        if (missao.getStatus() == MissionStatus.INATIVA
                || missao.getStatus() == MissionStatus.CONCLUIDA) {
            return;
        }

        List<NinjaModel> ninjas =
                ninjaRepository.findByMissoes_Id(missao.getId());

        boolean existeNinjaQualificado = ninjas.stream()
                .anyMatch(ninja ->
                        ninjaQualificadoParaMissao(ninja, missao));

        if (existeNinjaQualificado) {
            missao.setStatus(MissionStatus.EM_ANDAMENTO);
        } else {
            missao.setStatus(MissionStatus.DISPONIVEL);
        }

        missionRepository.save(missao);
    }
}
