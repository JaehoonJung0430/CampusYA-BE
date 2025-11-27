package com.campusya.repository.character;

import com.campusya.domain.character.CampusCharacter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface CampusCharacterRepository extends JpaRepository<CampusCharacter, Long> {
    
    List<CampusCharacter> findAllByCampusId(Long campusId);

    // 👇 [수정] Character의 필드가 아니라 CampusCharacter 자신의 필드를 조회
    Optional<CampusCharacter> findFirstByCampusIdAndIsDefaultTrue(Long campusId);
    
    Optional<CampusCharacter> findFirstByCampusId(Long campusId);
}