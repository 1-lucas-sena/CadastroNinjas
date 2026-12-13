
package lucassena.ninjamanagement.missionhistory;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class MissionHistoryMapper {

    public MissionHistoryResponseDTO map(
            MissionHistoryModel history) {

        List<MissionHistoryNinjaResponseDTO> participants =
                history.getParticipants().stream()
                        .map(participant ->
                                new MissionHistoryNinjaResponseDTO(
                                        participant.getNinjaId(),
                                        participant.getNinjaName(),
                                        participant.getNinjaRank()
                                )
                        )
                        .toList();

        return new MissionHistoryResponseDTO(
                history.getId(),
                history.getMissionId(),
                history.getMissionName(),
                history.getMissionRank(),
                history.getCompletedAt(),
                participants
        );
    }
}
