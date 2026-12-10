
package lucassena.ninjamanagement.mission;

import org.springframework.stereotype.Component;

@Component
public class MissionMapper {

    public MissionModel map(MissionRequestDTO missoesDTO) {

        MissionModel missionModel = new MissionModel();

        missionModel.setNome(missoesDTO.getNome());
        missionModel.setRank(missoesDTO.getRank());

        return missionModel;
    }

    public MissionResponseDTO map(MissionModel missionModel) {

        MissionResponseDTO missoesDTO = new MissionResponseDTO();

        missoesDTO.setId(missionModel.getId());
        missoesDTO.setNome(missionModel.getNome());
        missoesDTO.setRank(missionModel.getRank());
        missoesDTO.setStatus(missionModel.getStatus());

        return missoesDTO;
    }
}
