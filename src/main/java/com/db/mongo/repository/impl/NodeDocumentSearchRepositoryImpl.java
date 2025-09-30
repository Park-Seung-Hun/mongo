package com.db.mongo.repository.impl;

import com.db.mongo.projection.NoteTextHit;
import com.db.mongo.projection.NoteTextHitDto;
import com.db.mongo.repository.NodeDocumentSearchRepository;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.TextCriteria;
import org.springframework.data.mongodb.core.query.TextQuery;
import org.springframework.stereotype.Repository;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Date;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class NodeDocumentSearchRepositoryImpl implements NodeDocumentSearchRepository {
    private final MongoTemplate mongoTemplate;

    @Override
    public Page<NoteTextHit> searchTextSince(String q, Instant since, Pageable pageable) {
        if (!StringUtils.hasText(q) || ObjectUtils.isEmpty(since) || ObjectUtils.isEmpty(pageable)) {
            throw new IllegalArgumentException("Invalid parameter");
        }

        // TODO 2) TextCriteria + TextQuery 구성
        //  - TextCriteria.forDefaultLanguage().matching(q)
        //  - TextQuery.queryText(criteria)
        //      .sortByScore()                  // score 내림차순
        //      .setScoreFieldName("score")     // score를 결과에 포함
        //  - created_at ≥ since 조건 추가: query.addCriteria(Criteria.where("created_at").gte(since))
        //  - fields: _id, title, created_at 포함 (query.fields().include(...))
        //  - with(pageable)
        TextCriteria textSearchCriteria = TextCriteria.forDefaultLanguage().matching(q);
        Criteria createdAtCriteria = Criteria.where("created_at").gte(since);
        TextQuery textQuery = (TextQuery) TextQuery.queryText(textSearchCriteria)
                .sortByScore()
                .addCriteria(createdAtCriteria)
                .with(pageable);
        textQuery.fields().include("_id", "title", "created_at");
        textQuery.setScoreFieldName("score");

        // 실행: 결과 문서
        List<Document> docs = mongoTemplate.find(textQuery, Document.class, "notes");

        // total count: 동일 조건(페이징/정렬 제외)
        TextQuery countQuery = (TextQuery) TextQuery.queryText(textSearchCriteria).addCriteria(createdAtCriteria);
        long total = mongoTemplate.count(countQuery, "notes");

        List<NoteTextHit> content = docs.stream().map(d -> {
            // _id 처리(ObjectId/문자열 호환)
            String id;
            Object rawId = d.get("_id");
            if (rawId instanceof ObjectId oid) {
                id = oid.toHexString();
            } else {
                id = String.valueOf(rawId);
            }

            String title = d.getString("title");
            Date created = d.getDate("created_at");
            double score = d.get("score") instanceof Number n ? n.doubleValue() : 0.0;

            return (NoteTextHit) NoteTextHitDto.of(id, title, created == null ? null : created.toInstant(), score);
        }).toList();

        return new PageImpl<>(content, pageable, total);
    }
}
