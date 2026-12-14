package lucassena.ninjamanagement.missionhistory;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.ninja.NinjaModel;
import lucassena.ninjamanagement.ninja.NinjaRepository;
import lucassena.ninjamanagement.ninjamission.NinjaMissionService;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MissionHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private NinjaMissionService ninjaMissionService;

    @Autowired
    private MissionHistoryRepository missionHistoryRepository;

    @Autowired
    private EntityManager entityManager;

    // =====================================================
    // 1. LIST HISTORIES WITH RECORDS
    // =====================================================

    @Test
    void shouldListHistoriesWithParticipants() throws Exception {
        MissionModel mission = createMission(
                "Proteção da Vila da Folha",
                Rank.B
        );

        NinjaModel naruto = createNinja(
                "Naruto",
                "naruto.controller.lista@example.com",
                Rank.A
        );

        NinjaModel sakura = createNinja(
                "Sakura",
                "sakura.controller.lista@example.com",
                Rank.C
        );

        Long missionId = mission.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        completeMission(missionId, List.of(narutoId, sakuraId));

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/mission-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.missionId == %s)]",
                        missionId).exists())
                .andExpect(jsonPath("$[?(@.missionName == 'Proteção da Vila da Folha')]")
                        .exists());

        MissionHistoryModel history =
                findHistoryByMissionId(missionId);

        mockMvc.perform(get("/mission-history/{id}", history.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missionId))
                .andExpect(jsonPath("$.missionName")
                        .value("Proteção da Vila da Folha"))
                .andExpect(jsonPath("$.missionRank").value("B"))
                .andExpect(jsonPath("$.completedAt").exists())
                .andExpect(jsonPath("$.participants.length()").value(2));
    }

    // =====================================================
    // 2. LIST EMPTY HISTORY
    // =====================================================

    @Test
    void shouldReturnEmptyListWhenNoHistoriesExist()
            throws Exception {
        assertEquals(0, missionHistoryRepository.count());

        mockMvc.perform(get("/mission-history"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // =====================================================
    // 3. QUERY HISTORY BY ID
    // =====================================================

    @Test
    void shouldQueryHistoryById() throws Exception {
        MissionModel mission = createMission(
                "Resgatar pergaminho",
                Rank.A
        );

        NinjaModel ninja = createNinja(
                "Kakashi",
                "kakashi.controller.id@example.com",
                Rank.S
        );

        completeMission(mission.getId(), List.of(ninja.getId()));

        entityManager.flush();
        entityManager.clear();

        MissionHistoryModel history =
                findHistoryByMissionId(mission.getId());

        mockMvc.perform(get(
                        "/mission-history/{id}",
                        history.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id")
                        .value(history.getId()))
                .andExpect(jsonPath("$.missionId")
                        .value(mission.getId()))
                .andExpect(jsonPath("$.missionName")
                        .value("Resgatar pergaminho"))
                .andExpect(jsonPath("$.missionRank").value("A"))
                .andExpect(jsonPath("$.participants.length()").value(1))
                .andExpect(jsonPath("$.participants[0].ninjaId")
                        .value(ninja.getId()))
                .andExpect(jsonPath("$.participants[0].ninjaName")
                        .value("Kakashi"))
                .andExpect(jsonPath("$.participants[0].ninjaRank")
                        .value("S"));
    }

    // =====================================================
    // 4. NON-EXISTENT HISTORY
    // =====================================================

    @Test
    void shouldReturn404WhenHistoryDoesNotExist()
            throws Exception {
        mockMvc.perform(get("/mission-history/{id}", 999999999L))
                .andExpect(status().isNotFound());
    }

    // =====================================================
    // 5. QUERY HISTORY BY NINJA
    // =====================================================

    @Test
    void shouldQueryHistoryByNinjaWithAllParticipants()
            throws Exception {
        MissionModel mission = createMission(
                "Defender a aldeia",
                Rank.B
        );

        NinjaModel naruto = createNinja(
                "Naruto",
                "naruto.controller.ninja@example.com",
                Rank.A
        );

        NinjaModel sakura = createNinja(
                "Sakura",
                "sakura.controller.ninja@example.com",
                Rank.C
        );

        Long missionId = mission.getId();
        Long narutoId = naruto.getId();
        Long sakuraId = sakura.getId();

        completeMission(missionId, List.of(narutoId, sakuraId));

        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get(
                        "/ninjas/{id}/mission-history",
                        narutoId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].missionId")
                        .value(missionId))
                .andExpect(jsonPath("$[0].missionName")
                        .value("Defender a aldeia"))
                .andExpect(jsonPath("$[0].participants.length()")
                        .value(2))
                .andExpect(jsonPath(
                        "$[0].participants[?(@.ninjaId == %s)]",
                        narutoId
                ).exists())
                .andExpect(jsonPath(
                        "$[0].participants[?(@.ninjaId == %s)]",
                        sakuraId
                ).exists());
    }

    // =====================================================
    // 6. NINJA WITHOUT HISTORY
    // =====================================================

    @Test
    void shouldReturnEmptyListWhenNinjaHasNoHistory()
            throws Exception {
        NinjaModel ninja = createNinja(
                "Ninja sem missões",
                "ninja.sem.historico.controller@example.com",
                Rank.D
        );

        mockMvc.perform(get(
                        "/ninjas/{id}/mission-history",
                        ninja.getId()
                ))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // =====================================================
    // HELPER METHODS
    // =====================================================

    private MissionModel createMission(String name, Rank rank) {
        MissionModel mission = new MissionModel();
        mission.setName(name);
        mission.setRank(rank);
        mission.setStatus(MissionStatus.AVAILABLE);

        return missionRepository.saveAndFlush(mission);
    }

    private NinjaModel createNinja(
            String name,
            String email,
            Rank rank) {
        NinjaModel ninja = new NinjaModel();
        ninja.setName(name);
        ninja.setEmail(email);
        ninja.setAge(25);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }

    private void completeMission(
            Long missionId,
            List<Long> ninjaIds) {
        for (Long ninjaId : ninjaIds) {
            ninjaMissionService.assignMission(ninjaId, missionId);
        }

        ninjaMissionService.completeMission(missionId);
    }

    private MissionHistoryModel findHistoryByMissionId(
            Long missionId) {
        return missionHistoryRepository
                .findAllWithParticipants()
                .stream()
                .filter(history ->
                        history.getMissionId().equals(missionId))
                .findFirst()
                .orElseThrow();
    }
}
