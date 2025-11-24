package com.campusya.domain.enums;

import lombok.Getter;
import org.springframework.data.domain.Sort;

@Getter
public enum PostSortType {
    LATEST("최신순", Sort.by(Sort.Direction.DESC, "createdAt")),
    OLDEST("오래된순", Sort.by(Sort.Direction.ASC, "createdAt")),
    LIKE("좋아요순", Sort.by(Sort.Direction.DESC, "likeCount").and(Sort.by(Sort.Direction.DESC, "createdAt"))),
    COMMENT("댓글순", Sort.by(Sort.Direction.DESC, "commentCount").and(Sort.by(Sort.Direction.DESC, "createdAt"))),
    SCRAP("스크랩순", Sort.by(Sort.Direction.DESC, "scrapCount").and(Sort.by(Sort.Direction.DESC, "createdAt")));

    private final String description;
    private final Sort sort;

    PostSortType(String description, Sort sort) {
        this.description = description;
        this.sort = sort;
    }
}