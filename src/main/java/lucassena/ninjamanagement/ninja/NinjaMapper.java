
package lucassena.ninjamanagement.ninja;

import org.springframework.stereotype.Component;

@Component
public class NinjaMapper {

    public NinjaModel map(NinjaRequestDTO ninjaDTO) {

        NinjaModel ninjaModel = new NinjaModel();

        ninjaModel.setName(ninjaDTO.getName());
        ninjaModel.setEmail(ninjaDTO.getEmail());
        ninjaModel.setAge(ninjaDTO.getAge());
        ninjaModel.setRank(ninjaDTO.getRank());

        return ninjaModel;
    }

    public NinjaResponseDTO map(NinjaModel ninjaModel) {

        NinjaResponseDTO ninjaDTO = new NinjaResponseDTO();

        ninjaDTO.setId(ninjaModel.getId());
        ninjaDTO.setName(ninjaModel.getName());
        ninjaDTO.setEmail(ninjaModel.getEmail());
        ninjaDTO.setAge(ninjaModel.getAge());
        ninjaDTO.setRank(ninjaModel.getRank());

        ninjaDTO.setMissionId(
                ninjaModel.getMission() != null
                        ? ninjaModel.getMission().getId()
                        : null
        );

        return ninjaDTO;
    }
}
