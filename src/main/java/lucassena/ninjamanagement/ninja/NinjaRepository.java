
package lucassena.ninjamanagement.ninja;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NinjaRepository
        extends JpaRepository<NinjaModel, Long> {

    List<NinjaModel> findByMission_Id(Long missaoId);

    boolean existsByMission_Id(Long missaoId);

    boolean existsByEmail(String email);

    boolean existsByEmailAndIdNot(String email, Long id);
}
