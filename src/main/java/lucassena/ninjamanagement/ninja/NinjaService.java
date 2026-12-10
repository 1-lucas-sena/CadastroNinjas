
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
    public Page<NinjaResponseDTO> listarNinjas(Pageable pageable) {

        return ninjaRepository.findAll(pageable)
                .map(ninjaMapper::map);
    }


    @Transactional(readOnly = true)
    public NinjaResponseDTO listarNinjasPorId(Long ninjaID) {

        NinjaModel ninja = buscarPorId(ninjaID);

        return ninjaMapper.map(ninja);
    }

    // =========================
    // CADASTRO
    // =========================

    public NinjaResponseDTO criarNinja(NinjaRequestDTO ninjaDTO) {

        String emailNormalizado = normalizarEmail(ninjaDTO.getEmail());

        if (ninjaRepository.existsByEmail(emailNormalizado)) {
            throw new BusinessRuleException("Email já cadastrado");
        }

        NinjaModel ninja = ninjaMapper.map(ninjaDTO);
        ninja.setEmail(emailNormalizado);

        NinjaModel ninjaSalvo = ninjaRepository.save(ninja);

        return ninjaMapper.map(ninjaSalvo);
    }

    // =========================
    // ATUALIZAÇÃO
    // =========================

    @Transactional
    public NinjaResponseDTO atualizarNinja(
            Long id,
            NinjaRequestDTO ninjaDTO) {

        NinjaModel ninja = buscarPorId(id);

        String emailNormalizado = normalizarEmail(ninjaDTO.getEmail());

        if (ninjaRepository.existsByEmailAndIdNot(emailNormalizado, id)) {
            throw new BusinessRuleException("Email já cadastrado");
        }

        MissionModel missao = ninja.getMissoes();

        ninja.setNome(ninjaDTO.getNome());
        ninja.setEmail(emailNormalizado);
        ninja.setIdade(ninjaDTO.getIdade());
        ninja.setRank(ninjaDTO.getRank());

        NinjaModel ninjaSalvo = ninjaRepository.save(ninja);

        if (missao != null) {
            ninjaRepository.flush();
            missionStatusService.reavaliarStatus(missao);
        }

        return ninjaMapper.map(ninjaSalvo);
    }

    // =========================
    // MÉTODOS INTERNOS
    // =========================

    private NinjaModel buscarPorId(Long id) {

        return ninjaRepository.findById(id)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Ninja não encontrado"));
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
