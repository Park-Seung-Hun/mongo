package com.db.mongo.projection;

import lombok.AllArgsConstructor;

import java.time.Instant;

@AllArgsConstructor(staticName = "of")
public class NoteTextHitDto implements NoteTextHit {
    private String id;
    private String title;
    private Instant createdAt;
    private double score;

    @Override
    public String getId() {
        return this.id;
    }

    @Override
    public String getTitle() {
        return this.title;
    }

    @Override
    public Instant getCreatedAt() {
        return this.createdAt;
    }

    @Override
    public double getScore() {
        return this.score;
    }
}
