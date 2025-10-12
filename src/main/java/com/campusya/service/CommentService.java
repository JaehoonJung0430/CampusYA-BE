package com.campusya.service;

import com.campusya.dto.comment.CommentCreateRequestDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.comment.CommentUpdateRequestDto;

public interface CommentService {
    CommentResponseDto createComment(Long postId, CommentCreateRequestDto dto);

    void updateComment(Long commentId, CommentUpdateRequestDto dto);

    void deleteComment(Long commentId);
}