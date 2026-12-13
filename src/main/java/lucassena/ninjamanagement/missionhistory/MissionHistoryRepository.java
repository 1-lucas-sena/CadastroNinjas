
package lucassena.ninjamanagement.missionhistory;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MissionHistoryRepository
        extends JpaRepository<MissionHistoryModel, Long> {

    @EntityGraph(attributePaths = "participants")
    @Query("""
            SELECT h
            FROM MissionHistoryModel h
            ORDER BY h.completedAt DESC, h.id DESC
            """)
    List<MissionHistoryModel> findAllWithParticipants();

    @EntityGraph(attributePaths = "participants")
    @Query("""
            SELECT h
            FROM MissionHistoryModel h
            WHERE h.id = :id
            """)
    Optional<MissionHistoryModel> findByIdWithParticipants(
            @Param("id") Long id
    );

    @EntityGraph(attributePaths = "participants")
    @Query("""
            SELECT DISTINCT h
            FROM MissionHistoryModel h
            JOIN h.participants p
            WHERE p.ninjaId = :ninjaId
            ORDER BY h.completedAt DESC, h.id DESC
            """)
    List<MissionHistoryModel> findByNinjaIdWithParticipants(
            @Param("ninjaId") Long ninjaId
    );
}
