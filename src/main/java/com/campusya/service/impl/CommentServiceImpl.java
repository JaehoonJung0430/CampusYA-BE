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

@Service
@RequiredArgsConstructor
@Transactional
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;

    @Override
    public CommentResponseDto createComment(Long postId, CommentCreateRequestDto dto) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 댓글을 작성할 게시글 정보 조회
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));

        // 3. DTO와 조회된 엔티티들을 사용하여 새로운 Comment 엔티티 생성
        Comment newComment = Comment.builder()
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .user(user)
                .post(post)
                .build();

        // 4. DB에 Comment 저장
        Comment savedComment = commentRepository.save(newComment);

        // 5. [중요] 원본 게시글의 댓글 수(commentCount)를 1 증가시킴
        post.increaseCommentCount();
        // postRepository.save(post); // @Transactional 어노테이션 덕분에 명시적으로 save하지 않아도 변경사항이 자동 반영됩니다.

        // 6. 생성된 댓글 정보를 DTO에 담아 반환
        return CommentResponseDto.from(savedComment);
    }
}