package com.campusya.service.impl;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import com.campusya.dto.comment.CommentCreateRequestDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.ArrayList;
import com.campusya.dto.comment.CommentUpdateRequestDto;
import org.springframework.security.access.AccessDeniedException;

@Service
@RequiredArgsConstructor
@Transactional
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;

    @Override
    public CommentResponseDto createComment(Long postId, CommentCreateRequestDto dto) {
        // 1. Get current user and the post (no changes here)
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));

        // 2. 👇 Check for a parent comment if a parentCommentId is provided
        Comment parent = null;
        if (dto.parentCommentId() != null) {
            parent = commentRepository.findById(dto.parentCommentId())
                    .orElseThrow(() -> new IllegalArgumentException("부모 댓글 정보를 찾을 수 없습니다."));
        }

        // 3. Create the new comment entity
        Comment newComment = Comment.builder()
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .user(user)
                .post(post)
                .parent(parent) // Set the parent comment
                .build();

        // 4. Save the comment and update the post's comment count (no changes here)
        Comment savedComment = commentRepository.save(newComment);
        post.increaseCommentCount();

        // 5. Return the response DTO
        return CommentResponseDto.from(savedComment, new ArrayList<>());
    }

    @Override
    public void updateComment(Long commentId, CommentUpdateRequestDto dto) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 수정할 댓글 조회
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글 정보를 찾을 수 없습니다."));

        // 3. 권한 확인: 현재 사용자가 댓글 작성자인지 확인
        if (!comment.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("댓글을 수정할 권한이 없습니다.");
        }

        // 4. 댓글 내용 업데이트
        comment.update(dto);
    }

    @Override
    public void deleteComment(Long commentId) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 삭제할 댓글 조회
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글 정보를 찾을 수 없습니다."));

        // 3. 권한 확인: 현재 사용자가 댓글 작성자인지 확인
        if (!comment.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("댓글을 삭제할 권한이 없습니다.");
        }
        
        // 4. 게시글의 댓글 수 1 감소 (새로운 로직)
        Post post = comment.getPost();
        post.decreaseCommentCount();

        // 5. 댓글 논리 삭제
        comment.delete();
    }
}