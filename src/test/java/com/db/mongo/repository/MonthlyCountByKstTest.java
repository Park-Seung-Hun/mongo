package com.db.mongo.repository;

import com.db.mongo.projection.MonthlyCount;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class MonthlyCountByKstTest extends NoteDocumentCudRepositoryTest {
    private void insert(String title, java.util.List<String> tags, Instant createdAt) {
        mongoTemplate.getCollection("notes").insertOne(
                new Document()
                        .append("title", title)
                        .append("content", "c")
                        .append("tags", tags)
                        .append("created_at", Date.from(createdAt))
        );
    }

    @Nested
    @DisplayName("기본 동작")
    class Basic {

        @Test
        @DisplayName("KST 기준 월 버킷으로 집계 후 오름차순 정렬")
        void buckets_by_month_kst_sorted_asc() {
            // given
            insert("j1", List.of("a"), Instant.parse("2024-01-05T00:00:00Z")); // Jan
            insert("j2", List.of("a"), Instant.parse("2024-01-20T12:00:00Z")); // Jan
            insert("f1", List.of("b"), Instant.parse("2024-02-10T08:00:00Z")); // Feb
            insert("m1", List.of("c"), Instant.parse("2024-03-01T00:00:00Z")); // Mar
            insert("m2", List.of("c"), Instant.parse("2024-03-15T10:00:00Z")); // Mar
            insert("m3", List.of("c"), Instant.parse("2024-03-31T12:00:00Z")); // Mar

            // when
            List<MonthlyCount> rows = noteRepository.monthlyCountByKst(
                    Instant.parse("2024-01-01T00:00:00Z"),
                    Instant.parse("2024-03-31T23:59:59Z")
            );

            // then
            assertThat(rows).extracting(MonthlyCount::getMonth)
                    .containsExactly("2024-01", "2024-02", "2024-03");
            assertThat(rows).extracting(MonthlyCount::getCount)
                    .containsExactly(2L, 1L, 3L);
        }
    }

    @Nested
    @DisplayName("에지 케이스")
    class EdgeCases {

        @Test
        @DisplayName("데이터가 없으면 빈 배열")
        void empty_when_no_data() {
            List<MonthlyCount> rows = noteRepository.monthlyCountByKst(
                    Instant.parse("2025-01-01T00:00:00Z"),
                    Instant.parse("2025-01-31T23:59:59Z")
            );
            assertThat(rows).isEmpty();
        }

        @Test
        @DisplayName("from/to null이거나 from > to 이면 IllegalArgumentException")
        void invalid_params_throw() {
            Instant from = Instant.parse("2024-01-01T00:00:00Z");
            Instant to = Instant.parse("2024-01-31T23:59:59Z");

            assertThatThrownBy(() -> noteRepository.monthlyCountByKst(null, to))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> noteRepository.monthlyCountByKst(from, null))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> noteRepository.monthlyCountByKst(to, from))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
