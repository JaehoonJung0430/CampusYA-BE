package com.campusya.repository.petition;

import com.campusya.domain.enums.PetitionCategory;
import com.campusya.domain.enums.PetitionStatus;
import com.campusya.dto.petition.PetitionListQueryDto;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

import static com.campusya.domain.petition.QPetition.petition;
import static com.campusya.domain.petition.QPetitionImage.petitionImage;

@Repository
@RequiredArgsConstructor
public class PetitionRepositoryImpl implements PetitionRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<PetitionListQueryDto> searchPetitionsOptimized(
            List<Long> campusIds, String keyword, PetitionStatus status, PetitionCategory category, Pageable pageable) {

        // [핵심 추가] DB 단에서 content를 100자로 자르고 '...'을 붙여 미리보기(preview) 생성
        // 기존 Java 메모리에서 .substring(0, 100)을 하던 로직을 DB 연산으로 이관하여 오버패칭 완벽 해결
        StringExpression previewExpression = Expressions.stringTemplate(
                "CASE WHEN LENGTH({0}) > 100 THEN SUBSTRING({0}, 1, 100) || '...' ELSE {0} END",
                petition.content
        );

        // OrderSpecifier 동적 생성 (Pageable의 정렬 조건을 적용)
        OrderSpecifier<?>[] orderSpecifiers = pageable.getSort().stream()
                .map(order -> {
                    if ("signatureCount".equals(order.getProperty())) {
                        return order.isAscending() ?
                                petition.signatureCount.asc() :
                                petition.signatureCount.desc();
                    } else if ("createdAt".equals(order.getProperty())) {
                        return order.isAscending() ?
                                petition.createdAt.asc() :
                                petition.createdAt.desc();
                    } else {
                        // 기본값: createdAt 내림차순
                        return petition.createdAt.desc();
                    }
                })
                .toArray(OrderSpecifier[]::new);

        // Pageable에 정렬이 없으면 기본값(createdAt 내림차순) 적용
        if (orderSpecifiers.length == 0) {
            orderSpecifiers = new OrderSpecifier[]{petition.createdAt.desc()};
        }

        // 1. DTO 프로젝션 데이터 조회 (N+1 차단 및 Over-fetching 방지)
        List<PetitionListQueryDto> content = queryFactory
                .select(Projections.constructor(PetitionListQueryDto.class,
                        petition.id,
                        petition.title,
                        previewExpression, // 👈 [수정됨] 누락되었던 preview 필드 매핑 추가
                        petition.category,
                        petition.status,
                        petition.signatureCount,
                        petition.signatureGoal,
                        petition.createdAt,
                        petition.startDate,
                        petition.endDate,
                        petitionImage.imageUrl // JOIN된 썸네일 URL
                ))
                .from(petition)
                // 썸네일(image_order = 0)만 딱 1건 LEFT JOIN 하여 N+1 원천 차단
                .leftJoin(petition.images, petitionImage)
                    .on(petitionImage.imageOrder.eq(0)) 
                .where(
                        campusIdIn(campusIds),
                        statusEq(status),
                        categoryEq(category),
                        keywordContains(keyword),
                        petition.isHidden.eq(false) // 숨김 처리된 청원 제외 로직 추가
                )
                .orderBy(orderSpecifiers) // 동적 정렬 적용
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // 2. 카운트 쿼리 분리 (성능 최적화를 위해 불필요한 JOIN 제거)
        JPAQuery<Long> countQuery = queryFactory
                .select(petition.count())
                .from(petition)
                .where(
                        campusIdIn(campusIds),
                        statusEq(status),
                        categoryEq(category),
                        keywordContains(keyword),
                        petition.isHidden.eq(false)
                );

        // PageableExecutionUtils: 페이지 최적화 (마지막 페이지 등에서 count 쿼리 생략)
        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    // --- 동적 쿼리 조건 (BooleanExpression) ---

    private BooleanExpression campusIdIn(List<Long> campusIds) {
        return campusIds != null && !campusIds.isEmpty() ? petition.campus.id.in(campusIds) : null;
    }

    private BooleanExpression statusEq(PetitionStatus status) {
        return status != null ? petition.status.eq(status) : null;
    }

    private BooleanExpression categoryEq(PetitionCategory category) {
        return category != null ? petition.category.eq(category) : null;
    }

    private BooleanExpression keywordContains(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        // [핵심] Step 1에서 생성한 GIN 인덱스(pg_trgm)를 완벽하게 타도록 StringTemplate 구성
        // ILIKE를 사용하여 대소문자 구분 없이 GIN 인덱스 스캔을 유도합니다.
        return Expressions.booleanTemplate(
                "COALESCE({0}, '') || ' ' || COALESCE({1}, '') ILIKE {2}",
                petition.title, petition.content, "%" + keyword + "%"
        );
    }
}