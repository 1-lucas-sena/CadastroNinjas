package lucassena.ninjamanagement.ninja;

import org.springframework.stereotype.Component;

@Component
public class NinjaMapper {

    public NinjaModel map(NinjaRequestDTO ninjaDTO) {
        NinjaModel ninjaModel = new NinjaModel();

        ninjaModel.setName(ninjaDTO.name());
        ninjaModel.setEmail(ninjaDTO.email());
        ninjaModel.setAge(ninjaDTO.age());
        ninjaModel.setRank(ninjaDTO.rank());

        return ninjaModel;
    }

    public NinjaResponseDTO map(NinjaModel ninjaModel) {
        Long missionId = ninjaModel.getMission() != null
                ? ninjaModel.getMission().getId()
                : null;

        return new NinjaResponseDTO(
                ninjaModel.getId(),
                ninjaModel.getName(),
                ninjaModel.getEmail(),
                ninjaModel.getAge(),
                ninjaModel.getRank(),
                missionId
        );
    }
}
