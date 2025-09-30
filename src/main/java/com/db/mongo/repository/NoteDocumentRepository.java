package com.db.mongo.repository;

import com.db.mongo.document.Note;
import com.db.mongo.projection.NoteSummary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.time.Instant;
import java.util.List;

public interface NoteDocumentRepository extends MongoRepository<Note, String>, NoteDocumentCudRepository, NoteDocumentAggRepository, NodeDocumentSearchRepository {
    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.find(
     *   { tags: { $in: <tags> }, created_at: { $gte: <createdAt> } },
     *   { _id: 1, title: 1, created_at: 1 }
     * )
     * .sort({ created_at: -1 })
     * .limit(<pageable.pageSize>)
     * .skip(<pageable.offset>)
     * }</pre>
     * 설명:<br>
     * - 조건: tags 배열에 &lt;tags&gt; 중 하나라도 포함, created_at ≥ &lt;createdAt&gt;<br>
     * - 프로젝션: _id, title, created_at만 반환<br>
     * - 정렬/페이징: created_at 내림차순, Pageable에 따른 limit/skip 적용
     */
    @Query(value = "{ 'tags': { $in: ?0 }, 'created_at': { $gte: ?1 } }", fields = "{'_id': 1, 'title':  1, 'created_at':  1}")
    Page<NoteSummary> findByTagsAndCreatedAtSince(List<String> tags, Instant createdAt, Pageable pageable);
}
