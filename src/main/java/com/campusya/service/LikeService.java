package com.campusya.service;

import com.campusya.dto.like.LikeResponseDto;

public interface LikeService {
    LikeResponseDto togglePostLike(Long postId);
    LikeResponseDto toggleCommentLike(Long commentId);
}