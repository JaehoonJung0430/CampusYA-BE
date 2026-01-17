package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.board.post.PostImage;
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
    private final AiService aiService;

    // Helper 메서드
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
    }

    /**
     * Native Query 실행 시 Pageable 정렬 필드명을 DB 컬럼명(Snake Case)으로 변환하는 메서드
     */
    private Pageable convertToNativeQueryPageable(Pageable pageable) {
        if (pageable.getSort().isUnsorted()) {
            return pageable;
        }

        List<Sort.Order> orders = pageable.getSort().stream()
                .map(order -> {
                    String property = order.getProperty();
                    String mappedProperty;

                    // Java Field(CamelCase) -> DB Column(SnakeCase) 매핑
                    switch (property) {
                        case "createdAt": mappedProperty = "created_at"; break;
                        case "updatedAt": mappedProperty = "updated_at"; break;
                        case "likeCount": mappedProperty = "like_count"; break;
                        case "viewCount": mappedProperty = "view_count"; break;
                        case "scrapCount": mappedProperty = "scrap_count"; break;
                        case "commentCount": mappedProperty = "comment_count"; break;
                        default: mappedProperty = property; // 매핑되지 않은 필드는 그대로 사용
                    }

                    return new Sort.Order(order.getDirection(), mappedProperty);
                })
                .collect(Collectors.toList());

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(orders));
    }

    @Override
    public Page<PostListResponseDto> searchPosts(Long boardId, String query, Pageable pageable) {
        User user = getCurrentUser();
        Long userCampusId = user.getCampus().getId();
        List<Long> targetCampusIds = Collections.singletonList(userCampusId);

        Page<Post> posts;

        if (boardId != null) {
            // 1. 특정 게시판 내 검색
            Board board = boardRepository.findById(boardId)
                    .orElseThrow(() -> new IllegalArgumentException("게시판을 찾을 수 없습니다."));

            if (!board.getCampus().getId().equals(userCampusId)) {
                throw new AccessDeniedException("해당 게시판에 접근할 권한이 없습니다. (타 캠퍼스)");
            }

            if (query == null || query.isBlank()) {
                posts = postRepository.findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalse(boardId, pageable);
            } else {
                // [수정] Native Query 사용 시 Pageable 변환 적용
                Pageable nativePageable = convertToNativeQueryPageable(pageable);
                posts = postRepository.searchByBoardIdAndKeyword(boardId, query, nativePageable);
            }
        } else {
            // 2. 캠퍼스 전체 검색
            if (query == null || query.isBlank()) {
                posts = postRepository.findAllByBoard_Campus_IdInAndIsDeletedFalseAndIsHiddenFalse(targetCampusIds, pageable);
            } else {
                // [수정] Native Query 사용 시 Pageable 변환 적용
                Pageable nativePageable = convertToNativeQueryPageable(pageable);
                posts = postRepository.searchByCampusIdsAndKeyword(targetCampusIds, query, nativePageable);
            }
        }
        
        return convertToDtoWithStatus(posts, user);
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
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));

        if (post.getIsDeleted() || post.getIsHidden()) {
            throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        }

        User currentUser = getCurrentUser();

        if (!post.getBoard().getCampus().getId().equals(currentUser.getCampus().getId())) {
            throw new AccessDeniedException("해당 게시글에 접근할 권한이 없습니다. (타 캠퍼스 게시글)");
        }

        postRepository.incrementViewCount(postId);
        post = postRepository.findById(postId).orElseThrow();

        boolean isPostLiked = postLikeRepository.existsByPostAndUser(post, currentUser);
        boolean isPostScrapped = postScrapRepository.existsByPostAndUser(post, currentUser);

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
        
        return PostDetailResponseDto.from(post, commentTree, currentUser, isPostLiked, isPostScrapped);
    }

    @Transactional
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        User user = getCurrentUser();
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));

        if (!board.getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("해당 게시판에 글을 작성할 권한이 없습니다.");
        }

        Post newPost = Post.builder()
                .title(dto.title())
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .metadata(dto.metadata())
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
        User user = getCurrentUser();
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        if (!post.getUser().getId().equals(user.getId())) {
             throw new AccessDeniedException("게시글 수정 권한이 없습니다.");
        }

        post.update(dto.title(), dto.content(), dto.isAnonymous(), dto.metadata());
        
        boolean isLiked = postLikeRepository.existsByPostAndUser(post, user);
        boolean isScrapped = postScrapRepository.existsByPostAndUser(post, user);

        return PostDetailResponseDto.from(post, Collections.emptyList(), user, isLiked, isScrapped);
    }

    @Transactional
    @Override
    public void deletePost(Long postId) {
        User currentUser = getCurrentUser();
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));
        
        if (!post.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("게시글을 삭제할 권한이 없습니다.");
        }
        post.delete();
    }

    @Override
    public Page<PostListResponseDto> getHotPosts(Pageable pageable) {
        User user = getCurrentUser();
        Page<Post> posts = postRepository.findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalse(
                10, 
                pageable
        );
        return convertToDtoWithStatus(posts, user);
    }
    
    @Override
    @Transactional
    public ScrapResponseDto togglePostScrap(Long postId) {
        User user = getCurrentUser();
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글을 찾을 수 없습니다."));

        if (!post.getBoard().getCampus().getId().equals(user.getCampus().getId())) {
            throw new AccessDeniedException("타 캠퍼스의 게시글은 스크랩할 수 없습니다.");
        }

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

        return ScrapResponseDto.builder()
                .scrapCount(updatedPost.getScrapCount())
                .isScrapped(isScrapped)
                .build();
    }

    @Transactional
    public void checkAndGenerateEmbedding(Post post) {
        if (post.getEmbedding() != null) return;
        if (post.getLikeCount() >= 10 || post.getScrapCount() >= 5) {
            // [수정] 메타데이터도 임베딩 텍스트에 포함하도록 변경
            StringBuilder textBuilder = new StringBuilder();
            textBuilder.append("제목: ").append(post.getTitle()).append("\n");
            textBuilder.append("내용: ").append(post.getContent()).append("\n");

            if (post.getMetadata() != null && !post.getMetadata().isEmpty()) {
                textBuilder.append("메타데이터: ").append(post.getMetadata().toString());
            }

            String textToEmbed = textBuilder.toString();
            log.info("Generating embedding for Popular Post ID: {}", post.getId());
            List<Double> vector = aiService.generateEmbedding(textToEmbed);
            if (vector != null) {
                post.updateEmbedding(vector);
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