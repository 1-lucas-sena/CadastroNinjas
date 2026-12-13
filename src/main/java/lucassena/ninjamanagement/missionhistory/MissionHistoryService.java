
package lucassena.ninjamanagement.missionhistory;

import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.ninja.NinjaModel;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class MissionHistoryService {

    private final MissionHistoryRepository missionHistoryRepository;
    private final MissionHistoryMapper missionHistoryMapper;

    public MissionHistoryService(
            MissionHistoryRepository missionHistoryRepository,
            MissionHistoryMapper missionHistoryMapper) {

        this.missionHistoryRepository = missionHistoryRepository;
        this.missionHistoryMapper = missionHistoryMapper;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordCompletedMission(
            MissionModel mission,
            List<NinjaModel> ninjas) {

        MissionHistoryModel history = new MissionHistoryModel();

        history.setMissionId(mission.getId());
        history.setMissionName(mission.getName());
        history.setMissionRank(mission.getRank());
        history.setCompletedAt(OffsetDateTime.now(ZoneOffset.UTC));

        for (NinjaModel ninja : ninjas) {

            MissionHistoryNinjaModel participant =
                    new MissionHistoryNinjaModel();

            participant.setHistory(history);
            participant.setNinjaId(ninja.getId());
            participant.setNinjaName(ninja.getName());
            participant.setNinjaRank(ninja.getRank());

            history.getParticipants().add(participant);
        }

        missionHistoryRepository.save(history);
    }

    @Transactional(readOnly = true)
    public List<MissionHistoryResponseDTO> findAllHistory() {

        return missionHistoryRepository.findAllWithParticipants()
                .stream()
                .map(missionHistoryMapper::map)
                .toList();
    }

    @Transactional(readOnly = true)
    public MissionHistoryResponseDTO findHistoryById(Long id) {

        MissionHistoryModel history =
                missionHistoryRepository.findByIdWithParticipants(id)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Histórico de missão não encontrado"
                                )
                        );

        return missionHistoryMapper.map(history);
    }

    @Transactional(readOnly = true)
    public List<MissionHistoryResponseDTO> findHistoryByNinjaId(
            Long ninjaId) {

        return missionHistoryRepository
                .findByNinjaIdWithParticipants(ninjaId)
                .stream()
                .map(missionHistoryMapper::map)
                .toList();
    }
}
