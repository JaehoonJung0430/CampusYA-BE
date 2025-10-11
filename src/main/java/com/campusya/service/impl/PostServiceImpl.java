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

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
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
}