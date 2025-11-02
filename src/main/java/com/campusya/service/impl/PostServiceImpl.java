package com.campusya.service.impl;

import com.campusya.domain.board.Board;
import com.campusya.domain.board.post.Post;
import com.campusya.domain.user.User;
import com.campusya.dto.post.PostCreateRequestDto;
import com.campusya.dto.post.PostCreateResponseDto;
import com.campusya.dto.board.PostListResponseDto;
import com.campusya.repository.board.BoardRepository;
import com.campusya.repository.board.post.PostRepository;
import com.campusya.repository.user.UserRepository;
import com.campusya.service.PostService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.campusya.domain.board.post.Post;
import com.campusya.dto.post.PostDetailResponseDto;
import com.campusya.domain.board.comment.Comment;
import com.campusya.dto.comment.CommentResponseDto;
import com.campusya.repository.board.comment.CommentRepository;
import java.util.List;
import com.campusya.dto.post.PostUpdateRequestDto;
import org.springframework.security.access.AccessDeniedException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository; 
    private final UserRepository userRepository;
    private final BoardRepository boardRepository;

    private static final int HOT_POST_LIKE_THRESHOLD = 10;

    @Override
    public Page<PostListResponseDto> getPostsByBoard(Long boardId, Pageable pageable) {
        //  숨김/삭제되지 않은 게시글만 조회
        return postRepository.findAllByBoardIdAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(boardId, pageable)
                .map(PostListResponseDto::from);
    }

    @Transactional // 👈 쓰기 작업이므로 readOnly가 아닌 일반 Transactional을 사용합니다.
    @Override
    public PostCreateResponseDto createPost(Long boardId, PostCreateRequestDto dto) {
        // 1. 현재 로그인한 사용자의 이메일 가져오기
        String email = SecurityContextHolder.getContext().getAuthentication().getName();

        // 2. 이메일로 User 엔티티 조회
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 3. boardId로 Board 엔티티 조회
        Board board = boardRepository.findById(boardId)
                .orElseThrow(() -> new IllegalArgumentException("게시판 정보를 찾을 수 없습니다."));

        // 4. DTO와 조회된 엔티티들을 사용하여 새로운 Post 엔티티 생성
        Post newPost = Post.builder()
                .title(dto.title())
                .content(dto.content())
                .isAnonymous(dto.isAnonymous())
                .user(user)
                .board(board)
                .build();

        // 5. DB에 Post 저장
        Post savedPost = postRepository.save(newPost);

        // 6. 생성된 Post의 ID를 DTO에 담아 반환
        return PostCreateResponseDto.builder()
                .postId(savedPost.getId())
                .build();
    }

    @Override
    public PostDetailResponseDto getPostDetail(Long postId) {
        // 1. 게시글 조회
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("해당 게시글을 찾을 수 없습니다."));

        if (post.getIsDeleted() || post.getIsHidden()) {
            throw new IllegalArgumentException("삭제되었거나 접근할 수 없는 게시글입니다.");
        }

        // 2. 해당 게시글의 모든 댓글을 가져와 계층 구조로 변환
        List<CommentResponseDto> commentTree = buildCommentTree(postId);

        // 3. 게시글 정보와 완성된 댓글 계층 구조를 함께 사용하여 최종 DTO 생성
        return PostDetailResponseDto.from(post, commentTree);
    }

    private List<CommentResponseDto> buildCommentTree(Long postId) {
        // 1. 게시글의 모든 댓글을 DB에서 조회 (생성 시간 오름차순)
        List<Comment> allComments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);
        
        // 2. 댓글 ID를 키로, DTO를 값으로 갖는 맵을 만들어 빠른 조회를 돕습니다.
        Map<Long, CommentResponseDto> commentDtoMap = new HashMap<>();
        
        // 3. 부모-자식 관계를 설정하기 위해 각 댓글을 DTO로 변환하여 맵에 저장합니다.
        allComments.forEach(comment -> {
            commentDtoMap.put(comment.getId(), CommentResponseDto.from(comment, new ArrayList<>()));
        });

        // 4. 최상위 댓글(부모가 없는 댓글)을 담을 리스트를 생성합니다.
        List<CommentResponseDto> rootComments = new ArrayList<>();

        // 5. 모든 댓글을 순회하며 부모-자식 관계를 설정합니다.
        allComments.forEach(comment -> {
            CommentResponseDto commentDto = commentDtoMap.get(comment.getId());
            if (comment.getParent() != null) {
                // 이 댓글이 대댓글이라면, 부모 댓글의 children 리스트에 추가합니다.
                CommentResponseDto parentDto = commentDtoMap.get(comment.getParent().getId());
                if (parentDto != null) {
                    parentDto.children().add(commentDto);
                }
            } else {
                // 이 댓글이 최상위 댓글이라면, rootComments 리스트에 추가합니다.
                rootComments.add(commentDto);
            }
        });

        return rootComments;
    }

    @Transactional
    @Override
    public void updatePost(Long postId, PostUpdateRequestDto dto) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 수정할 게시글 조회
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));

        // 3. 권한 확인: 현재 사용자가 게시글 작성자인지 확인
        if (!post.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("게시글을 수정할 권한이 없습니다.");
        }

        // 4. 게시글 내용 업데이트
        post.update(dto);
    }

    @Transactional
    @Override
    public void deletePost(Long postId) {
        // 1. 현재 로그인한 사용자 정보 조회
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        User currentUser = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("사용자 정보를 찾을 수 없습니다."));

        // 2. 삭제할 게시글 조회
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new IllegalArgumentException("게시글 정보를 찾을 수 없습니다."));
        
        // 3. 권한 확인: 현재 사용자가 게시글 작성자인지 확인
        if (!post.getUser().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("게시글을 삭제할 권한이 없습니다.");
        }

        // 4. 게시글 논리 삭제
        post.delete();
    }

    @Override
    public Page<PostListResponseDto> getHotPosts(Pageable pageable) {
        // Repository를 사용해 DB에서 인기글 목록을 조회
        return postRepository.findAllByLikeCountGreaterThanEqualAndIsDeletedFalseAndIsHiddenFalseOrderByCreatedAtDesc(
                HOT_POST_LIKE_THRESHOLD, // 👈 좋아요 10개 기준
                pageable
        ).map(PostListResponseDto::from); // DTO로 변환하여 반환
    }
}