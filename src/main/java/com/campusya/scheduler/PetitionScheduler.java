package com.campusya.scheduler;

import com.campusya.domain.enums.PetitionStatus;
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
    public void checkAndFinalizePetitions() {
        log.info("[Scheduler] 청원 마감 및 상태 결정 작업 시작");
        
        LocalDateTime now = LocalDateTime.now();
        
        // 1. 마감일(endDate)이 지났는데, 아직도 'ONGOING'(진행중) 상태인 청원들을 모두 조회
        // (Repository에 추가된 findExpiredPetitions 쿼리 사용)
        List<Petition> expiredPetitions = petitionRepository.findExpiredPetitions(now);
        
        int successCount = 0;
        int failCount = 0;

        for (Petition petition : expiredPetitions) {
            // 2. [핵심 로직] 목표 달성 여부 확인
            if (petition.getSignatureCount() >= petition.getSignatureGoal()) {
                // Case A: 목표 달성 -> '답변 대기(WAITING)' 상태로 변경
                petition.updateStatus(PetitionStatus.WAITING);
                successCount++;
                log.info("청원 성공 및 대기 전환 (ID: {}): 목표 {}명 / 달성 {}명", 
                        petition.getId(), petition.getSignatureGoal(), petition.getSignatureCount());
            } else {
                // Case B: 목표 미달 -> '기간 만료(EXPIRED)' 상태로 변경 (실패 처리)
                petition.expire(); // status = EXPIRED
                failCount++;
                log.info("청원 실패 및 만료 처리 (ID: {}): 목표 {}명 / 달성 {}명", 
                        petition.getId(), petition.getSignatureGoal(), petition.getSignatureCount());
            }
        }
        
        log.info("[Scheduler] 작업 완료: 성공(대기전환) {}건, 실패(만료) {}건", successCount, failCount);
    }
}