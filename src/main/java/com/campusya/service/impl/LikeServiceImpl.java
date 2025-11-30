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
import com.campusya.service.AiService; // 👈 [추가]
import com.campusya.service.LikeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j; // 👈 [추가]
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Slf4j // 👈 [추가]
@Service
@RequiredArgsConstructor
@Transactional
public class LikeServiceImpl implements LikeService {

    private final PostLikeRepository postLikeRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    
    private final AiService aiService; // 👈 [추가] AI 서비스 주입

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

        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 게시글에는 좋아요를 누를 수 없습니다.");
        }

        Optional<PostLike> existingLike = postLikeRepository.findByPostAndUser(post, user);

        if (existingLike.isPresent()) {
            postLikeRepository.delete(existingLike.get());
            postLikeRepository.flush(); // 👈 [핵심] 삭제 쿼리를 즉시 DB로 전송!
            postRepository.decrementLikeCount(postId);
        } else {
            PostLike newLike = PostLike.builder()
                    .post(post)
                    .user(user)
                    .build();
            postLikeRepository.save(newLike);
            postLikeRepository.flush(); // 👈 [핵심] 저장 쿼리를 즉시 DB로 전송!
            postRepository.incrementLikeCount(postId);

            // 좋아요 수가 늘어났을 때만 AI 임베딩 조건 체크 (다시 조회해서 정확한 카운트 확인)
            Post updatedPost = postRepository.findById(postId).orElseThrow();
            checkAndGenerateEmbedding(updatedPost);
        }
        
        // 최신 카운트 반환을 위해 post 다시 조회 (선택 사항이나 정확도를 위해 권장)
        Post updatedPost = postRepository.findById(postId).orElse(post);

        return LikeResponseDto.builder()
                .likeCount(updatedPost.getLikeCount())
                .build();
    }

    @Override
    public LikeResponseDto toggleCommentLike(Long commentId) {
        User user = getCurrentUser();
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new IllegalArgumentException("댓글을 찾을 수 없습니다."));

        // 🚨 [보안] 타 캠퍼스 댓글 좋아요 차단
        if (!comment.getPost().getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 댓글에는 좋아요를 누를 수 없습니다.");
        }

        Optional<CommentLike> existingLike = commentLikeRepository.findByCommentAndUser(comment, user);

        if (existingLike.isPresent()) {
            commentLikeRepository.delete(existingLike.get());
            commentLikeRepository.flush(); // 👈 [핵심] flush 추가
            commentRepository.decrementLikeCount(commentId);
        } else {
            CommentLike newLike = CommentLike.builder()
                    .comment(comment)
                    .user(user)
                    .build();
            commentLikeRepository.save(newLike);
            commentLikeRepository.flush(); // 👈 [핵심] flush 추가
            commentRepository.incrementLikeCount(commentId);
        }
        
        Comment updatedComment = commentRepository.findById(commentId).orElse(comment);

        return LikeResponseDto.builder()
                .likeCount(updatedComment.getLikeCount())
                .build();
    }

    // 👇 [신규] 임베딩 생성 로직 (PostService와 동일한 로직)
    private void checkAndGenerateEmbedding(Post post) {
        // 이미 임베딩이 있으면 중복 생성 방지
        if (post.getEmbedding() != null) return;

        // 조건: 좋아요 10개 이상 OR 스크랩 5개 이상
        if (post.getLikeCount() >= 10 || post.getScrapCount() >= 5) {
            String textToEmbed = "제목: " + post.getTitle() + "\n내용: " + post.getContent();
            
            log.info("🚀 [LikeService] Generating embedding for Hot Post ID: {}", post.getId());
            
            try {
                List<Double> vector = aiService.generateEmbedding(textToEmbed);
                if (vector != null) {
                    post.updateEmbedding(vector);
                    // Dirty Checking으로 자동 저장됨
                    log.info("✅ Embedding saved via Like Trigger");
                }
            } catch (Exception e) {
                log.error("❌ Embedding generation failed", e);
            }
        }
    }
}