package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class UpsertIfAbsentByTitleTest extends NoteDocumentCudRepositoryTest {
    private Note findByTitle(String title) {
        return mongoTemplate.findOne(new Query(Criteria.where("title").is(title)), Note.class);
    }

    @Nested
    @DisplayName("성공 케이스")
    class Success {

        @Test
        @DisplayName("없으면 신규 생성 후 반환")
        void insert_when_absent() {
            // when
            Note result = noteRepository.upsertIfAbsentByTitle(
                    "Unique Title", "initial content", List.of("mongodb", "tdd"));

            // then
            assertThat(result).isNotNull();
            assertThat(result.getId()).isNotBlank();
            assertThat(result.getTitle()).isEqualTo("Unique Title");
            assertThat(result.getContent()).isEqualTo("initial content");
            assertThat(result.getTags()).containsExactlyInAnyOrder("mongodb", "tdd");
            assertThat(result.getCreatedAt()).isNotNull();

            // 실제 DB에도 1건 존재
            Note loaded = findByTitle("Unique Title");
            assertThat(loaded).isNotNull();
        }

        @Test
        @DisplayName("이미 있으면 변경 없이 기존 문서를 반환")
        void return_existing_without_changes() {
            // given: 사전 삽입(내용/태그는 원본)
            mongoTemplate.getCollection("notes").insertOne(
                    new Document()
                            .append("title", "Existing")
                            .append("content", "orig")
                            .append("tags", List.of("x"))
                            .append("created_at", java.util.Date.from(Instant.parse("2024-01-01T00:00:00Z")))
            );

            // when: 다른 초기값을 주더라도 기존 문서 그대로 반환되어야 함
            Note result = noteRepository.upsertIfAbsentByTitle("Existing", "new", List.of("y"));

            // then: 내용/태그가 바뀌지 않음
            assertThat(result.getTitle()).isEqualTo("Existing");
            assertThat(result.getContent()).isEqualTo("orig");
            assertThat(result.getTags()).containsExactly("x");
        }
    }

    @Nested
    @DisplayName("예외 케이스")
    class ExceptionCase {
        @Test
        @DisplayName("title이 비어 있으면 IllegalArgumentException")
        void blank_title_throws() {
            assertThatThrownBy(() -> noteRepository.upsertIfAbsentByTitle("  ", "c", List.of()))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
