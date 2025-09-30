package com.db.mongo.repository;

import com.db.mongo.document.Note;

import java.util.List;

public interface NoteDocumentCudRepository {
    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.findAndModify({
     *   query:  { title: <title> },
     *   update: {
     *     $setOnInsert: {
     *       title: <title>,
     *       content: <content>,
     *       tags: <tags>,
     *       created_at: <now>
     *     }
     *   },
     *   new: true,
     *   upsert: true
     * })
     * }</pre>
     * 설명:<br>
     * - 존재하면: 변경 없이 기존 문서를 반환<br>
     * - 없으면: $setOnInsert 로 새 문서를 생성(초기 필드 설정) 후 그 문서를 반환<br>
     * - 반환: upsert 결과 문서(기존 or 신규)
     *
     * @param title   고유 타이틀(공백 불가)
     * @param content 초기 본문(신규 시에만 반영)
     * @param tags    초기 태그(신규 시에만 반영)
     * @return upsert 결과 문서
     */
    Note upsertIfAbsentByTitle(String title, String content, List<String> tags);

    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.updateOne(
     *   { _id: ObjectId(<id>) },
     *   { $set: { "attachments.$[elem].archived": true } },
     *   {
     *     arrayFilters: [
     *       { "elem.size": { $gte: <minSizeBytes> }, "elem.archived": { $ne: true } }
     *     ]
     *   }
     * )
     * }</pre>
     * 설명:<br>
     * - 조건: _id == &lt;id&gt;<br>
     * - 연산: attachments 배열에서 size ≥ &lt;minSizeBytes&gt; 이고 archived != true 인 요소만 archived=true 로 설정(여러 요소 일괄)<br>
     * - 반환: 수정된 문서 수(modifiedCount). 하나라도 변경되면 1, 변경 없음이면 0<br>
     * - 예외: 대상 문서가 없으면 IllegalArgumentException<br>
     *
     * @param id           ObjectId 문자열 또는 일반 문자열 _id
     * @param minSizeBytes 임계 바이트 크기(이상)
     * @return modifiedCount (변경됨=1, 변경 없음=0)
     */
    long archiveAttachmentsLargerThan(String id, long minSizeBytes);

    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.updateOne(
     *   { _id: ObjectId(<id>) },
     *   { $pull: { tags: <tag> } }
     * )
     * }</pre>
     * 설명:<br>
     * - 조건: _id == &lt;id&gt;<br>
     * - 연산: tags 배열에서 &lt;tag&gt; 제거(없으면 변경 없음)<br>
     * - 반환: 수정된 문서 수(modifiedCount). 제거됨=1, 대상 없음=0<br>
     * - 예외: 대상 문서가 없으면 IllegalArgumentException
     */
    long removeTag(String id, String tag);

    /**
     * 원문 쿼리 (Mongo shell):<br>
     * <pre>{@code
     * db.notes.updateOne(
     *   { _id: ObjectId(<id>) },
     *   { $addToSet: { tags: <tag> } }
     * )
     * }</pre>
     * 설명:<br>
     * - 조건: _id == &lt;id&gt;<br>
     * - 연산: tags 배열에 &lt;tag&gt;가 없으면 추가, 이미 있으면 무시(변경 없음)<br>
     * - 반환: 수정된 문서 수(modifiedCount). 추가됨=1, 이미 존재=0<br>
     * - 예외: 대상 문서가 존재하지 않는 경우 구현체에서 {@link IllegalArgumentException} 발생(정책에 따라 변경 가능)
     *
     * @param id  대상 문서의 식별자(ObjectId 문자열 또는 일반 문자열)
     * @param tag 추가할 태그(공백 불가)
     * @return 수정된 문서 수(modifiedCount). 추가됨=1, 이미 존재=0
     */
    long addTagIfAbsent(String id, String tag);
}
