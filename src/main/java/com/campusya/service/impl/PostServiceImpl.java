package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.board.post.PostScrap;
import com.campusya.domain.user.User;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.dto.scrap.ScrapResponseDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostAnonymousUserRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.board.post.PostScrapRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.PostService;
import com.campusya.service.S3UploadService;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.service.AiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final S3UploadService s3UploadService;
    private final PostAnonymousUserRepository postAnonymousUserRepository;
    private final PostLikeRepository postLikeRepository;
    private final CommentLikeRepository commentLikeRepository;
    private final PostScrapRepository postScrapRepository;
    private final AiService aiService;

    private static final int HOT_POST_LIKE_THRESHOLD = 10;


    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    @Override
    public Page<PostListResponseDto> searchPosts(Long boardId, String query, Pageable pageable) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        
        Long userCampusId = user.getCampus().getId();
        // 🔹 [핵심] Repository 호환을 위해 단일 ID를 리스트로 변환 (게시판은 내 캠퍼스만 조회)
        List<Long> targetCampusIds = Collections.singletonList(userCampusId);

        Page<Post> posts;

        if (boardId != null) {
            Board board = boardRepository.findById(boardId)
                    .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

            // [유지] 타 캠퍼스 접근 원천 차단 (엄격 모드)
            if (!board.getCampus().getId().equals(userCampusId)) {
                throw new AccessDeniedException("해당 게시판에 접근할 권한이 없습니다. (타 캠퍼스)");
            }

            if (query == null || query.isBlank()) {
                posts = postRepository.findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalse(boardId, pageable);
            } else {
                posts = postRepository.findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalse(boardId, query, pageable);
            }
        } else {
            // 통합 검색 (내 캠퍼스 안에서만)
            if (query == null || query.isBlank()) {
                // 🔹 Repository 메서드가 IN절(List)을 받도록 변경되었으므로 targetCampusIds 전달
                posts = postRepository.findAllByBoard_Campus_IdInAndIsDeletedFalseAndIsHiddenFalse(targetCampusIds, pageable);
            } else {
                // 🔹 Repository 메서드가 IN절(List)을 받도록 변경되었으므로 targetCampusIds 전달
                posts = postRepository.searchByCampusIdsAndKeyword(targetCampusIds, query, pageable);
            }
        }
        return posts.map(PostListResponseDto::from);
    }

    @Override
    @Transactional // 👈 [수정] 조회수 증가를 위해 트랜잭션 필수
    public PostDetailResponseDto getPostDetail(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));

        if (post.getIsDeleted() || post.getIsHidden()) {
            throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        }

        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                 .orElseThrow(() -> new IllegalArgumentException("로그인된 사용자 정보를 찾을 수 없습니다."));

        if (!post.getBoard().getCampus().getId().equals(currentUser.getCampus().getId())) {
            throw new AccessDeniedException("해당 게시글에 접근할 권한이 없습니다. (타 캠퍼스 게시글)");
        }

        // 1. 조회수 증가
        postRepository.incrementViewCount(postId);
        post = postRepository.findById(postId).orElseThrow();

        // 2. 상태 확인 (좋아요, 스크랩)
        boolean isPostLiked = postLikeRepository.existsByPostAndUser(post, currentUser);
        boolean isPostScrapped = postScrapRepository.existsByPostAndUser(post, currentUser); // 👈 [추가]

        Map<Long, Integer> anonymousUserMap = postAnonymousUserRepository.findAllByPost(post)
                .stream()
                .collect(Collectors.toMap(
                        pau -> pau.getUser().getId(),
                        PostAnonymousUser::getAnonymousNumber
                ));
        
        List<Long> likedCommentIdList = commentLikeRepository.findLikedCommentIdsByPostAndUser(postId, currentUser.getId());
        Set<Long> likedCommentIds = new HashSet<>(likedCommentIdList);

        Long postAuthorId = post.getUser().getId();
        List<CommentResponseDto> commentTree = buildCommentTree(postId, postAuthorId, anonymousUserMap, currentUser, likedCommentIds);
        
        // 3. DTO 변환 (isScrapped 전달)
        return PostDetailResponseDto.from(post, commentTree, currentUser, isPostLiked, isPostScrapped);
    }

    @Transactional
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));

        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("해당 게시판에 글을 작성할 권한이 없습니다.");
        }

        Post newPost = Post.builder()
                .title(dto.title())
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .metadata(dto.metadata()) // 👈 [추가] 메타데이터 저장
                .user(user)
                .board(board)
                .build();

        if (images != null && !images.isEmpty()) {
            AtomicInteger imageOrder = new AtomicInteger(0);
            for (MultipartFile file : images) {
                if (!file.isEmpty()) {
                    String imageUrl = s3UploadService.uploadFile(file, "post");
                    PostImage postImage = PostImage.builder()
                            .post(newPost)
                            .imageUrl(imageUrl)
                            .imageOrder(imageOrder.getAndIncrement())
                            .build();
                    newPost.getImages().add(postImage);
                }
            }
        }
        Post savedPost = postRepository.save(newPost);
        return PostCreateResponseDto.builder()
                .postId(savedPost.getId())
                .build();
    }

    @Override
    @Transactional
    public PostDetailResponseDto updatePost(Long postId, PostUpdateRequestDto dto) {
        User user = getCurrentUser(); // 👈 이제 에러 안 남
        
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        // 권한 체크
        if (!post.getUser().getId().equals(user.getId())) {
             throw new AccessDeniedException("게시글 수정 권한이 없습니다.");
        }

        // 업데이트 수행 (metadata 포함)
        post.update(dto.title(), dto.content(), dto.isAnonymous(), dto.metadata());
        
        // 👇 [수정] from 메서드 규격에 맞춰 인자 전달
        // 1. 댓글은 수정 직후 굳이 필요 없으므로 빈 리스트 처리 (성능 최적화)
        // 2. 좋아요/스크랩 여부 DB 조회
        boolean isLiked = postLikeRepository.existsByPostAndUser(post, user);
        boolean isScrapped = postScrapRepository.existsByPostAndUser(post, user);

        return PostDetailResponseDto.from(
            post, 
            Collections.emptyList(), // 댓글 목록 (빈 리스트)
            user,                    // 현재 유저
            isLiked,                 // 좋아요 여부
            isScrapped               // 스크랩 여부
        );
    }

    @Transactional
    @Override
    public void deletePost(Long postId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));
        
        if (!post.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("게시글을 삭제할 권한이 없습니다.");
        }
        post.delete();
    }

    @Override
    public Page<PostListResponseDto> getHotPosts(Pageable pageable) {
        // (기존 유지: 인기글은 '좋아요' 기준이므로 PostRepository의 메서드 그대로 사용)
        return postRepository.findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(
                HOT_POST_LIKE_THRESHOLD,
                pageable
        ).map(PostListResponseDto::from);
    }
    
    // 👇 [신규] 게시글 스크랩 토글 구현
    @Override
    @Transactional
    public ScrapResponseDto togglePostScrap(Long postId) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 게시글은 스크랩할 수 없습니다.");
        }

        Optional<PostScrap> existingScrap = postScrapRepository.findByPostAndUser(post, user);
        boolean isScrapped;

        if (existingScrap.isPresent()) {
            postScrapRepository.delete(existingScrap.get());
            postScrapRepository.flush(); // 👈 [핵심] flush 추가
            postRepository.decrementScrapCount(postId);
            isScrapped = false;
        } else {
            PostScrap newScrap = PostScrap.builder().post(post).user(user).build();
            postScrapRepository.save(newScrap);
            postScrapRepository.flush(); // 👈 [핵심] flush 추가
            postRepository.incrementScrapCount(postId);
            isScrapped = true;

            Post updatedPost = postRepository.findById(postId).orElseThrow();
            checkAndGenerateEmbedding(updatedPost);
        }
        
        Post updatedPost = postRepository.findById(postId).orElse(post);

        return ScrapResponseDto.builder()
                .scrapCount(updatedPost.getScrapCount())
                .isScrapped(isScrapped)
                .build();
    }

    @Transactional
    public void checkAndGenerateEmbedding(Post post) {
        // 이미 임베딩이 있으면 패스
        if (post.getEmbedding() != null) return;

        // 조건: 좋아요 10개 OR 스크랩 5개 이상 (수치 조정 가능)
        if (post.getLikeCount() >= 10 || post.getScrapCount() >= 5) {
            String textToEmbed = "제목: " + post.getTitle() + "\n내용: " + post.getContent();
            
            // AI 호출 (비용 발생하므로 로그 찍기)
            log.info("Generating embedding for Popular Post ID: {}", post.getId());
            List<Double> vector = aiService.generateEmbedding(textToEmbed);
            
            if (vector != null) {
                post.updateEmbedding(vector);
            }
        }
    }

    // --- 헬퍼 메소드 (buildCommentTree, getNicknameForComment) ---
    // (기존 코드 그대로 유지)
    private List<CommentResponseDto> buildCommentTree(Long postId, Long postAuthorId, Map<Long, Integer> anonymousUserMap, User currentUser, Set<Long> likedCommentIds) {
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        Map<Long, Comment> commentEntityMap = allComments.stream().collect(Collectors.toMap(Comment::getId, c -> c));
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        List<CommentResponseDto> rootComments = new ArrayList<>();

        for (Comment comment : allComments) {
            String parentNickname = null;
            if (comment.getParent() != null) {
                Comment parent = commentEntityMap.get(comment.getParent().getId());
                if (parent != null) {
                    parentNickname = getNicknameForComment(parent, postAuthorId, anonymousUserMap);
                }
            }

            CommentResponseDto dto = CommentResponseDto.from(
                    comment, new ArrayList<>(), postAuthorId, anonymousUserMap, currentUser, likedCommentIds, parentNickname
            );
            commentDtoMap.put(comment.getId(), dto);

            if (comment.getParent() != null) {
                CommentResponseDto parentDto = commentDtoMap.get(comment.getParent().getId());
                if (parentDto != null) parentDto.children().add(dto);
            } else {
                rootComments.add(dto);
            }
        }
        return rootComments;
    }

    private String getNicknameForComment(Comment comment, Long postAuthorId, Map<Long, Integer> anonymousUserMap) {
        if (comment.getIsDeleted() || comment.getIsHidden()) return "알 수 없음";
        if (comment.getIsAnonymous()) {
            if (comment.getUser().getId().equals(postAuthorId)) return "익명 (작성자)";
            else {
                Integer number = anonymousUserMap.get(comment.getUser().getId());
                return (number != null) ? "익명 " + number : "익명";
            }
        } else return comment.getUser().getNickname();
    }
}