package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.comment.Comment;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostImage;
import com.campusya.domain.user.User;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.dto.post.PostUpdateRequestDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.comment.CommentRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.PostService;
import com.campusya.service.S3UploadService;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final BoardRepository boardRepository;
    private final S3UploadService s3UploadService;

    private static final int HOT_POST_LIKE_THRESHOLD = 10;

    // 👇 [수정] 'query' 파라미터를 받도록 메소드 시그니처 변경 및 로직 추가
    @Override
    public Page<PostListResponseDto> getPostsByBoard(Long boardId, String query, Pageable pageable) {
        Page<Post> posts;
        
        if (query == null || query.isBlank()) {
            // [검색어 없음]: 기존 로직
            posts = postRepository.findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(boardId, pageable);
        } else {
            // [검색어 있음]: 제목으로 검색
            posts = postRepository.findAllByBoardIdAndTitleContainingIgnoreCaseAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(boardId, query, pageable);
        }
        
        return posts.map(PostListResponseDto::from);
    }

    // 👇 [누락되었던] getPostDetail 메소드
    @Override
    public PostDetailResponseDto getPostDetail(Long postId) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));

        if (post.getIsDeleted() || post.getIsHidden()) {
            throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        }

        List<CommentResponseDto> commentTree = buildCommentTree(postId);
        
        return PostDetailResponseDto.from(post, commentTree);
    }

    @Transactional
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto, List<MultipartFile> images) throws IOException {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));

        // 1. 텍스트 정보로 Post 엔티티 생성
        Post newPost = Post.builder()
                .title(dto.title())
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .user(user)
                .board(board)
                .build();

        // 2. [추가] 이미지 파일 업로드 및 PostImage 생성 (S3 연동)
        if (images != null && !images.isEmpty()) {
            AtomicInteger imageOrder = new AtomicInteger(0); // 이미지 순서를 위한 AtomicInteger
            
            for (MultipartFile file : images) {
                if (!file.isEmpty()) {
                    String imageUrl = s3UploadService.uploadFile(file, "post");
                    
                    PostImage postImage = PostImage.builder()
                            .post(newPost)
                            .imageUrl(imageUrl)
                            .imageOrder(imageOrder.getAndIncrement()) // 0, 1, 2... 순서 저장
                            .build();
                    
                    // Post의 images 리스트에 PostImage를 추가 (JPA CascadeType.ALL로 자동 저장됨)
                    newPost.getImages().add(postImage);
                }
            }
        }

        // 3. Post 엔티티를 저장 (이때 PostImage도 함께 저장됨)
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
    
    // --- 헬퍼 메소드 ---

    private List<CommentResponseDto> buildCommentTree(Long postId) {
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        
        allComments.forEach(comment -> {
            commentDtoMap.put(comment.getId(), CommentResponseDto.from(comment, new ArrayList<>()));
        });

        List<CommentResponseDto> rootComments = new ArrayList<>();

        allComments.forEach(comment -> {
            CommentResponseDto commentDto = commentDtoMap.get(comment.getId());
            if (comment.getParent() != null) {
                CommentResponseDto parentDto = commentDtoMap.get(comment.getParent().getId());
                if (parentDto != null) {
                    parentDto.children().add(commentDto);
                }
            } else {
                rootComments.add(commentDto);
            }
        });

        return rootComments;
    }
}