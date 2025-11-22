// src/main/java/com/campusya/service/impl/LikeServiceImpl.java
package com.campusya.service.impl;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.comment.CommentLike;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostLike;
import com.campusya.domain.user.User;
import com.campusya.dto.like.LikeResponseDto;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.LikeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException; // 👈 [중요] 예외 처리
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional
public class LikeServiceImpl implements LikeService {

    private final PostLikeRepository postLikeRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;

    // --- Helper: 현재 로그인 유저 조회 ---
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public LikeResponseDto togglePostLike(Long postId) {
        User user = getCurrentUser();
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        // 🚨 [보안] 타 캠퍼스 게시글 좋아요 차단 (IDOR 방지)
        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시글에는 좋아요를 누를 수 없습니다.");
        }

        Optional<PostLike> existingLike = postLikeRepository.findByPostAndUser(post, user);

        if (existingLike.isPresent()) {
            // 이미 좋아요가 있으면 -> 취소 (삭제)
            postLikeRepository.delete(existingLike.get());
            post.decreaseLikeCount();
        } else {
            // 좋아요가 없으면 -> 생성
            PostLike newLike = PostLike.builder()
                    .post(post)
                    .user(user)
                    .build();
            postLikeRepository.save(newLike);
            post.increaseLikeCount();
        }

        return LikeResponseDto.builder()
                .likeCount(post.getLikeCount())
                .build();
    }

    @Override
    public LikeResponseDto toggleCommentLike(Long commentId) {
        User user = getCurrentUser();
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글을 찾을 수 없습니다."));

        // 🚨 [보안] 타 캠퍼스 댓글 좋아요 차단 (IDOR 방지)
        // Comment -> Post -> Board -> Campus 순으로 접근하여 검증
        if (!comment.getPost().getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 댓글에는 좋아요를 누를 수 없습니다.");
        }

        Optional<CommentLike> existingLike = commentLikeRepository.findByCommentAndUser(comment, user);

        if (existingLike.isPresent()) {
            // 취소
            commentLikeRepository.delete(existingLike.get());
            comment.decreaseLikeCount();
        } else {
            // 생성
            CommentLike newLike = CommentLike.builder()
                    .comment(comment)
                    .user(user)
                    .build();
            commentLikeRepository.save(newLike);
            comment.increaseLikeCount();
        }

        return LikeResponseDto.builder()
                .likeCount(comment.getLikeCount())
                .build();
    }
}