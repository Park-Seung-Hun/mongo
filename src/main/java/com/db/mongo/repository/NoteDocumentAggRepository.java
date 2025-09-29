package com.db.mongo.repository;

import com.db.mongo.projection.TagCount;

import java.time.Instant;
import java.util.List;

public interface NoteDocumentAggRepository {
    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.aggregate([
     *   { $match:  { created_at: { $gte: <since> } } },
     *   { $unwind: "$tags" },
     *   { $group:  { _id: "$tags", count: { $sum: 1 } } },
     *   { $project:{ _id: 0, tag: "$_id", count: 1 } },
     *   { $sort:   { count: -1, tag: 1 } },
     *   { $limit:  <limit> }
     * ])
     * }</pre>
     * 설명:<br>
     * - 필터: created_at ≥ &lt;since&gt;<br>
     * - 태그 펼치기: $unwind "$tags"<br>
     * - 집계: 태그별 문서 출현 횟수 count<br>
     * - 정렬: count 내림차순, count 동률 시 태그명 오름차순<br>
     * - 제한: 상위 &lt;limit&gt;개
     *
     * @param since 기준 시각(이상)
     * @param limit 상위 N개 (양수)
     * @return (tag, count) 목록
     */
    List<TagCount> topTagsSince(Instant since, int limit);
}
