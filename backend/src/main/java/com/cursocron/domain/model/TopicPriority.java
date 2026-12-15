package com.cursocron.domain.model;

public enum TopicPriority {
    ALTA(1),
    MEDIA(2),
    BAIXA(3);

    private final int sortWeight;

    TopicPriority(int sortWeight) {
        this.sortWeight = sortWeight;
    }

    public int sortWeight() {
        return sortWeight;
    }
}

