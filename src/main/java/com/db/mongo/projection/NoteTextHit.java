package com.db.mongo.projection;

import java.time.Instant;

public interface NoteTextHit {
    String getId();

    String getTitle();

    Instant getCreatedAt();

    double getScore();
}
