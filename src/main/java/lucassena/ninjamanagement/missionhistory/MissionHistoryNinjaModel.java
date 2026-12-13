
package lucassena.ninjamanagement.missionhistory;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lucassena.ninjamanagement.util.Rank;

@Entity
@Table(name = "tb_mission_history_ninja")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MissionHistoryNinjaModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "history_id", nullable = false)
    private MissionHistoryModel history;

    @Column(name = "ninja_id", nullable = false)
    private Long ninjaId;

    @Column(name = "ninja_name", nullable = false)
    private String ninjaName;

    @Enumerated(EnumType.STRING)
    @Column(name = "ninja_rank", nullable = false)
    private Rank ninjaRank;
}
