package lucassena.ninjamanagement.ninja;

import jakarta.persistence.EntityManager;
import lucassena.ninjamanagement.exception.BusinessRuleException;
import lucassena.ninjamanagement.exception.ResourceNotFoundException;
import lucassena.ninjamanagement.mission.MissionModel;
import lucassena.ninjamanagement.mission.MissionRepository;
import lucassena.ninjamanagement.mission.MissionStatus;
import lucassena.ninjamanagement.util.Rank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NinjaServiceTest {

    @Autowired
    private NinjaService ninjaService;

    @Autowired
    private NinjaRepository ninjaRepository;

    @Autowired
    private MissionRepository missionRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldListRegisteredNinjas() {
        // ARRANGE
        NinjaModel ninja1 = createNinja(
                "Naruto",
                "naruto.listagem@example.com",
                17,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Sasuke",
                "sasuke.listagem@example.com",
                18,
                Rank.S
        );

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT
        Page<NinjaResponseDTO> result =
                ninjaService.listNinjas(pageable);

        // ASSERT
        assertNotNull(result);
        assertEquals(2, result.getTotalElements());
        assertEquals(1, result.getTotalPages());
        assertEquals(2, result.getContent().size());
        assertEquals(0, result.getNumber());
        assertEquals(10, result.getSize());

        assertTrue(result.getContent().stream()
                .anyMatch(ninja ->
                        ninja.getId().equals(ninja1.getId())
                                && ninja.getName().equals("Naruto")
                                && ninja.getRank() == Rank.A
                ));

        assertTrue(result.getContent().stream()
                .anyMatch(ninja ->
                        ninja.getId().equals(ninja2.getId())
                                && ninja.getName().equals("Sasuke")
                                && ninja.getRank() == Rank.S
                ));
    }

    @Test
    void shouldReturnEmptyListWhenNoNinjasExist() {
        // ARRANGE
        assertEquals(0, ninjaRepository.count());

        Pageable pageable = PageRequest.of(
                0, 10, Sort.by("id").ascending()
        );

        // ACT
        Page<NinjaResponseDTO> result =
                ninjaService.listNinjas(pageable);

        // ASSERT
        assertNotNull(result);
        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
        assertEquals(0, result.getNumber());
        assertEquals(10, result.getSize());
    }

    @Test
    void shouldFindNinjaByExistingId() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Kakashi",
                "kakashi.busca@example.com",
                30,
                Rank.A
        );

        Long ninjaId = ninja.getId();

        // ACT
        NinjaResponseDTO result = ninjaService.getNinjaById(ninjaId);

        // ASSERT
        assertNotNull(result);

        assertEquals(ninjaId, result.getId());
        assertEquals("Kakashi", result.getName());
        assertEquals("kakashi.busca@example.com", result.getEmail());
        assertEquals(30, result.getAge());
        assertEquals(Rank.A, result.getRank());
        assertNull(result.getMissionId());
    }

    @Test
    void shouldNotFindNinjaByNonExistentId() {
        // ARRANGE - Find a non-existent ID
        Long nonExistentNinjaId = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        // ACT + ASSERT - Query non-existent ninja
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaService.getNinjaById(nonExistentNinjaId)
        );

        assertEquals(
                "Ninja não encontrado",
                exception.getMessage()
        );

        // Confirm no ninja was created
        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
    }

    @Test
    void shouldCreateNinjaWithValidData() {
        // ARRANGE - Prepare registration data
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto",
                "naruto.cadastro@example.com",
                17,
                Rank.A
        );

        long countBefore = ninjaRepository.count();

        // ACT - Create ninja
        NinjaResponseDTO result = ninjaService.createNinja(dto);

        // ASSERT - Verify response
        assertNotNull(result);
        assertNotNull(result.getId());

        assertEquals("Naruto", result.getName());
        assertEquals("naruto.cadastro@example.com", result.getEmail());
        assertEquals(17, result.getAge());
        assertEquals(Rank.A, result.getRank());
        assertNull(result.getMissionId());

        // Confirm one record was added
        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore + 1, ninjaRepository.count());

        // Confirm persisted data
        NinjaModel savedNinja = ninjaRepository
                .findById(result.getId())
                .orElseThrow();

        assertEquals("Naruto", savedNinja.getName());
        assertEquals("naruto.cadastro@example.com", savedNinja.getEmail());
        assertEquals(17, savedNinja.getAge());
        assertEquals(Rank.A, savedNinja.getRank());
    }

    @Test
    void shouldNormalizeUppercaseEmailWhenCreatingNinja() {
        // ARRANGE
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sasuke",
                "SASUKE.CADASTRO@EXAMPLE.COM",
                18,
                Rank.S
        );

        // ACT
        NinjaResponseDTO result = ninjaService.createNinja(dto);

        // ASSERT - Verify returned email
        assertEquals(
                "sasuke.cadastro@example.com",
                result.getEmail()
        );

        // Verify persisted email
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(result.getId())
                .orElseThrow();

        assertEquals(
                "sasuke.cadastro@example.com",
                savedNinja.getEmail()
        );
    }

    @Test
    void shouldTrimEmailWhitespaceWhenCreatingNinja() {
        // ARRANGE
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sakura",
                "   sakura.cadastro@example.com   ",
                17,
                Rank.B
        );

        // ACT
        NinjaResponseDTO result = ninjaService.createNinja(dto);

        // ASSERT - Verify normalized email
        assertEquals(
                "sakura.cadastro@example.com",
                result.getEmail()
        );

        // Query database again
        entityManager.flush();
        entityManager.clear();

        NinjaModel savedNinja = ninjaRepository
                .findById(result.getId())
                .orElseThrow();

        assertEquals(
                "sakura.cadastro@example.com",
                savedNinja.getEmail()
        );
    }

    @Test
    void shouldNotCreateNinjaWithDuplicateEmail() {
        // ARRANGE - Create first ninja
        NinjaRequestDTO firstDto = new NinjaRequestDTO(
                "Naruto",
                "email.duplicado@example.com",
                17,
                Rank.A
        );

        ninjaService.createNinja(firstDto);

        long countBefore = ninjaRepository.count();

        // Prepare another ninja with the same email
        NinjaRequestDTO secondDto = new NinjaRequestDTO(
                "Sasuke",
                "email.duplicado@example.com",
                18,
                Rank.S
        );

        // ACT + ASSERT - Attempt registration
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaService.createNinja(secondDto)
        );

        assertEquals(
                "Email já cadastrado",
                exception.getMessage()
        );

        // Verify no second record was created
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore,
                ninjaRepository.count()
        );

        assertTrue(
                ninjaRepository.existsByEmail("email.duplicado@example.com")
        );
    }

    @Test
    void shouldNotCreateNinjaWithDuplicateEmailAfterNormalization() {
        // ARRANGE - Register first ninja
        NinjaRequestDTO firstDto = new NinjaRequestDTO(
                "Kakashi",
                "kakashi.duplicado@example.com",
                30,
                Rank.A
        );

        NinjaResponseDTO firstNinja =
                ninjaService.createNinja(firstDto);

        Long firstNinjaId = firstNinja.getId();

        long countBefore = ninjaRepository.count();

        // Same email, but with uppercase and spaces
        NinjaRequestDTO secondDto = new NinjaRequestDTO(
                "Obito",
                "   KAKASHI.DUPLICADO@EXAMPLE.COM   ",
                31,
                Rank.S
        );

        // ACT + ASSERT - Attempt to register second ninja
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaService.createNinja(secondDto)
        );

        assertEquals(
                "Email já cadastrado",
                exception.getMessage()
        );

        // ASSERT - Verify data integrity
        entityManager.flush();
        entityManager.clear();

        assertEquals(
                countBefore,
                ninjaRepository.count()
        );

        NinjaModel originalNinja = ninjaRepository
                .findById(firstNinjaId)
                .orElseThrow();

        // First registration remains unchanged
        assertEquals("Kakashi", originalNinja.getName());

        assertEquals(
                "kakashi.duplicado@example.com",
                originalNinja.getEmail()
        );

        assertEquals(30, originalNinja.getAge());
        assertEquals(Rank.A, originalNinja.getRank());
    }

    @Test
    void shouldUpdateExistingNinjaData() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Naruto",
                "naruto.antigo@example.com",
                17,
                Rank.D
        );

        Long ninjaId = ninja.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto Uzumaki",
                "naruto.novo@example.com",
                18,
                Rank.A
        );

        // ACT
        NinjaResponseDTO result =
                ninjaService.updateNinja(ninjaId, dto);

        // ASSERT - Verify response
        assertEquals(ninjaId, result.getId());
        assertEquals("Naruto Uzumaki", result.getName());
        assertEquals("naruto.novo@example.com", result.getEmail());
        assertEquals(18, result.getAge());
        assertEquals(Rank.A, result.getRank());

        // Confirm persistence
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals("Naruto Uzumaki", updatedNinja.getName());
        assertEquals("naruto.novo@example.com", updatedNinja.getEmail());
        assertEquals(18, updatedNinja.getAge());
        assertEquals(Rank.A, updatedNinja.getRank());
    }

    @Test
    void shouldNotUpdateNonExistentNinja() {
        // ARRANGE
        Long nonExistentNinjaId = ninjaRepository.findAll().stream()
                .map(NinjaModel::getId)
                .max(Long::compareTo)
                .orElse(0L) + 1L;

        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Ninja Inexistente",
                "inexistente@example.com",
                25,
                Rank.B
        );

        long countBefore = ninjaRepository.count();

        // ACT + ASSERT
        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> ninjaService.updateNinja(nonExistentNinjaId, dto)
        );

        assertEquals("Ninja não encontrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        assertEquals(countBefore, ninjaRepository.count());
        assertFalse(ninjaRepository.existsById(nonExistentNinjaId));
    }

    @Test
    void shouldAllowUpdatingNinjaKeepingOwnEmail() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sasuke",
                "sasuke.proprio@example.com",
                18,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sasuke Uchiha",
                "sasuke.proprio@example.com",
                19,
                Rank.A
        );

        // ACT
        NinjaResponseDTO result =
                ninjaService.updateNinja(ninjaId, dto);

        // ASSERT
        assertEquals(ninjaId, result.getId());
        assertEquals("Sasuke Uchiha", result.getName());
        assertEquals("sasuke.proprio@example.com", result.getEmail());

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals("Sasuke Uchiha", updatedNinja.getName());
        assertEquals("sasuke.proprio@example.com", updatedNinja.getEmail());
        assertEquals(19, updatedNinja.getAge());
        assertEquals(Rank.A, updatedNinja.getRank());
    }

    @Test
    void shouldNotUpdateNinjaWithAnotherNinjaEmail() {
        // ARRANGE
        NinjaModel ninja1 = createNinja(
                "Naruto",
                "naruto.unico@example.com",
                17,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Sasuke",
                "sasuke.unico@example.com",
                18,
                Rank.B
        );

        Long ninja2Id = ninja2.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sasuke Atualizado",
                ninja1.getEmail(),
                20,
                Rank.S
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaService.updateNinja(ninja2Id, dto)
        );

        assertEquals("Email já cadastrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        assertEquals("Sasuke", updatedNinja.getName());
        assertEquals("sasuke.unico@example.com", updatedNinja.getEmail());
        assertEquals(18, updatedNinja.getAge());
        assertEquals(Rank.B, updatedNinja.getRank());
    }

    @Test
    void shouldNormalizeEmailWhenUpdatingNinja() {
        // ARRANGE
        NinjaModel ninja = createNinja(
                "Sakura",
                "sakura.antigo@example.com",
                17,
                Rank.B
        );

        Long ninjaId = ninja.getId();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sakura Haruno",
                "   SAKURA.NOVO@EXAMPLE.COM   ",
                18,
                Rank.A
        );

        // ACT
        NinjaResponseDTO result =
                ninjaService.updateNinja(ninjaId, dto);

        // ASSERT
        assertEquals(
                "sakura.novo@example.com",
                result.getEmail()
        );

        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        assertEquals(
                "sakura.novo@example.com",
                updatedNinja.getEmail()
        );

        assertEquals("Sakura Haruno", updatedNinja.getName());
    }

    @Test
    void shouldPreserveDataWhenUpdateHasDuplicateEmail() {
        // ARRANGE
        NinjaModel ninja1 = createNinja(
                "Kakashi",
                "kakashi.original@example.com",
                30,
                Rank.A
        );

        NinjaModel ninja2 = createNinja(
                "Obito",
                "obito.original@example.com",
                31,
                Rank.B
        );

        Long ninja1Id = ninja1.getId();
        Long ninja2Id = ninja2.getId();

        long countBefore = ninjaRepository.count();

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Obito Modificado",
                "   KAKASHI.ORIGINAL@EXAMPLE.COM   ",
                35,
                Rank.S
        );

        // ACT + ASSERT
        BusinessRuleException exception = assertThrows(
                BusinessRuleException.class,
                () -> ninjaService.updateNinja(ninja2Id, dto)
        );

        assertEquals("Email já cadastrado", exception.getMessage());

        entityManager.flush();
        entityManager.clear();

        NinjaModel firstNinja = ninjaRepository
                .findById(ninja1Id)
                .orElseThrow();

        NinjaModel secondNinja = ninjaRepository
                .findById(ninja2Id)
                .orElseThrow();

        // First ninja remains intact
        assertEquals("Kakashi", firstNinja.getName());
        assertEquals("kakashi.original@example.com", firstNinja.getEmail());
        assertEquals(30, firstNinja.getAge());
        assertEquals(Rank.A, firstNinja.getRank());

        // Second ninja also remains intact
        assertEquals("Obito", secondNinja.getName());
        assertEquals("obito.original@example.com", secondNinja.getEmail());
        assertEquals(31, secondNinja.getAge());
        assertEquals(Rank.B, secondNinja.getRank());

        assertEquals(countBefore, ninjaRepository.count());
    }

    @Test
    void shouldStartMissionWhenAssignedNinjaIsPromoted() {
        // ARRANGE - Create available mission
        MissionModel mission = new MissionModel();
        mission.setName("Missão para promoção");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.AVAILABLE);
        mission = missionRepository.saveAndFlush(mission);

        // Create ninja initially unqualified
        NinjaModel ninja = createNinja(
                "Naruto",
                "naruto.promocao@example.com",
                17,
                Rank.D
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        assertEquals(
                MissionStatus.AVAILABLE,
                mission.getStatus()
        );

        // Prepare update to rank A
        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Naruto",
                "naruto.promocao@example.com",
                18,
                Rank.A
        );

        // ACT
        ninjaService.updateNinja(ninjaId, dto);

        // ASSERT - Re-query database
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(Rank.A, updatedNinja.getRank());

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );

        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());
    }

    @Test
    void shouldMakeMissionAvailableWhenLastQualifiedNinjaIsDemoted() {
        // ARRANGE
        MissionModel mission = new MissionModel();
        mission.setName("Missão para rebaixamento");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.IN_PROGRESS);
        mission = missionRepository.saveAndFlush(mission);

        NinjaModel ninja = createNinja(
                "Sasuke",
                "sasuke.rebaixamento@example.com",
                18,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        assertEquals(
                MissionStatus.IN_PROGRESS,
                mission.getStatus()
        );

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Sasuke",
                "sasuke.rebaixamento@example.com",
                19,
                Rank.D
        );

        // ACT
        ninjaService.updateNinja(ninjaId, dto);

        // ASSERT
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals(Rank.D, updatedNinja.getRank());

        assertEquals(
                MissionStatus.AVAILABLE,
                updatedMission.getStatus()
        );

        // Ninja remains assigned even when unqualified
        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());
    }

    @Test
    void shouldPreserveMissionWhenUpdatingNinjaWithoutChangingQualification() {
        // ARRANGE
        MissionModel mission = new MissionModel();
        mission.setName("Missão para atualização");
        mission.setRank(Rank.B);
        mission.setStatus(MissionStatus.IN_PROGRESS);
        mission = missionRepository.saveAndFlush(mission);

        NinjaModel ninja = createNinja(
                "Kakashi",
                "kakashi.antigo.missao@example.com",
                30,
                Rank.A
        );

        Long ninjaId = ninja.getId();
        Long missionId = mission.getId();

        ninja.setMission(mission);
        ninjaRepository.saveAndFlush(ninja);

        NinjaRequestDTO dto = new NinjaRequestDTO(
                "Kakashi Hatake",
                "kakashi.novo.missao@example.com",
                31,
                Rank.A
        );

        // ACT
        NinjaResponseDTO result =
                ninjaService.updateNinja(ninjaId, dto);

        // ASSERT - Verify response
        assertEquals(ninjaId, result.getId());
        assertEquals("Kakashi Hatake", result.getName());
        assertEquals("kakashi.novo.missao@example.com", result.getEmail());
        assertEquals(Rank.A, result.getRank());
        assertEquals(missionId, result.getMissionId());

        // Verify persisted data
        entityManager.flush();
        entityManager.clear();

        NinjaModel updatedNinja = ninjaRepository
                .findById(ninjaId)
                .orElseThrow();

        MissionModel updatedMission = missionRepository
                .findById(missionId)
                .orElseThrow();

        assertEquals("Kakashi Hatake", updatedNinja.getName());
        assertEquals("kakashi.novo.missao@example.com", updatedNinja.getEmail());
        assertEquals(31, updatedNinja.getAge());
        assertEquals(Rank.A, updatedNinja.getRank());

        assertNotNull(updatedNinja.getMission());
        assertEquals(missionId, updatedNinja.getMission().getId());

        assertEquals(
                MissionStatus.IN_PROGRESS,
                updatedMission.getStatus()
        );
    }

    private NinjaModel createNinja(
            String name,
            String email,
            int age,
            Rank rank) {
        NinjaModel ninja = new NinjaModel();
        ninja.setName(name);
        ninja.setEmail(email);
        ninja.setAge(age);
        ninja.setRank(rank);

        return ninjaRepository.saveAndFlush(ninja);
    }
}
