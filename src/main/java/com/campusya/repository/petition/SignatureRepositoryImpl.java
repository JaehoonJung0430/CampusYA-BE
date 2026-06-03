package com.campusya.repository.petition;

import com.campusya.domain.petition.Petition;
import com.campusya.domain.user.User;
import com.querydsl.core.types.OrderSpecifier;
import com.querydsl.jpa.impl.JPAQueryFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

import static com.campusya.domain.petition.QPetition.petition;
import static com.campusya.domain.petition.QSignature.signature;

@Repository
@RequiredArgsConstructor
public class SignatureRepositoryImpl implements SignatureRepositoryCustom {

    private final JPAQueryFactory queryFactory;

    @Override
    public Page<Petition> findPetitionsSignedByUser(User user, Pageable pageable) {
        // Pageable의 정렬 조건을 OrderSpecifier로 변환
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
                        // 기본값: signature의 createdAt
                        return order.isAscending() ?
                                signature.createdAt.asc() :
                                signature.createdAt.desc();
                    }
                })
                .toArray(OrderSpecifier[]::new);

        // Pageable에 정렬이 없으면 기본값(signature createdAt 내림차순) 적용
        if (orderSpecifiers.length == 0) {
            orderSpecifiers = new OrderSpecifier[]{signature.createdAt.desc()};
        }

        // 데이터 조회
        List<Petition> content = queryFactory
                .select(signature.petition)
                .from(signature)
                .where(signature.user.eq(user))
                .distinct()
                .orderBy(orderSpecifiers)
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        // 카운트 쿼리
        long total = queryFactory
                .select(signature.count())
                .from(signature)
                .where(signature.user.eq(user))
                .fetchOne();

        return PageableExecutionUtils.getPage(content, pageable, () -> total);
    }
}
