package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.user.User;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostAnonymousUserRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.PostService;
import com.campusya.service.S3UploadService;
import com.campusya.repository.board.post.PostLikeRepository;
import com.campusya.repository.board.comment.CommentLikeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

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

    private static final int HOT_POST_LIKE_THRESHOLD = 10;

    @Override
    public Page<PostListResponseDto> getPostsByBoard(Long boardId, String query, Pageable pageable) {
        Page<Post> posts;
        if (query == null || query.isBlank()) {
            posts = postRepository.findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(boardId, pageable);
        } else {
            posts = postRepository.findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(boardId, query, pageable);
        }
        return posts.map(PostListResponseDto::from);
    }

    @Override
    public PostDetailResponseDto getPostDetail(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));

        if (post.getIsDeleted() || post.getIsHidden()) {
            throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        }

        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                 .orElseThrow(() -> new IllegalArgumentException("로그인된 사용자 정보를 찾을 수 없습니다."));

        boolean isPostLiked = postLikeRepository.existsByPostAndUser(post, currentUser);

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
        
        return PostDetailResponseDto.from(post, commentTree, currentUser, isPostLiked);
    }

    @Transactional
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));

        Post newPost = Post.builder()
                .title(dto.title())
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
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

    @Transactional
    @Override
    public void updatePost(Long postId, PostUpdateRequestDto dto) {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));

        if (!post.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("게시글을 수정할 권한이 없습니다.");
        }
        post.update(dto);
        
        // [Gap 2 해결] 수정 시 isEdited 플래그 true 설정 (엔티티 변경 감지)
        post.setEdited(true); 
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
        return postRepository.findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(
                HOT_POST_LIKE_THRESHOLD,
                pageable
        ).map(PostListResponseDto::from);
    }

    // --- 헬퍼 메소드 (수정됨) ---

    private List<CommentResponseDto> buildCommentTree(Long postId, 
                                                      Long postAuthorId, 
                                                      Map<Long, Integer> anonymousUserMap,
                                                      User currentUser,
                                                      Set<Long> likedCommentIds) {
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        
        // 엔티티 맵 생성 (부모 조회를 위해)
        Map<Long, Comment> commentEntityMap = allComments.stream()
                .collect(Collectors.toMap(Comment::getId, c -> c));
        
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        List<CommentResponseDto> rootComments = new ArrayList<>();

        for (Comment comment : allComments) {
            // 부모 닉네임 계산
            String parentNickname = null;
            if (comment.getParent() != null) {
                Comment parent = commentEntityMap.get(comment.getParent().getId());
                if (parent != null) {
                    parentNickname = getNicknameForComment(parent, postAuthorId, anonymousUserMap);
                }
            }

            // DTO 생성 (인자 7개)
            CommentResponseDto dto = CommentResponseDto.from(
                    comment,
                    new ArrayList<>(),
                    postAuthorId,
                    anonymousUserMap,
                    currentUser,
                    likedCommentIds,
                    parentNickname // 👈 주입
            );
            
            commentDtoMap.put(comment.getId(), dto);

            if (comment.getParent() != null) {
                CommentResponseDto parentDto = commentDtoMap.get(comment.getParent().getId());
                if (parentDto != null) {
                    parentDto.children().add(dto);
                }
            } else {
                rootComments.add(dto);
            }
        }
        return rootComments;
    }

    // 닉네임 계산 헬퍼
    private String getNicknameForComment(Comment comment, Long postAuthorId, Map<Long, Integer> anonymousUserMap) {
        if (comment.getIsDeleted() || comment.getIsHidden()) {
            return "알 수 없음";
        }
        if (comment.getIsAnonymous()) {
            if (comment.getUser().getId().equals(postAuthorId)) {
                return "익명 (작성자)";
            } else {
                Integer number = anonymousUserMap.get(comment.getUser().getId());
                return (number != null) ? "익명 " + number : "익명";
            }
        } else {
            return comment.getUser().getNickname();
        }
    }
}