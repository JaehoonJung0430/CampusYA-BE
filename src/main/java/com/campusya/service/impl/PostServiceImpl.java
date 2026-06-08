package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.board.post.PostScrap;
import com.campusya.domain.enums.AiSourceType;
import com.campusya.domain.user.User;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.dto.scrap.ScrapResponseDto;
import com.campusya.repository.ai.DocumentChunkRepository;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.comment.CommentLikeRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostAnonymousUserRepository;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.board.post.PostScrapRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.AiService;
import com.campusya.service.PostService;
import com.campusya.service.S3UploadService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
    private final DocumentChunkRepository documentChunkRepository; // 🔴 신규 주입
    private final AiService aiService;

    // ... (Helper 메서드 및 조회 로직들은 100% 동일하게 유지됨) ...
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    private Pageable convertToNativeQueryPageable(Pageable pageable) {
        if (pageable.getSort().isUnsorted()) return pageable;
        List<Sort.Order> orders = pageable.getSort().stream().map(order -> {
            String property = order.getProperty();
            String mappedProperty = switch (property) {
                case "createdAt" -> "created_at";
                case "updatedAt" -> "updated_at";
                case "likeCount" -> "like_count";
                case "viewCount" -> "view_count";
                case "scrapCount" -> "scrap_count";
                case "commentCount" -> "comment_count";
                default -> property;
            };
            return new Sort.Order(order.getDirection(), mappedProperty);
        }).collect(Collectors.toList());
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    @Transactional
    @Override
    public Page<PostListResponseDto> searchPosts(Long boardId, String query, Pageable pageable) {
        User user = getCurrentUser();
        Long userCampusId = user.getCampus().getId();
        List<Long> targetCampusIds = Collections.singletonList(userCampusId);
        
        // 👇 [수정됨] Entity 전체가 아닌 DTO로 직접 페이징하여 받아옴
        Page<PostListResponseDto> dtos;

        if (boardId != null) {
            Board board = boardRepository.findById(boardId).orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));
            if (!board.getCampus().getId().equals(userCampusId)) throw new AccessDeniedException("해당 게시판에 접근할 권한이 없습니다. (타 캠퍼스)");
            
            if (query == null || query.isBlank()) {
                dtos = postRepository.findDtoAllByBoardId(boardId, pageable);
            } else {
                // 네이티브 쿼리가 아닌 JPQL을 타게 되므로 pageable을 변환 없이 그대로 넘깁니다.
                dtos = postRepository.searchDtoByBoardIdAndKeyword(boardId, query, pageable);
            }
        } else {
            if (query == null || query.isBlank()) {
                dtos = postRepository.findDtoAllByCampusIds(targetCampusIds, pageable);
            } else {
                dtos = postRepository.searchDtoByCampusIdsAndKeyword(targetCampusIds, query, pageable);
            }
        }
        return attachStatusToDto(dtos, user);
    }

    // 👇 [신규 추가] 이미 변환된 DTO 리스트에 유저의 좋아요/스크랩 상태만 덧씌우는 메서드
    private Page<PostListResponseDto> attachStatusToDto(Page<PostListResponseDto> dtos, User user) {
        Set<Long> likedPostIds = new HashSet<>(postLikeRepository.findLikedPostIdsByUser(user));
        Set<Long> scrappedPostIds = new HashSet<>(postScrapRepository.findScrappedPostIdsByUser(user));
        
        return dtos.map(dto -> {
            boolean isLiked = likedPostIds.contains(dto.postId());
            boolean isScrapped = scrappedPostIds.contains(dto.postId());
            
            // Record 타입이므로 기존 값을 유지한 채 새로운 상태값으로 복사하여 반환
            return new PostListResponseDto(
                    dto.postId(), dto.boardId(), dto.boardName(), dto.title(), dto.preview(),
                    dto.authorNickname(), dto.authorProfileImageUrl(), dto.likeCount(),
                    dto.commentCount(), dto.scrapCount(), dto.isAnonymous(), dto.thumbnailUrl(),
                    dto.createdAt(), isLiked, isScrapped, dto.metadata()
            );
        });
    }

    private Page<PostListResponseDto> convertToDtoWithStatus(Page<Post> posts, User user) {
        Set<Long> likedPostIds = new HashSet<>(postLikeRepository.findLikedPostIdsByUser(user));
        Set<Long> scrappedPostIds = new HashSet<>(postScrapRepository.findScrappedPostIdsByUser(user));
        return posts.map(post -> {
            boolean isLiked = likedPostIds.contains(post.getId());
            boolean isScrapped = scrappedPostIds.contains(post.getId());
            return PostListResponseDto.from(post, isLiked, isScrapped);
        });
    }

    @Override
    @Transactional
    public PostDetailResponseDto getPostDetail(Long postId) {
        Post post = postRepository.findById(postId).orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));
        if (post.getIsDeleted() || post.getIsHidden()) throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        User currentUser = getCurrentUser();
        if (!post.getBoard().getCampus().getId().equals(currentUser.getCampus().getId())) throw new AccessDeniedException("해당 게시글에 접근할 권한이 없습니다. (타 캠퍼스 게시글)");

        postRepository.incrementViewCount(postId);
        post = postRepository.findById(postId).orElseThrow();

        boolean isPostLiked = postLikeRepository.existsByPostAndUser(post, currentUser);
        boolean isPostScrapped = postScrapRepository.existsByPostAndUser(post, currentUser);

        Map<Long, Integer> anonymousUserMap = postAnonymousUserRepository.findAllByPost(post).stream().collect(Collectors.toMap(pau -> pau.getUser().getId(), PostAnonymousUser::getAnonymousNumber));
        List<Long> likedCommentIdList = commentLikeRepository.findLikedCommentIdsByPostAndUser(postId, currentUser.getId());
        Set<Long> likedCommentIds = new HashSet<>(likedCommentIdList);

        Long postAuthorId = post.getUser().getId();
        List<CommentResponseDto> commentTree = buildCommentTree(postId, postAuthorId, anonymousUserMap, currentUser, likedCommentIds);
        return PostDetailResponseDto.from(post, commentTree, currentUser, isPostLiked, isPostScrapped);
    }

    @Transactional
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        User user = getCurrentUser();
        Board board = boardRepository.findById(boardId).orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));
        if (!board.getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("해당 게시판에 글을 작성할 권한이 없습니다.");

        Post newPost = Post.builder().title(dto.title()).content(dto.content()).isAnonymous(dto.isAnonymous()).metadata(dto.metadata()).user(user).board(board).build();

        if (images != null && !images.isEmpty()) {
            AtomicInteger imageOrder = new AtomicInteger(0);
            for (MultipartFile file : images) {
                if (!file.isEmpty()) {
                    String imageUrl = s3UploadService.uploadFile(file, "post");
                    PostImage postImage = PostImage.builder().post(newPost).imageUrl(imageUrl).imageOrder(imageOrder.getAndIncrement()).build();
                    newPost.getImages().add(postImage);
                }
            }
        }
        Post savedPost = postRepository.save(newPost);
        board.increasePostCount();
        return PostCreateResponseDto.builder().postId(savedPost.getId()).build();
    }

    @Override
    @Transactional
    public PostDetailResponseDto updatePost(Long postId, PostUpdateRequestDto dto) {
        User user = getCurrentUser();
        Post post = postRepository.findById(postId).orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));
        if (!post.getUser().getId().equals(user.getId())) throw new AccessDeniedException("게시글 수정 권한이 없습니다.");

        post.update(dto.title(), dto.content(), dto.isAnonymous(), dto.metadata());
        boolean isLiked = postLikeRepository.existsByPostAndUser(post, user);
        boolean isScrapped = postScrapRepository.existsByPostAndUser(post, user);
        return PostDetailResponseDto.from(post, Collections.emptyList(), user, isLiked, isScrapped);
    }

    @Transactional
    @Override
    public void deletePost(Long postId) {
        User currentUser = getCurrentUser();
        Post post = postRepository.findById(postId).orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));
        if (!post.getUser().getId().equals(currentUser.getId())) throw new AccessDeniedException("게시글을 삭제할 권한이 없습니다.");
        post.delete();
        post.getBoard().decreasePostCount();
    }

    @Transactional
    @Override
    public Page<PostListResponseDto> getHotPosts(Pageable pageable) {
        User user = getCurrentUser();
        // 👇 [수정됨] DTO Projection 쿼리 호출 및 최적화된 상태 부착 로직 적용
        Page<PostListResponseDto> dtos = postRepository.findDtoHotPosts(10, pageable);
        return attachStatusToDto(dtos, user);
    }
    
    @Override
    @Transactional
    public ScrapResponseDto togglePostScrap(Long postId) {
        User user = getCurrentUser();
        Post post = postRepository.findById(postId).orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));
        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) throw new AccessDeniedException("타 캠퍼스의 게시글은 스크랩할 수 없습니다.");

        Optional<PostScrap> existingScrap = postScrapRepository.findByPostAndUser(post, user);
        boolean isScrapped;

        if (existingScrap.isPresent()) {
            postScrapRepository.delete(existingScrap.get());
            postScrapRepository.flush();
            postRepository.decrementScrapCount(postId);
            isScrapped = false;
        } else {
            PostScrap newScrap = PostScrap.builder().post(post).user(user).build();
            postScrapRepository.save(newScrap);
            postScrapRepository.flush();
            postRepository.incrementScrapCount(postId);
            isScrapped = true;

            Post updatedPost = postRepository.findById(postId).orElseThrow();
            checkAndGenerateEmbedding(updatedPost);
        }
        
        Post updatedPost = postRepository.findById(postId).orElse(post);
        return ScrapResponseDto.builder().scrapCount(updatedPost.getScrapCount()).isScrapped(isScrapped).build();
    }

    // 🔴 [핵심 변경] 원본 Entity의 embedding 대신 Chunking 후 별도 DB 저장
    @Transactional
    public void checkAndGenerateEmbedding(Post post) {
        if (documentChunkRepository.existsBySourceTypeAndSourceId(AiSourceType.POST, post.getId())) return;
        
        if (post.getLikeCount() >= 10 || post.getScrapCount() >= 5) {
            StringBuilder textBuilder = new StringBuilder();
            textBuilder.append("제목: ").append(post.getTitle()).append("\n");
            textBuilder.append("내용: ").append(post.getContent()).append("\n");
            if (post.getMetadata() != null && !post.getMetadata().isEmpty()) {
                textBuilder.append("메타데이터: ").append(post.getMetadata().toString());
            }
            String textToEmbed = textBuilder.toString();
            
            if (log.isDebugEnabled()) {
                log.debug("Generating Chunk embeddings for Popular Post ID: {}", post.getId());
            }
            
            List<String> chunks = aiService.chunkText(textToEmbed, 800);
            int idx = 1;
            for (String chunk : chunks) {
                List<Double> vector = aiService.generateEmbedding(chunk);
                if (vector != null) {
                    documentChunkRepository.insertChunk(
                        AiSourceType.POST, 
                        post.getId(), 
                        post.getBoard().getCampus().getId(), 
                        idx++, 
                        chunk, 
                        vector.toString()
                    );
                }
            }
        }
    }

    private List<CommentResponseDto> buildCommentTree(Long postId, Long postAuthorId, Map<Long, Integer> anonymousUserMap, User currentUser, Set<Long> likedCommentIds) {
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        Map<Long, Comment> commentEntityMap = allComments.stream().collect(Collectors.toMap(Comment::getId, c -> c));
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        List<CommentResponseDto> rootComments = new ArrayList<>();

        for (Comment comment : allComments) {
            String parentNickname = null;
            if (comment.getParent() != null) {
                Comment parent = commentEntityMap.get(comment.getParent().getId());
                if (parent != null) parentNickname = getNicknameForComment(parent, postAuthorId, anonymousUserMap);
            }
            CommentResponseDto dto = CommentResponseDto.from(comment, new ArrayList<>(), postAuthorId, anonymousUserMap, currentUser, likedCommentIds, parentNickname);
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

    // =========================================================================
    // [V2] 로그인/비로그인 통합을 위한 Optional User 추출 헬퍼 메서드
    // =========================================================================
    private Optional<User> getOptionalCurrentUser() {
        org.springframework.security.core.Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return Optional.empty();
        }
        return userRepository.findByEmail(auth.getName());
    }

    // =========================================================================
    // [V2] 유저 상태 변환 헬퍼 (비로그인일 경우 전부 false)
    // =========================================================================
    private Page<PostListResponseDto> attachStatusToDtoV2(Page<PostListResponseDto> dtos) {
        Optional<User> optionalUser = getOptionalCurrentUser();
        
        // 로그인 상태라면 V1에서 사용하던 기존 헬퍼 메서드 그대로 재활용
        if (optionalUser.isPresent()) {
            return attachStatusToDto(dtos, optionalUser.get());
        }

        // 비로그인 상태일 때는 isLiked, isScrapped를 강제로 false 매핑
        return dtos.map(dto -> new PostListResponseDto(
                dto.postId(), dto.boardId(), dto.boardName(), dto.title(), dto.preview(),
                dto.authorNickname(), dto.authorProfileImageUrl(), dto.likeCount(),
                dto.commentCount(), dto.scrapCount(), dto.isAnonymous(), dto.thumbnailUrl(),
                dto.createdAt(), false, false, dto.metadata()
        ));
    }

    // =========================================================================
    // [V2] 게시글 검색 및 조회 (특정 게시판 & 전체)
    // =========================================================================
    @Override
    public Page<PostListResponseDto> searchPostsV2(Long campusId, Long boardId, String query, Pageable pageable) {
        Page<PostListResponseDto> dtos;
        List<Long> targetCampusIds = Collections.singletonList(campusId);

        if (boardId != null) {
            Board board = boardRepository.findById(boardId)
                    .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));
            
            if (!board.getCampus().getId().equals(campusId)) {
                throw new AccessDeniedException("해당 게시판에 접근할 수 없습니다. (타 캠퍼스)");
            }

            if (query == null || query.isBlank()) {
                dtos = postRepository.findDtoAllByBoardId(boardId, pageable);
            } else {
                dtos = postRepository.searchDtoByBoardIdAndKeyword(boardId, query, pageable);
            }
        } else {
            if (query == null || query.isBlank()) {
                dtos = postRepository.findDtoAllByCampusIds(targetCampusIds, pageable);
            } else {
                dtos = postRepository.searchDtoByCampusIdsAndKeyword(targetCampusIds, query, pageable);
            }
        }

        // 로그인/비로그인 분기가 포함된 V2 헬퍼 호출
        return attachStatusToDtoV2(dtos);
    }

    // =========================================================================
    // [V2] 인기글 목록 조회
    // =========================================================================
    @Override
    public Page<PostListResponseDto> getHotPostsV2(Long campusId, Pageable pageable) {
        // V1의 기존 쿼리를 호출하되, V2 헬퍼로 유저 상태만 씌워줍니다.
        // (V1 getHotPosts가 내부적으로 이미 10개 이상만 가져오는 규칙을 적용 중)
        Page<PostListResponseDto> dtos = postRepository.findDtoHotPosts(10, pageable);
        return attachStatusToDtoV2(dtos);
    }
}