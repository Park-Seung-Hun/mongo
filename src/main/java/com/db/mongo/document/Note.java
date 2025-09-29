package com.db.mongo.document;

import lombok.Getter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

@Getter
@Document("notes")
public class Note {
    @Id
    private String id;
    private String title;
    private String content;
    private List<String> tags;
    @Field("created_at")
    private Instant createdAt;

    public Note(String title, String content, List<String> tags) {
        this.title = title;
        this.content = content;
        this.tags = tags;
        this.createdAt =  Instant.now();
    }
}
