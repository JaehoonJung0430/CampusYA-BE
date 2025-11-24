package com.campusya.domain.board;

import com.campusya.domain.user.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "board_id"})
})
public class BoardPin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "board_pin_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "board_id", nullable = false)
    private Board board;

    private Integer pinOrder; // 핀 순서 (선택 사항, MVP에선 0 또는 created_at 정렬 사용)

    @Builder
    public BoardPin(User user, Board board, Integer pinOrder) {
        this.user = user;
        this.board = board;
        this.pinOrder = pinOrder;
    }
}