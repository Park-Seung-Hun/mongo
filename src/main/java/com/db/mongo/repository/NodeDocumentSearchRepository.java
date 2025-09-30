package com.db.mongo.repository;

import com.db.mongo.projection.NoteTextHit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;

public interface NodeDocumentSearchRepository {
    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.find(
     *   { $text: { $search: <q> }, created_at: { $gte: <since> } },
     *   { _id: 1, title: 1, created_at: 1, score: { $meta: "textScore" } }
     * )
     * .sort({ score: { $meta: "textScore" }, created_at: -1 })
     * .limit(<pageable.pageSize>)
     * .skip(<pageable.offset>)
     * }</pre>
     * 설명:<br>
     * - 조건: 텍스트 검색(q) AND created_at ≥ &lt;since&gt;<br>
     * - 프로젝션: _id, title, created_at, score($meta)<br>
     * - 정렬/페이징: score 내림차순(메타), 동점 시 created_at 내림차순, Pageable 적용
     *
     * @param q      검색어(공백 불가)
     * @param since  포함 기준 시각(이상)
     * @param pageable 정렬/페이징 정보
     * @return Page 형태의 검색 결과(프로젝션)
     */
    Page<NoteTextHit> searchTextSince(String q, Instant since, Pageable pageable);
}
