package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataMongoTest
@ActiveProfiles("test")
class NoteDocumentCudRepositoryTest {
    @Autowired
    NoteDocumentRepository noteRepository;
    @Autowired
    MongoTemplate mongoTemplate;


    @BeforeEach
    void clean() {
        // 인덱스 보전이 필요하면 drop 대신 deleteAll
        noteRepository.deleteAll();
    }

    private String saveNote(String title, List<String> tags) {
        Note n = new Note(title, "content", tags);
        return noteRepository.save(n).getId(); // ObjectId 문자열 반환
    }

    @Nested
    @DisplayName("성공 케이스")
    class Success {

        @Test
        @DisplayName("태그가 없으면 $addToSet 으로 추가 (modifiedCount=1)")
        void add_new_tag() {
            // given
            String id = saveNote("n1", List.of("alpha")); // alpha만 존재
            // when
            long modified = noteRepository.addTagIfAbsent(id, "mongodb");
            // then
            assertThat(modified).isEqualTo(1L);
            Note loaded = noteRepository.findById(id).orElseThrow();
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("alpha", "mongodb");
        }
    }

    @Nested
    @DisplayName("중복 케이스")
    class Duplicate {

        @Test
        @DisplayName("태그가 이미 있으면 변경 없음 (modifiedCount=0)")
        void add_existing_tag_noop() {
            // given
            String id = saveNote("n2", List.of("mongodb", "alpha"));
            // when
            long modified = noteRepository.addTagIfAbsent(id, "mongodb");
            // then
            assertThat(modified).isEqualTo(0L);
            Note loaded = noteRepository.findById(id).orElseThrow();
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("mongodb", "alpha");
        }
    }

    @Nested
    @DisplayName("예외 케이스")
    class ExceptionCase {

        @Test
        @DisplayName("존재하지 않는 id면 IllegalArgumentException")
        void invalid_id_throws() {
            // given
            String invalid = "66f8d9c8e7b7d3f2a1b0c9e8"; // 임의의 ObjectId 문자열
            // when/then
            assertThatThrownBy(() -> noteRepository.addTagIfAbsent(invalid, "mongodb"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Note Collection not found by id :");
        }
    }

    @Nested
    @DisplayName("ID 타입 호환")
    class IdTypeCompatibility {

        @Test
        @DisplayName("문자열 _id 문서도 업데이트 가능")
        void string_id_supported() {
            // given: _id를 문자열로 직접 삽입
            String strId = "N-STR-1";
            Instant now = Instant.parse("2024-01-01T00:00:00Z");
            mongoTemplate.getCollection("notes").insertOne(
                    new Document()
                            .append("_id", strId)
                            .append("title", "n3")
                            .append("content", "c3")
                            .append("tags", List.of("alpha"))
                            .append("created_at", java.util.Date.from(now))
            );
            // when
            long modified = noteRepository.addTagIfAbsent(strId, "mongodb");
            // then
            assertThat(modified).isEqualTo(1L);
            Note loaded = mongoTemplate.findById(strId, Note.class);
            Assertions.assertNotNull(loaded);
            assertThat(loaded.getTags()).containsExactlyInAnyOrder("alpha", "mongodb");
        }
    }

}