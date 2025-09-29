package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class RemoveTagTest extends NoteDocumentCudRepositoryTest {
    @Nested
    @DisplayName("성공 케이스")
    class Success {
        @Test
        @DisplayName("태그가 있으면 $pull 로 제거 (modifiedCount=1)")
        void remove_existing_tag() {
            // given
            String id = saveNote("n1", List.of("mongodb", "alpha", "beta"));
            // when
            long modified = noteRepository.removeTag(id, "alpha");
            // then
            assertThat(modified).isEqualTo(1L);
            Note loaded = noteRepository.findById(id).orElseThrow();
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("mongodb", "beta");
        }
    }

    @Nested
    @DisplayName("무변경 케이스")
    class Noop {
        @Test
        @DisplayName("없는 태그 제거 시도 (modifiedCount=0)")
        void remove_absent_tag_noop() {
            // given
            String id = saveNote("n2", List.of("mongodb", "beta"));
            // when
            long modified = noteRepository.removeTag(id, "alpha"); // alpha 없음
            // then
            assertThat(modified).isEqualTo(0L);
            Note loaded = noteRepository.findById(id).orElseThrow();
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("mongodb", "beta");
        }
    }

    @Nested
    @DisplayName("예외 케이스")
    class ExceptionCase {
        @Test
        @DisplayName("존재하지 않는 id면 IllegalArgumentException")
        void invalid_id_throws() {
            String invalid = "66f8d9c8e7b7d3f2a1b0c9e8";
            assertThatThrownBy(() -> noteRepository.removeTag(invalid, "mongodb"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Note Collection not found by id");
        }

        @Test
        @DisplayName("빈 태그면 IllegalArgumentException")
        void blank_tag_throws() {
            String id = saveNote("n3", List.of("mongodb"));
            assertThatThrownBy(() -> noteRepository.removeTag(id, " "))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("tag must not be blank");
        }
    }

    @Nested
    @DisplayName("ID 타입 호환")
    class IdTypeCompatibility {
        @Test
        @DisplayName("문자열 _id 문서도 $pull 동작")
        void string_id_supported() {
            // given: _id를 문자열로 직접 삽입
            String strId = "N-STR-2";
            Instant now = Instant.parse("2024-01-01T00:00:00Z");
            mongoTemplate.getCollection("notes").insertOne(
                    new Document()
                            .append("_id", strId)
                            .append("title", "n4")
                            .append("content", "c4")
                            .append("tags", List.of("mongodb", "alpha"))
                            .append("created_at", java.util.Date.from(now))
            );
            // when
            long modified = noteRepository.removeTag(strId, "alpha");
            // then
            assertThat(modified).isEqualTo(1L);
            Note loaded = mongoTemplate.findById(strId, Note.class);
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("mongodb");
        }
    }
}
