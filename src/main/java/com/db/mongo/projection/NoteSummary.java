package com.db.mongo.projection;

import java.time.Instant;

public interface NoteSummary {
    String getId();

    String getTitle();

    Instant getCreatedAt();
}
