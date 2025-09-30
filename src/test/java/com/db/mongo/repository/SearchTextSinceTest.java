package com.db.mongo.repository;

import com.db.mongo.projection.NoteTextHit;
import org.assertj.core.api.Assertions;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class SearchTextSinceTest extends NoteDocumentCudRepositoryTest {

    private void insert(String title, String content, List<String> tags, Instant createdAt) {
        mongoTemplate.getCollection("notes").insertOne(
                new Document()
                        .append("title", title)
                        .append("content", content)
                        .append("tags", tags)
                        .append("created_at", Date.from(createdAt))
        );
    }

    @Nested
    @DisplayName("기본 동작")
    class Basic {
        @Test
        @DisplayName("score DESC, 동점이면 created_at DESC로 페이징")
        void sort_by_score_then_createdAt_desc() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");
            // 점수 차이를 크게 만들기 위해 'mongodb' 빈도/위치 다르게 넣기
            insert("MongoDB basics", "mongodb mongodb spring", List.of("a"), t.plusSeconds(1));
            insert("Spring with MongoDB", "spring mongodb", List.of("b"), t.plusSeconds(2));
            insert("Java only", "java tips", List.of("c"), t.plusSeconds(3));
            insert("MongoDB pro", "mongodb mongodb mongodb", List.of("d"), t.plusSeconds(4));

            var pageable = PageRequest.of(0, 2, Sort.unsorted()); // 정렬은 구현에서 score/meta로 수행
            Page<NoteTextHit> page = noteRepository.searchTextSince("mongodb", t, pageable);

            assertThat(page.getTotalElements()).isEqualTo(3); // "java only"는 제외
            assertThat(page.getContent()).hasSize(2);

            // 점수 높은 문서들이 먼저
            List<String> titles = page.map(NoteTextHit::getTitle).getContent();
            assertThat(titles.get(0)).contains("MongoDB pro");   // mongodb 3회
            assertThat(titles.get(1)).contains("MongoDB basics");// mongodb 2회

            // score 메타 필드가 채워진다
            assertThat(page.getContent().get(0).getScore()).isGreaterThan(page.getContent().get(1).getScore());
        }

        @Test
        @DisplayName("다음 페이지 조회")
        void next_page() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");
            insert("MongoDB basics", "mongodb mongodb spring", List.of("a"), t.plusSeconds(1));
            insert("Spring with MongoDB", "spring mongodb", List.of("b"), t.plusSeconds(2));
            insert("MongoDB pro", "mongodb mongodb mongodb", List.of("d"), t.plusSeconds(4));

            var pageable = PageRequest.of(1, 2);
            Page<NoteTextHit> page = noteRepository.searchTextSince("mongodb", t, pageable);

            assertThat(page.getTotalElements()).isEqualTo(3);
            assertThat(page.getContent()).hasSize(1);
            assertThat(page.getContent().get(0).getTitle()).contains("Spring with MongoDB");
        }
    }

    @Nested
    @DisplayName("필터")
    class Filter {
        @Test
        @DisplayName("since 이전 문서는 제외")
        void since_filter_applied() {
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            insert("old", "mongodb topic", List.of("a"), base.minusSeconds(1)); // 제외
            insert("new", "mongodb topic", List.of("b"), base.plusSeconds(1));  // 포함

            Page<NoteTextHit> page = noteRepository.searchTextSince("mongodb", base, PageRequest.of(0, 10));

            assertThat(page.getTotalElements()).isEqualTo(1);
            assertThat(page.getContent()).extracting(NoteTextHit::getTitle).containsExactly("new");
        }
    }

    @Nested
    @DisplayName("랭킹 가중치")
    class WeightRanking {

        @Test
        @DisplayName("같은 단어면 title 포함 문서가 content-only 문서보다 먼저 옴")
        void title_weight_beats_content() {
            var t = java.time.Instant.parse("2024-01-01T00:00:00Z");
            // content만 포함
            mongoTemplate.getCollection("notes").insertOne(new org.bson.Document()
                    .append("title", "No keyword here")
                    .append("content", "mongodb tips mongodb")
                    .append("tags", List.of())
                    .append("created_at", Date.from(t.plusSeconds(1))));
            // title에 포함
            mongoTemplate.getCollection("notes").insertOne(new Document()
                    .append("title", "MongoDB guide")
                    .append("content", "some text")
                    .append("tags", List.of())
                    .append("created_at", Date.from(t.plusSeconds(2))));

            var page = noteRepository.searchTextSince("mongodb", t, org.springframework.data.domain.PageRequest.of(0, 10));
            var titles = page.map(NoteTextHit::getTitle).getContent();

            Assertions.assertThat(titles.get(0)).contains("MongoDB guide");
        }
    }


    @Nested
    @DisplayName("에지 케이스")
    class EdgeCases {
        @Test
        @DisplayName("빈 검색어면 IllegalArgumentException")
        void blank_query_throws() {
            Instant now = Instant.parse("2024-02-01T00:00:00Z");
            assertThatThrownBy(() -> noteRepository.searchTextSince("   ", now, PageRequest.of(0, 10)))
                    .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        @DisplayName("since가 null이면 IllegalArgumentException")
        void null_since_throws() {
            assertThatThrownBy(() -> noteRepository.searchTextSince("mongodb", null, PageRequest.of(0, 10)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
