package com.campusya.domain.character;

import com.campusya.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "character")
public class Character extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "character_id")
    private Long id;

    @Column(nullable = false)
    private String name;

    private String personality;
    private String tone;

    private String selectionImageUrl;
    private String selectionGifUrl;
    private String selectionMessage;

    @OneToMany(mappedBy = "character", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CharacterImage> images = new ArrayList<>();

    @Builder
    public Character(String name, String personality, String tone, 
                     String selectionImageUrl, String selectionGifUrl, 
                     String selectionMessage) {
        this.name = name;
        this.personality = personality;
        this.tone = tone;
        this.selectionImageUrl = selectionImageUrl;
        this.selectionGifUrl = selectionGifUrl;
        this.selectionMessage = selectionMessage;
    }
}