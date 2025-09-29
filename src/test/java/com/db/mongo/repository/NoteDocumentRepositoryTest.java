package com.db.mongo.repository;

import com.db.mongo.document.Note;
import com.db.mongo.projection.NoteSummary;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@ActiveProfiles("test")
class NoteDocumentRepositoryTest {
    @Autowired
    NoteDocumentRepository noteDocumentRepository;
    @Autowired
    MongoTemplate mongoTemplate;

    @BeforeEach
    void clean() {
        noteDocumentRepository.deleteAll();
    }

    private void insertFiveNotesWithIncreasingCreatedAt(Instant base) {
        List<Document> docs = IntStream.range(0, 5)
                .mapToObj(i -> new Document()
                        .append("title", "note-" + i)
                        .append("content", "hello-" + i)
                        .append("tags", List.of("mongodb", "study"))
                        .append("created_at", Date.from(base.plusSeconds(i)))
                )
                .toList();
        mongoTemplate.getCollection("notes").insertMany(docs);
    }

    @Nested
    @DisplayName("복합 인덱스 {tags:1, created_at:-1}")
    class CompoundIndex {

        @Test
        @DisplayName("성공 케이스 : 애플리케이션 시작 시 인덱스 자동 생성")
        void index_is_created_on_startup() {
            // given
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            insertFiveNotesWithIncreasingCreatedAt(base);

            // then: 인덱스 목록에 우리가 선언한 인덱스가 있는지 확인
            List<Document> indexes = mongoTemplate.getCollection("notes")
                    .listIndexes()
                    .into(new ArrayList<>());

            // 이름과 키 구성 검증
            Document found = indexes.stream()
                    .filter(doc -> "idx_tags_createdAt".equals(doc.getString("name")))
                    .findFirst().orElse(null);

            assertThat(found).as("idx_tags_createdAt 존재 확인").isNotNull();
            Document key = (Document) found.get("key");
            assertThat(key.get("tags")).isEqualTo(1);
            assertThat(key.get("created_at")).isEqualTo(-1);
        }
    }

    @Nested
    @DisplayName("페이지 1 (처음) — page=0, size=3")
    class FirstPage {

        @Test
        @DisplayName("성공 케이스 : Note 5개 저장, size=3, page=0 → created_at 내림차순 상위 3건 반환")
        void first_page_returns_top3_sorted_by_createdAt_desc() {
            // given
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            insertFiveNotesWithIncreasingCreatedAt(base);
            Pageable pageable = PageRequest.of(0, 3, Sort.by(Sort.Direction.DESC, "createdAt"));

            // when
            Page<NoteSummary> page = noteDocumentRepository.findByTagsAndCreatedAtSince(
                    List.of("mongodb"),
                    base.minusSeconds(1), // 모든 문서 포함
                    pageable
            );

            // then
            assertThat(page.getTotalElements()).isEqualTo(5);
            assertThat(page.getNumber()).isEqualTo(0);
            assertThat(page.getSize()).isEqualTo(3);
            assertThat(page.getContent()).hasSize(3);

            // 기대 순서: note-4, note-3, note-2
            var titles = page.map(NoteSummary::getTitle).getContent();
            assertThat(titles).containsExactly("note-4", "note-3", "note-2");

            var createdAts = page.map(NoteSummary::getCreatedAt).getContent();
            assertThat(createdAts).containsExactly(
                    base.plusSeconds(4),
                    base.plusSeconds(3),
                    base.plusSeconds(2)
            );
        }
    }

    @Nested
    @DisplayName("페이지 2 (다음) — page=1, size=3")
    class SecondPage {

        @Test
        @DisplayName("성공 케이스 : Note 5개 저장, size=3, page=1 → 남은 2건 반환 (created_at 비교)")
        void second_page_returns_remaining2_sorted_by_createdAt_desc() {
            // given
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            insertFiveNotesWithIncreasingCreatedAt(base);
            Pageable pageable = PageRequest.of(1, 3, Sort.by(Sort.Direction.DESC, "createdAt"));

            // when
            Page<NoteSummary> page = noteDocumentRepository.findByTagsAndCreatedAtSince(
                    List.of("mongodb"),
                    base.minusSeconds(1),
                    pageable
            );

            // then
            assertThat(page.getTotalElements()).isEqualTo(5);
            assertThat(page.getNumber()).isEqualTo(1);
            assertThat(page.getSize()).isEqualTo(3);
            assertThat(page.getContent()).hasSize(2);
            assertThat(page.hasNext()).isFalse();
            assertThat(page.hasPrevious()).isTrue();

            // 기대 순서: note-1, note-0
            var titles = page.map(NoteSummary::getTitle).getContent();
            assertThat(titles).containsExactly("note-1", "note-0");

            var createdAts = page.map(NoteSummary::getCreatedAt).getContent();
            assertThat(createdAts).containsExactly(
                    base.plusSeconds(1),
                    base.plusSeconds(0)
            );
        }
    }

    @Nested
    @DisplayName("시간대 필터 — Asia/Seoul 기준 since 적용")
    class TimezoneFilter {

        @Test
        @DisplayName("성공 케이스 : Asia/Seoul 기준 since부터의 데이터만 반환 (경계 포함)")
        void filter_by_since_in_kst_inclusive_boundary() {
            // given
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            insertFiveNotesWithIncreasingCreatedAt(base); // note-0..4, created_at: base+0s..+4s

            // Asia/Seoul(UTC+9) 시각으로 09:00:02를 만든 뒤 Instant로 변환 => base.plusSeconds(2)
            ZoneId KST = ZoneId.of("Asia/Seoul");
            ZonedDateTime sinceKst = ZonedDateTime.ofInstant(base, KST).plusSeconds(2); // 2024-01-01T09:00:02+09:00
            Instant since = sinceKst.toInstant();

            // page=0, size=10, createdAt 내림차순
            Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt"));

            // when
            Page<NoteSummary> page = noteDocumentRepository.findByTagsAndCreatedAtSince(
                    List.of("mongodb"),
                    since,
                    pageable
            );

            // then
            assertThat(since).isEqualTo(base.plusSeconds(2)); // 타임존 변환이 올바른지 확인
            assertThat(page.getTotalElements()).isEqualTo(3); // note-2,3,4만 포함
            assertThat(page.getContent()).hasSize(3);

            var titles = page.map(NoteSummary::getTitle).getContent();
            assertThat(titles).containsExactly("note-4", "note-3", "note-2"); // 내림차순

            var createdAts = page.map(NoteSummary::getCreatedAt).getContent();
            assertThat(createdAts).containsExactly(
                    base.plusSeconds(4),
                    base.plusSeconds(3),
                    base.plusSeconds(2) // 경계 포함 여부 검증
            );
        }
    }

    @Nested
    @DisplayName("연결/CRUD 스모크")
    class Smoke {
        @Test
        @DisplayName("성공 케이스 : save → findAll 로 1건 확인")
        void save_and_find() {
            String title = "mongo start";
            String content = "hello";
            List<String> tags = List.of("mongodb", "study");
            Note note = new Note(title, content, tags);
            noteDocumentRepository.save(note);

            List<Note> all = noteDocumentRepository.findAll();
            assertThat(all)
                    .hasSize(1)
                    .first()
                    .extracting(Note::getTitle, Note::getContent, Note::getTags)
                    .containsExactly(title, content, tags);
        }
    }
}