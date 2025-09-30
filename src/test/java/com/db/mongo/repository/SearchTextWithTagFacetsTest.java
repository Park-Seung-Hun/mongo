package com.db.mongo.repository;

import com.db.mongo.projection.NoteTextHit;
import com.db.mongo.projection.TagCount;
import com.db.mongo.projection.TextSearchFacetedResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class SearchTextWithTagFacetsTest extends NoteDocumentCudRepositoryTest {

    @Nested
    @DisplayName("기본 동작")
    class Basic {

        @Test
        @DisplayName("검색 페이지 + 태그 파싯 Top-3 동시에 반환")
        void page_and_facets_together() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");

            // 매칭 문서들
            insert("MongoDB basics", "intro mongodb", List.of("a", "mongodb", "x"), t.plusSeconds(1));
            insert("Spring Data MongoDB", "spring mongodb", List.of("a", "spring"), t.plusSeconds(2));
            insert("MongoDB pro tips", "mongodb mongodb", List.of("pro", "mongodb"), t.plusSeconds(4));

            // 비매칭(검색어 없음)
            insert("Java only", "java tips", List.of("java"), t.plusSeconds(3));

            // when
            var pageable = PageRequest.of(0, 2); // 첫 페이지 2건
            TextSearchFacetedResult result =
                    noteRepository.searchTextWithTagFacets("mongodb", t, pageable, 3);

            // then: 페이지
            Page<NoteTextHit> page = result.page();
            assertThat(page.getTotalElements()).isEqualTo(3);
            assertThat(page.getContent()).hasSize(2);

            // then: 파싯 (매칭된 3문서의 태그에서 계산)
            // counts: a=2, mongodb=2, pro=1, spring=1, x=1 → Top-3: a(2), mongodb(2), pro(1)
            List<TagCount> facets = result.tagCounts();
            assertThat(facets).hasSize(3);
            assertThat(facets.get(0).getTag()).isEqualTo("a");
            assertThat(facets.get(0).getCount()).isEqualTo(2);
            assertThat(facets.get(1).getTag()).isEqualTo("mongodb");
            assertThat(facets.get(1).getCount()).isEqualTo(2);
            assertThat(facets.get(2).getTag()).isEqualTo("pro");
            assertThat(facets.get(2).getCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("다음 페이지 요청 시 남은 결과와 파싯은 동일하게 계산")
        void next_page() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");

            insert("MongoDB basics", "intro mongodb", List.of("a", "mongodb", "x"), t.plusSeconds(1));
            insert("Spring Data MongoDB", "spring mongodb", List.of("a", "spring"), t.plusSeconds(2));
            insert("MongoDB pro tips", "mongodb mongodb", List.of("pro", "mongodb"), t.plusSeconds(4));

            var pageable = PageRequest.of(1, 2); // 두 번째 페이지: 남은 1건
            TextSearchFacetedResult result =
                    noteRepository.searchTextWithTagFacets("mongodb", t, pageable, 5);

            assertThat(result.page().getTotalElements()).isEqualTo(3);
            assertThat(result.page().getContent()).hasSize(1);
            // 파싯은 전체 매칭 집합 기준이므로 동일
            assertThat(result.tagCounts()).extracting(TagCount::getTag)
                    .containsExactly("a", "mongodb", "pro", "spring", "x");
        }
    }

    @Nested
    @DisplayName("에지 케이스")
    class EdgeCases {
        @Test
        @DisplayName("매칭이 없으면 빈 페이지와 빈 파싯 반환")
        void empty_when_no_match() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");
            TextSearchFacetedResult result =
                    noteRepository.searchTextWithTagFacets("mongodb", t, PageRequest.of(0, 10), 3);

            assertThat(result.page().getTotalElements()).isEqualTo(0);
            assertThat(result.page().getContent()).isEmpty();
            assertThat(result.tagCounts()).isEmpty();
        }

        @Test
        @DisplayName("잘못된 파라미터는 IllegalArgumentException")
        void invalid_params_throw() {
            Instant t = Instant.parse("2024-01-01T00:00:00Z");
            assertThatThrownBy(() -> noteRepository.searchTextWithTagFacets("   ", t, PageRequest.of(0, 10), 3))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> noteRepository.searchTextWithTagFacets("mongodb", null, PageRequest.of(0, 10), 3))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> noteRepository.searchTextWithTagFacets("mongodb", t, null, 3))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> noteRepository.searchTextWithTagFacets("mongodb", t, PageRequest.of(0, 10), 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
