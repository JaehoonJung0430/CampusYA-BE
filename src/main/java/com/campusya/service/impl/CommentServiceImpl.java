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
import java.util.Collections;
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

        // 🚨 [보안 추가] 타 캠퍼스 게시글에 댓글 작성 차단
        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시글에는 댓글을 작성할 수 없습니다.");
        }
        
        Comment parentComment = null;
        if (dto.parentCommentId() != null) {
            parentComment = commentRepository.findById(dto.parentCommentId())
                    .orElseThrow(() -> new IllegalArgumentException("부모 댓글을 찾을 수 없습니다."));
            if (!parentComment.getPost().getId().equals(postId)) {
                throw new IllegalArgumentException("부모 댓글이 현재 게시글에 속해있지 않습니다.");
            }
        }

        Long postAuthorId = post.getUser().getId();
        Map<Long, Integer> anonymousUserMap = Map.of(); 

        if (dto.isAnonymous()) {
            boolean isAuthor = postAuthorId.equals(user.getId());
            if (!isAuthor) {
                Optional<PostAnonymousUser> existingEntry = postAnonymousUserRepository.findByPostAndUser(post, user);
                int userAnonymousNumber;
                if (existingEntry.isEmpty()) {
                    Integer newNumber = postAnonymousUserRepository.findTopByPostOrderByAnonymousNumberDesc(post)
                            .map(lastUser -> lastUser.getAnonymousNumber() + 1)
                            .orElse(1); 
                    PostAnonymousUser newAnonymousUser = PostAnonymousUser.builder()
                            .post(post)
                            .user(user)
                            .anonymousNumber(newNumber)
                            .build();
                    postAnonymousUserRepository.save(newAnonymousUser);
                    userAnonymousNumber = newNumber;
                } else {
                    userAnonymousNumber = existingEntry.get().getAnonymousNumber();
                }
                anonymousUserMap = Map.of(user.getId(), userAnonymousNumber);
            }
        }

        Comment newComment = Comment.builder()
                .post(post)
                .user(user)
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .parent(parentComment)
                .build();

        Comment savedComment = commentRepository.save(newComment);
        post.increaseCommentCount();

        // 👇 [추가] 부모 닉네임 계산 로직
        String parentNickname = null;
        if (parentComment != null) {
            if (parentComment.getIsDeleted() || parentComment.getIsHidden()) {
                parentNickname = "알 수 없음";
            } else if (parentComment.getIsAnonymous()) {
                if (parentComment.getUser().getId().equals(postAuthorId)) {
                    parentNickname = "익명 (작성자)";
                } else {
                    // 부모 댓글 작성자의 익명 번호 찾기
                    Integer pNum = postAnonymousUserRepository.findByPostAndUser(post, parentComment.getUser())
                            .map(PostAnonymousUser::getAnonymousNumber)
                            .orElse(null);
                    parentNickname = (pNum != null) ? "익명 " + pNum : "익명";
                }
            } else {
                parentNickname = parentComment.getUser().getNickname();
            }
        }

        // 👇 [수정] 인자 7개 전달
        return CommentResponseDto.from(
                savedComment, 
                new ArrayList<>(), 
                postAuthorId, 
                anonymousUserMap,
                user, 
                Collections.emptySet(),
                parentNickname // 👈 전달
        );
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
        comment.getPost().decreaseCommentCount(); 
    }
}