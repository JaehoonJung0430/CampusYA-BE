package com.campusya.scheduler;

import com.campusya.domain.petition.Petition;
import com.campusya.repository.petition.PetitionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class PetitionScheduler {

    private final PetitionRepository petitionRepository;

    // 매일 자정(00:00:00) 실행
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void expireOverduePetitions() {
        log.info("청원 만료 처리 스케줄러 시작");
        
        LocalDateTime now = LocalDateTime.now();
        
        // 1. 마감일이 지났는데 아직 'ONGOING' 상태인 청원 조회
        List<Petition> expiredPetitions = petitionRepository.findExpiredPetitions(now);
        
        // 2. 상태를 'EXPIRED'로 일괄 변경 (Dirty Checking)
        int count = 0;
        for (Petition petition : expiredPetitions) {
            petition.expire(); // Entity 메서드 호출
            count++;
        }
        
        log.info("총 {}건의 청원이 만료 처리되었습니다.", count);
    }
}