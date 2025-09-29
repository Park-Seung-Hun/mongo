package com.db.mongo.repository;

import com.db.mongo.projection.TagCount;
import org.bson.Document;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class TopTagsSinceTest extends NoteDocumentCudRepositoryTest {

    private void insert(String title, List<String> tags, Instant createdAt) {
        mongoTemplate.getCollection("notes").insertOne(
                new Document()
                        .append("title", title)
                        .append("content", "c")
                        .append("tags", tags)
                        .append("created_at", java.util.Date.from(createdAt))
        );
    }

    @Nested
    @DisplayName("기본 동작")
    class Basic {

        @Test
        @DisplayName("since 이후 데이터만 집계하고, count desc → tag asc 정렬 후 상위 limit 반환")
        void top_tags_since_limit_and_sorting() {
            Instant base = Instant.parse("2024-01-01T00:00:00Z");
            // 포함되지 않을 문서(이전)
            insert("n0", List.of("mongodb","java"), base.minusSeconds(1));
            // 포함될 문서들
            insert("n1", List.of("mongodb","spring"), base.plusSeconds(1));
            insert("n2", List.of("mongodb","spring"), base.plusSeconds(2));
            insert("n3", List.of("java"),               base.plusSeconds(3));
            insert("n4", List.of("mongodb"),            base.plusSeconds(4));

            var since = base; // base 이상만 포함(n0 제외)
            int limit = 2;

            List<TagCount> top = noteRepository.topTagsSince(since, limit);

            // mongodb=3, spring=2, java=1 → 상위 2개 [mongodb(3), spring(2)]
            assertThat(top).hasSize(2);
            assertThat(top.get(0).getTag()).isEqualTo("mongodb");
            assertThat(top.get(0).getCount()).isEqualTo(3);
            assertThat(top.get(1).getTag()).isEqualTo("spring");
            assertThat(top.get(1).getCount()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("정렬 타이 브레이커")
    class TieBreaker {

        @Test
        @DisplayName("count가 같으면 tag 오름차순으로 정렬")
        void tie_sorted_by_tag_asc() {
            Instant t = Instant.parse("2024-02-01T00:00:00Z");
            // mongodb: 2회
            insert("a1", List.of("mongodb"), t.plusSeconds(1));
            insert("a2", List.of("mongodb"), t.plusSeconds(2));
            // java: 2회
            insert("b1", List.of("java"), t.plusSeconds(3));
            insert("b2", List.of("java"), t.plusSeconds(4));
            // spring: 1회
            insert("c1", List.of("spring"), t.plusSeconds(5));

            List<TagCount> all = noteRepository.topTagsSince(t, 10);

            // count desc → 동률(java=2, mongodb=2) 시 tag asc ⇒ java가 mongodb보다 먼저
            assertThat(all).extracting(TagCount::getTag)
                    .startsWith("java", "mongodb"); // 첫 두 개의 순서를 검증
        }
    }

    @Nested
    @DisplayName("에지 케이스")
    class EdgeCases {
        @Test
        @DisplayName("limit이 0 이하이면 IllegalArgumentException")
        void limit_must_be_positive() {
            Instant now = Instant.parse("2024-03-01T00:00:00Z");
            assertThatThrownBy(() -> noteRepository.topTagsSince(now, 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        @Test
        @DisplayName("since가 null이면 IllegalArgumentException")
        void since_must_not_be_null() {
            assertThatThrownBy(() -> noteRepository.topTagsSince(null, 5))
                    .isInstanceOf(IllegalArgumentException.class);
        }
        @Test
        @DisplayName("매칭 데이터가 없으면 빈 목록")
        void empty_when_no_data() {
            Instant now = Instant.parse("2024-04-01T00:00:00Z");
            List<TagCount> top = noteRepository.topTagsSince(now, 5);
            assertThat(top).isEmpty();
        }
    }
}
