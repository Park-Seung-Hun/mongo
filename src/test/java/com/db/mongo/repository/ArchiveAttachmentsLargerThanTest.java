package com.db.mongo.repository;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class ArchiveAttachmentsLargerThanTest extends NoteDocumentCudRepositoryTest {

    private String insertNoteWithAttachmentsAutoId(List<Document> attachments) {
        Document doc = new Document()
                .append("title", "note-af")
                .append("content", "with attachments")
                .append("tags", List.of("mongodb"))
                .append("created_at", java.util.Date.from(Instant.parse("2024-01-01T00:00:00Z")))
                .append("attachments", attachments);
        mongoTemplate.getCollection("notes").insertOne(doc);
        return doc.getObjectId("_id").toHexString();
    }

    private Document findByHexId(String hex) {
        return mongoTemplate.getCollection("notes")
                .find(new Document("_id", new ObjectId(hex)))
                .first();
    }

    @Nested
    @DisplayName("성공 케이스")
    class Success {

        @Test
        @DisplayName("size ≥ minSize 인 첨부만 archived=true 로 변경 (modifiedCount=1)")
        void archive_large_only() {
            // given: sizes 500(false), 1500(false), 2500(false)
            List<Document> atts = List.of(
                    new Document().append("name", "a").append("size", 500L).append("archived", false),
                    new Document().append("name", "b").append("size", 1500L).append("archived", false),
                    new Document().append("name", "c").append("size", 2500L).append("archived", false)
            );
            String id = insertNoteWithAttachmentsAutoId(atts);

            // when: 임계값 1000
            long modified = noteRepository.archiveAttachmentsLargerThan(id, 1000L);

            // then: 문서가 1건 변경됨
            assertThat(modified).isEqualTo(1L);

            Document loaded = findByHexId(id);
            @SuppressWarnings("unchecked")
            ArrayList<Document> updated = (ArrayList<Document>) loaded.get("attachments");

            // a(500)=false 유지, b(1500)=true, c(2500)=true
            assertThat(updated).extracting(d -> d.get("name")).containsExactly("a", "b", "c");
            assertThat(updated).extracting(d -> d.get("archived")).containsExactly(false, true, true);
        }

        @Test
        @DisplayName("이미 archived=true 인 요소는 건너뛰고 나머지만 업데이트")
        void skip_already_archived() {
            // given: b는 이미 archived=true
            List<Document> atts = List.of(
                    new Document().append("name", "a").append("size", 500L).append("archived", false),
                    new Document().append("name", "b").append("size", 1500L).append("archived", true),
                    new Document().append("name", "c").append("size", 2500L).append("archived", false)
            );
            String id = insertNoteWithAttachmentsAutoId(atts);

            // when
            long modified = noteRepository.archiveAttachmentsLargerThan(id, 1000L);

            // then
            assertThat(modified).isEqualTo(1L);
            Document loaded = findByHexId(id);
            @SuppressWarnings("unchecked")
            ArrayList<Document> updated = (ArrayList<Document>) loaded.get("attachments");

            // a=false, b=true(그대로), c=true(이번에 변경)
            assertThat(updated).extracting(d -> d.get("archived")).containsExactly(false, true, true);
        }
    }

    @Nested
    @DisplayName("무변경 케이스")
    class Noop {
        @Test
        @DisplayName("size 조건에 해당하는 첨부가 없으면 modifiedCount=0")
        void no_match_noop() {
            List<Document> atts = List.of(
                    new Document().append("name", "a").append("size", 100L).append("archived", false),
                    new Document().append("name", "b").append("size", 200L).append("archived", false)
            );
            String id = insertNoteWithAttachmentsAutoId(atts);

            long modified = noteRepository.archiveAttachmentsLargerThan(id, 10_000L);

            assertThat(modified).isEqualTo(0L);
            Document loaded = findByHexId(id);
            @SuppressWarnings("unchecked")
            ArrayList<Document> updated = (ArrayList<Document>) loaded.get("attachments");
            assertThat(updated).extracting(d -> d.get("archived")).containsExactly(false, false);
        }
    }

    @Nested
    @DisplayName("예외 케이스")
    class ExceptionCase {
        @Test
        @DisplayName("존재하지 않는 id면 IllegalArgumentException")
        void invalid_id_throws() {
            String invalid = "66f8d9c8e7b7d3f2a1b0c9e8";
            assertThatThrownBy(() -> noteRepository.archiveAttachmentsLargerThan(invalid, 1000L))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Note Collection not found by id");
        }
    }
}
