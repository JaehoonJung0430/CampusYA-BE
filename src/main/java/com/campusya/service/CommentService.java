package com.campusya.service;

import com.campusya.dto.comment.CommentCreateRequestDto;
import com.campusya.dto.comment.CommentResponseDto;

public interface CommentService {
    CommentResponseDto createComment(Long postId, CommentCreateRequestDto dto);
}