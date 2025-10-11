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
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class LikeServiceImpl implements LikeService {

    private final PostRepository postRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentRepository commentRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final UserRepository userRepository;

    @Override
    public LikeResponseDto togglePostLike(Long postId) {
        User user = getCurrentUser();
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));

        // 사용자가 이미 좋아요를 눌렀는지 확인
        postLikeRepository.findByPostAndUser(post, user)
                .ifPresentOrElse(
                        // 좋아요가 존재하면 -> 삭제 (좋아요 취소)
                        postLike -> {
                            postLikeRepository.delete(postLike);
                            post.decreaseLikeCount();
                        },
                        // 좋아요가 없으면 -> 생성 (좋아요 누름)
                        () -> {
                            PostLike newPostLike = PostLike.builder().post(post).user(user).build();
                            postLikeRepository.save(newPostLike);
                            post.increaseLikeCount();
                        }
                );

        return LikeResponseDto.builder().likeCount(post.getLikeCount()).build();
    }

    @Override
    public LikeResponseDto toggleCommentLike(Long commentId) {
        User user = getCurrentUser();
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글 정보를 찾을 수 없습니다."));

        commentLikeRepository.findByCommentAndUser(comment, user)
                .ifPresentOrElse(
                        // 좋아요가 존재하면 -> 삭제
                        commentLike -> {
                            commentLikeRepository.delete(commentLike);
                            comment.decreaseLikeCount();
                        },
                        // 좋아요가 없으면 -> 생성
                        () -> {
                            CommentLike newCommentLike = CommentLike.builder().comment(comment).user(user).build();
                            commentLikeRepository.save(newCommentLike);
                            comment.increaseLikeCount();
                        }
                );
        
        return LikeResponseDto.builder().likeCount(comment.getLikeCount()).build();
    }

    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }
}