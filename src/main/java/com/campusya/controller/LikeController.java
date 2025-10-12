package com.campusya.controller;

import com.campusya.dto.like.LikeResponseDto;
import com.campusya.service.LikeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class LikeController {

    private final LikeService likeService;

    @PostMapping("/posts/{postId}/like")
    public ResponseEntity<LikeResponseDto> togglePostLike(@PathVariable Long postId) {
        LikeResponseDto response = likeService.togglePostLike(postId);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/comments/{commentId}/like")
    public ResponseEntity<LikeResponseDto> toggleCommentLike(@PathVariable Long commentId) {
        LikeResponseDto response = likeService.toggleCommentLike(commentId);
        return ResponseEntity.ok(response);
    }
}