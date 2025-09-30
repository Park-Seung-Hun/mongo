package com.db.mongo.document;

import lombok.Getter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.Instant;
import java.util.List;

/**
 * Note 엔티티.
 *
 * <p>컬렉션: <code>notes</code></p>
 *
 * <p>복합 인덱스: <code>{'tags': 1, 'created_at': -1}</code><br>
 * tags 포함 여부(<code>$in</code>) + created_at 내림차순 정렬/범위쿼리(<code>$gte</code>) 최적화</p>
 *
 * <p>필드 매핑:</p>
 * <ul>
 *   <li><b>id</b>: MongoDB ObjectId 문자열</li>
 *   <li><b>title</b>: 제목</li>
 *   <li><b>content</b>: 본문</li>
 *   <li><b>tags</b>: 태그 목록 (예: <code>["mongodb","study"]</code>)</li>
 *   <li><b>createdAt</b> (<code>@Field("created_at")</code>): 생성 시각(UTC Instant), Mongo 필드명은 <code>created_at</code></li>
 * </ul>
 */
@Getter
@Document("notes")
@CompoundIndex(name = "idx_tags_createdAt", def = "{'tags' : 1, 'created_at': -1}")
public class Note {
    @Id
    private String id;
    @Indexed(unique = true)
    @TextIndexed(weight = 2.0f)
    private String title;
    @TextIndexed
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
