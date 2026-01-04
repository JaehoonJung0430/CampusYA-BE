package com.campusya.domain.enums;

import lombok.Getter;
import org.springframework.data.domain.Sort;

@Getter
public enum NoticeSortType {
    LATEST("최신순", Sort.by(Sort.Direction.DESC, "createdAt")),
    OLDEST("오래된순", Sort.by(Sort.Direction.ASC, "createdAt")),
    // 1순위: 스크랩 수(DESC), 2순위: 최신순(DESC)
    POPULAR("스크랩순 (인기순)", Sort.by(Sort.Direction.DESC, "scrapCount").and(Sort.by(Sort.Direction.DESC, "createdAt"))),
    VIEW("조회순", Sort.by(Sort.Direction.DESC, "viewCount").and(Sort.by(Sort.Direction.DESC, "createdAt")));

    private final String description;
    private final Sort sort;

    NoticeSortType(String description, Sort sort) {
        this.description = description;
        this.sort = sort;
    }
}