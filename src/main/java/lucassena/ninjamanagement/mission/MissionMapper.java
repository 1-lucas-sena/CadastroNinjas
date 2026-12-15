package lucassena.ninjamanagement.mission;

import org.springframework.stereotype.Component;

@Component
public class MissionMapper {

    public MissionModel map(MissionRequestDTO missionRequest) {
        MissionModel mission = new MissionModel();

        mission.setName(missionRequest.name());
        mission.setRank(missionRequest.rank());

        return mission;
    }

    public MissionResponseDTO map(MissionModel mission) {
        return new MissionResponseDTO(
                mission.getId(),
                mission.getName(),
                mission.getRank(),
                mission.getStatus()
        );
    }
}
