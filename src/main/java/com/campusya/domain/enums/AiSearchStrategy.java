package com.campusya.domain.enums;

import lombok.Getter;

@Getter
public enum AiSearchStrategy {
    ACCURACY(0.7, 0.2, 0.1),
    RECENCY(0.5, 0.2, 0.3),
    POPULAR(0.4, 0.5, 0.1);

    private final double simWeight;
    private final double popWeight;
    private final double recWeight;

    AiSearchStrategy(double simWeight, double popWeight, double recWeight) {
        this.simWeight = simWeight;
        this.popWeight = popWeight;
        this.recWeight = recWeight;
    }
}