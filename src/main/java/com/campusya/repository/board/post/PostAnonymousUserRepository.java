package com.campusya.repository.board.post;

import com.campusya.domain.board.post.Post;
import com.campusya.domain.board.post.PostAnonymousUser;
import com.campusya.domain.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PostAnonymousUserRepository extends JpaRepository<PostAnonymousUser, Long> {

    // 1. 특정 게시글(Post)에 특정 사용자(User)가 이미 익명으로 등록되었는지 조회
    Optional<PostAnonymousUser> findByPostAndUser(Post post, User user);

    // 2. 특정 게시글(Post)의 '익명 방명록' 전체를 조회 (게시글 상세 조회 시 사용)
    List<PostAnonymousUser> findAllByPost(Post post);

    // 3. 특정 게시글(Post)에서 가장 마지막으로 할당된 익명 번호를 조회 (새 번호 발급 시 사용)
    Optional<PostAnonymousUser> findTopByPostOrderByAnonymousNumberDesc(Post post);
}