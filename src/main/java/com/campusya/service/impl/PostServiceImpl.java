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
import java.util.stream.Collectors; // 👈 [추가] 이 import 구문이 빠졌습니다.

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

        Map<Long, Integer> anonymousUserMap = postAnonymousUserRepository.findAllByPost(post)
                .stream()
                .collect(Collectors.toMap(
                        pau -> pau.getUser().getId(),
                        PostAnonymousUser::getAnonymousNumber
                ));
        
        Long postAuthorId = post.getUser().getId();
        List<CommentResponseDto> commentTree = buildCommentTree(postId, postAuthorId, anonymousUserMap);
        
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

    private List<CommentResponseDto> buildCommentTree(Long postId, Long postAuthorId, Map<Long, Integer> anonymousUserMap) {
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        
        allComments.forEach(comment -> {
            commentDtoMap.put(comment.getId(), CommentResponseDto.from(comment, new ArrayList<>(), postAuthorId, anonymousUserMap));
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