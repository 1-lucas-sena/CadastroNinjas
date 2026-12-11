
package lucassena.ninjamanagement.mission;

import org.springframework.stereotype.Component;

@Component
public class MissionMapper {

    public MissionModel map(MissionRequestDTO missionRequest) {

        MissionModel mission = new MissionModel();

        mission.setName(missionRequest.getName());
        mission.setRank(missionRequest.getRank());

        return mission;
    }

    public MissionResponseDTO map(MissionModel mission) {

        MissionResponseDTO missionResponse = new MissionResponseDTO();

        missionResponse.setId(mission.getId());
        missionResponse.setName(mission.getName());
        missionResponse.setRank(mission.getRank());
        missionResponse.setStatus(mission.getStatus());

        return missionResponse;
    }
}
