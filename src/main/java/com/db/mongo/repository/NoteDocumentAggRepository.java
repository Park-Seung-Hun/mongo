package com.db.mongo.repository;

import com.db.mongo.projection.MonthlyCount;
import com.db.mongo.projection.TagCount;

import java.time.Instant;
import java.util.List;

public interface NoteDocumentAggRepository {

    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.aggregate([
     *   { $match: { created_at: { $gte: <from>, $lte: <to> } } },
     *   { $addFields: {
     *       month: { $dateTrunc: { date: "$created_at", unit: "month", timezone: "Asia/Seoul" } }
     *   }},
     *   { $group:  { _id: "$month", count: { $sum: 1 } } },
     *   { $project:{ _id: 0,
     *                month: { $dateToString: { format: "%Y-%m", date: "$_id", timezone: "Asia/Seoul" } },
     *                count: 1 } },
     *   { $sort:   { month: 1 } }
     * ])}</pre>
     * 설명:<br>
     * - 기간 필터: created_at ∈ [from, to] (양끝 포함)<br>
     * - KST 기준 월 버킷: $dateTrunc(..., unit:"month", timezone:"Asia/Seoul")<br>
     * - 결과: (month="YYYY-MM", count) 오름차순 정렬
     *
     * @param from 포함 시작 시각(UTC Instant)
     * @param to   포함 종료 시각(UTC Instant)
     * @return 월별 건수 목록(오름차순)
     */
    List<MonthlyCount> monthlyCountByKst(Instant from, Instant to);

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
