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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final CommentRepository commentRepository; 
    private final UserRepository userRepository;
    private final BoardRepository boardRepository;

    @Override
    public Page<PostListResponseDto> getPostsByBoard(Long boardId, Pageable pageable) {
        // Repository를 사용해 DB에서 Post 엔티티 페이지를 조회
        return postRepository.findAllByBoardIdOrderByCreatedAtDesc(boardId, pageable)
                .map(PostListResponseDto::from); // 각 Post를 PostListResponseDto로 변환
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

        // 2. 해당 게시글의 댓글 목록 조회
        List<Comment> comments = commentRepository.findAllByPostIdOrderByCreatedAtAsc(postId);

        // 3. 댓글 엔티티 목록을 DTO 목록으로 변환
        List<CommentResponseDto> commentDtos = comments.stream()
                .map(CommentResponseDto::from)
                .toList();

        // 4. 게시글 정보와 댓글 DTO 목록을 함께 사용하여 최종 DTO 생성
        return PostDetailResponseDto.from(post, commentDtos);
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
}