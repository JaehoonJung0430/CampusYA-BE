package com.campusya.dto.home;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import lombok.Builder;

@Builder
public record BoardHomeDto(
        Long boardId,
        String boardName,
        String latestPostTitle // 최신 글의 제목
) {
    public static BoardHomeDto from(Board board, Post latestPost) {
        String title = (latestPost != null) ? latestPost.getTitle() : "아직 게시글이 없습니다.";
        
        return BoardHomeDto.builder()
                .boardId(board.getId())
                .boardName(board.getName())
                .latestPostTitle(title)
                .build();
    }
}