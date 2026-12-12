
package lucassena.ninjamanagement.ninja;

import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.missionstatus.MissionStatusService;
import lucassena.ninjamanagement.mission.MissionModel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Locale;

@Service
public class NinjaService {

    private final NinjaRepository ninjaRepository;
    private final NinjaMapper ninjaMapper;
    private final MissionStatusService missionStatusService;

    public NinjaService(
            NinjaRepository ninjaRepository,
            NinjaMapper ninjaMapper,
            MissionStatusService missionStatusService) {

        this.ninjaRepository = ninjaRepository;
        this.ninjaMapper = ninjaMapper;
        this.missionStatusService = missionStatusService;
    }

    // =========================
    // CONSULTAS
    // =========================


    @Transactional(readOnly = true)
    public Page<NinjaResponseDTO> listNinjas(Pageable pageable) {

        return ninjaRepository.findAll(pageable)
                .map(ninjaMapper::map);
    }


    @Transactional(readOnly = true)
    public NinjaResponseDTO getNinjaById(Long ninjaId) {

        NinjaModel ninja = findById(ninjaId);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // CADASTRO
    // =========================

    public NinjaResponseDTO createNinja(NinjaRequestDTO ninjaDTO) {

        String normalizedEmail = normalizeEmail(ninjaDTO.getEmail());

        if (ninjaRepository.existsByEmail(normalizedEmail)) {
            throw new BusinessRuleException("Email já cadastrado");
        }

        NinjaModel ninja = ninjaMapper.map(ninjaDTO);
        ninja.setEmail(normalizedEmail);

        NinjaModel savedNinja = ninjaRepository.save(ninja);

        return ninjaMapper.map(savedNinja);
    }

    // =========================
    // ATUALIZAÇÃO
    // =========================

    @Transactional
    public NinjaResponseDTO updateNinja(
            Long id,
            NinjaRequestDTO ninjaDTO) {

        NinjaModel ninja = findById(id);

        String normalizedEmail = normalizeEmail(ninjaDTO.getEmail());

        if (ninjaRepository.existsByEmailAndIdNot(normalizedEmail, id)) {
            throw new BusinessRuleException("Email já cadastrado");
        }

        MissionModel mission = ninja.getMission();

        ninja.setName(ninjaDTO.getName());
        ninja.setEmail(normalizedEmail);
        ninja.setAge(ninjaDTO.getAge());
        ninja.setRank(ninjaDTO.getRank());

        NinjaModel savedNinja = ninjaRepository.save(ninja);

        if (mission != null) {
            ninjaRepository.flush();
            missionStatusService.reevaluateStatus(mission);
        }

        return ninjaMapper.map(savedNinja);
    }

    // =========================
    // MÉTODOS INTERNOS
    // =========================

    private NinjaModel findById(Long id) {

        return ninjaRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ninja não encontrado"));
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
