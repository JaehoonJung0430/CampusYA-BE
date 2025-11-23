package com.campusya.repository.petition;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.petition.Signature;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SignatureRepository extends JpaRepository<Signature, Long> {
    
    // 중복 동의 방지용 (이미 서명했는지 확인)
    boolean existsByPetitionAndUser(Petition petition, User user);
    
    // 특정 청원의 서명 수 카운트 (Petition 엔티티에 캐싱 필드가 있지만, 정합성 체크용으로 필요할 수 있음)
    long countByPetition(Petition petition);
}