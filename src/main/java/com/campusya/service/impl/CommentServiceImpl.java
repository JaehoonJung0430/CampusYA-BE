package com.campusya.service.impl;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.user.User;
import com.campusya.dto.comment.CommentCreateRequestDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.comment.CommentUpdateRequestDto;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostAnonymousUserRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.CommentService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;
    private final PostAnonymousUserRepository postAnonymousUserRepository;

    @Override
    public CommentResponseDto createComment(Long postId, CommentCreateRequestDto dto) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        Comment parentComment = null;
        if (dto.parentCommentId() != null) {
            parentComment = commentRepository.findById(dto.parentCommentId())
                    .orElseThrow(() -> new IllegalArgumentException("부모 댓글을 찾을 수 없습니다."));
            if (!parentComment.getPost().getId().equals(postId)) {
                throw new IllegalArgumentException("부모 댓글이 현재 게시글에 속해있지 않습니다.");
            }
        }

        Long postAuthorId = post.getUser().getId();
        Map<Long, Integer> anonymousUserMap = Map.of(); // 빈 맵으로 초기화

        // --- 👇 [추가] 익명 번호 할당 로직 ---
        if (dto.isAnonymous()) {
            boolean isAuthor = postAuthorId.equals(user.getId());
            // 작성자가 아닌 경우에만 익명 번호 확인/할당
            if (!isAuthor) {
                // 1. '방명록'에서 이 사용자의 번호를 찾음
                Optional<PostAnonymousUser> existingEntry = postAnonymousUserRepository.findByPostAndUser(post, user);
                
                int userAnonymousNumber;
                if (existingEntry.isEmpty()) {
                    // 2. [신규 익명 사용자]
                    // 현재 게시글의 최대 익명 번호를 찾음 (작성자 제외)
                    Integer newNumber = postAnonymousUserRepository.findTopByPostOrderByAnonymousNumberDesc(post)
                            .map(lastUser -> lastUser.getAnonymousNumber() + 1)
                            .orElse(1); // 이 게시글의 첫 익명 댓글이면 1번

                    // '방명록'에 새 번호로 저장
                    PostAnonymousUser newAnonymousUser = PostAnonymousUser.builder()
                            .post(post)
                            .user(user)
                            .anonymousNumber(newNumber)
                            .build();
                    postAnonymousUserRepository.save(newAnonymousUser);
                    userAnonymousNumber = newNumber;
                } else {
                    // 3. [기존 익명 사용자]
                    userAnonymousNumber = existingEntry.get().getAnonymousNumber();
                }
                
                // 4. DTO 반환을 위해 현재 사용자의 맵을 생성
                anonymousUserMap = Map.of(user.getId(), userAnonymousNumber);
            }
        }
        // --- [로직 종료] ---

        Comment newComment = Comment.builder()
                .post(post)
                .user(user)
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .parent(parentComment)
                .build();

        Comment savedComment = commentRepository.save(newComment);
        
        post.increaseCommentCount();

        // 👇 [수정] 변경된 DTO 'from' 메소드 호출
        return CommentResponseDto.from(savedComment, new ArrayList<>(), postAuthorId, anonymousUserMap);
    }

    @Override
    public void updateComment(Long commentId, CommentUpdateRequestDto dto) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글을 찾을 수 없습니다."));

        if (!comment.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("댓글을 수정할 권한이 없습니다.");
        }

        comment.update(dto);
    }

    @Override
    public void deleteComment(Long commentId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글을 찾을 수 없습니다."));

        if (!comment.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("댓글을 삭제할 권한이 없습니다.");
        }

        comment.delete();
        comment.getPost().decreaseCommentCount(); // 👈 댓글 삭제 시 Post의 commentCount도 1 감소
    }
}