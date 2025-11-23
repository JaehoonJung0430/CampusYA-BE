package com.campusya.domain.enums;

import lombok.Getter;
import org.springframework.data.domain.Sort;

@Getter
public enum PetitionSortType {
    LATEST("최신순", Sort.by(Sort.Direction.DESC, "createdAt")),
    OLDEST("오래된순", Sort.by(Sort.Direction.ASC, "createdAt")),
    
    // 👇 [수정] 1순위: 동의 수(DESC), 2순위: 최신순(DESC)
    POPULAR("동의순 (인기순)", Sort.by(Sort.Direction.DESC, "signatureCount")
            .and(Sort.by(Sort.Direction.DESC, "createdAt")));

    private final String description;
    private final Sort sort;

    PetitionSortType(String description, Sort sort) {
        this.description = description;
        this.sort = sort;
    }
}