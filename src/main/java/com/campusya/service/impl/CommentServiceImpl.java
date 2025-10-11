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
}