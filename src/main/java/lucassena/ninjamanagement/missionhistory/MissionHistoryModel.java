
package lucassena.ninjamanagement.missionhistory;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lucassena.ninjamanagement.util.Rank;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tb_mission_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MissionHistoryModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "mission_id", nullable = false)
    private Long missionId;

    @Column(name = "mission_name", nullable = false)
    private String missionName;

    @Enumerated(EnumType.STRING)
    @Column(name = "mission_rank", nullable = false)
    private Rank missionRank;

    @Column(name = "completed_at", nullable = false)
    private OffsetDateTime completedAt;

    @OneToMany(
            mappedBy = "history",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<MissionHistoryNinjaModel> participants =
            new ArrayList<>();
}
