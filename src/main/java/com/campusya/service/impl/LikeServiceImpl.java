package com.campusya.service.impl;

import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.comment.CommentLike;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostLike;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.user.User;
import com.campusya.dto.like.LikeResponseDto;
import com.campusya.repository.ai.DocumentChunkRepository;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService; 
import com.campusya.service.LikeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j; 
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate; // 🔴 [추가]

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture; // 🔴 [추가]

@Slf4j 
@Service
@RequiredArgsConstructor
@Transactional
public class LikeServiceImpl implements LikeService {

    private final PostLikeRepository postLikeRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    
    private final AiService aiService; 
    private final DocumentChunkRepository documentChunkRepository; 
    private final TransactionTemplate transactionTemplate; // 🔴 [신규 주입] 백그라운드 독립 트랜잭션용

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
            postLikeRepository.flush(); 
            postRepository.decrementLikeCount(postId);
        } else {
            PostLike newLike = PostLike.builder()
                    .post(post)
                    .user(user)
                    .build();
            postLikeRepository.save(newLike);
            postLikeRepository.flush(); 
            postRepository.incrementLikeCount(postId);

            Post updatedPost = postRepository.findById(postId).orElseThrow();
            checkAndGenerateEmbedding(updatedPost);
        }
        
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

        if (!comment.getPost().getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스 댓글에는 좋아요를 누를 수 없습니다.");
        }

        Optional<CommentLike> existingLike = commentLikeRepository.findByCommentAndUser(comment, user);

        if (existingLike.isPresent()) {
            commentLikeRepository.delete(existingLike.get());
            commentLikeRepository.flush(); 
            commentRepository.decrementLikeCount(commentId);
        } else {
            CommentLike newLike = CommentLike.builder()
                    .comment(comment)
                    .user(user)
                    .build();
            commentLikeRepository.save(newLike);
            commentLikeRepository.flush(); 
            commentRepository.incrementLikeCount(commentId);
        }
        
        Comment updatedComment = commentRepository.findById(commentId).orElse(comment);

        return LikeResponseDto.builder()
                .likeCount(updatedComment.getLikeCount())
                .build();
    }

    // 🔴 [수정] 응답 지연 및 트랜잭션 롤백 방지를 위한 비동기 처리
    private void checkAndGenerateEmbedding(Post post) {
        // 1. 빠른 조건 검사 (메인 스레드)
        if (post.getLikeCount() >= 10 || post.getScrapCount() >= 5) {
            
            String textToEmbed = "제목: " + post.getTitle() + "\n내용: " + post.getContent();
            if (post.getMetadata() != null && !post.getMetadata().isEmpty()) {
                textToEmbed += "\n메타데이터: " + post.getMetadata().toString();
            }
            
            // 비동기 스레드로 넘길 불변(Final) 변수 복사
            final String finalText = textToEmbed;
            final Long postId = post.getId();
            final Long campusId = post.getBoard().getCampus().getId();
            
            if (log.isDebugEnabled()) {
                log.debug("🚀 [LikeService] Triggering async Chunk embeddings for Hot Post ID: {}", postId);
            }
            
            // 2. 완벽하게 격리된 백그라운드 스레드 & 트랜잭션 실행
            CompletableFuture.runAsync(() -> {
                transactionTemplate.execute(status -> {
                    try {
                        // 중복 생성 방지
                        if (documentChunkRepository.existsBySourceTypeAndSourceId(AiSourceType.POST, postId)) return null;
                        
                        List<String> chunks = aiService.chunkText(finalText, 400);
                        int idx = 1;
                        
                        for (String chunk : chunks) {
                            List<Double> vector = aiService.generateEmbedding(chunk);
                            if (vector != null) {
                                documentChunkRepository.insertChunk(
                                    AiSourceType.POST, 
                                    postId, 
                                    campusId, 
                                    idx++, 
                                    chunk, 
                                    vector.toString()
                                );
                            }
                        }
                        if (log.isDebugEnabled()) {
                            log.debug("✅ [LikeService] Async Chunk Embeddings saved successfully!");
                        }
                    } catch (Exception e) {
                        log.error("❌ [LikeService] Async Chunk Embedding failed", e);
                        status.setRollbackOnly(); // 백그라운드 트랜잭션만 안전하게 롤백
                    }
                    return null;
                });
            });
        }
    }
}