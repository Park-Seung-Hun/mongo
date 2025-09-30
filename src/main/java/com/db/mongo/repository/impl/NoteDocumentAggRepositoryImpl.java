package com.db.mongo.repository.impl;

import com.db.mongo.projection.*;
import com.db.mongo.repository.NoteDocumentAggRepository;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.projection.SpelAwareProxyProjectionFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.springframework.data.mongodb.core.aggregation.Aggregation.*;
import static org.springframework.data.mongodb.core.query.Criteria.where;

@Repository
@RequiredArgsConstructor
public class NoteDocumentAggRepositoryImpl implements NoteDocumentAggRepository {
    private final MongoTemplate mongoTemplate;
    // TODO 2025. 9. 29. : Interface 매핑을 위한 Proxy Projection Factory를 사용하지 않고 DTO를 이용해 매핑해도 된다.
    private final SpelAwareProxyProjectionFactory proxyProjectionFactory = new SpelAwareProxyProjectionFactory();


    @Override
    public TextSearchFacetedResult searchTextWithTagFacets(String q, Instant since, Pageable pageable, int facetLimit) {
        // TODO 1) 파라미터 검증
        //  - q 공백 금지, since/pageable null 금지, facetLimit > 0
        if (!StringUtils.hasText(q) || ObjectUtils.isEmpty(since) || ObjectUtils.isEmpty(pageable) || facetLimit <= 0) {
            throw new IllegalArgumentException("Invalid parameter");
        }

        // TODO 2) 공통 match 단계
        Criteria textCriteria = Criteria.where("$text").is(new Document("$search", q));
        Criteria createdAt = where("created_at").gte(Date.from(since));
        MatchOperation matchOperation = match(new Criteria().andOperator(
                textCriteria,
                createdAt
        ));

        // TODO 3) $facet 단계 Document 구성 (results/tagCounts/total)
        // 3-1) results
        AggregationOperation addScoreOperation = ctx -> new Document("$addFields",
                new Document("score", new Document("$meta", "textScore"))
        );
        SortOperation sortOperation = sort(Sort.by(Sort.Direction.DESC, "score", "created_at"));
        ProjectionOperation projectionOperation = project("score")
                .and("_id").as("id")
                .and("title").as("title")
                .and("created_at").as("createdAt");
        SkipOperation skipOperation = skip(pageable.getOffset());
        LimitOperation limitOperation = limit(pageable.getPageSize());

        // 3-2) tagCounts
        UnwindOperation unwindTags = unwind("tags");
        GroupOperation groupTag = group("tags").count().as("count");
        ProjectionOperation projectTag = project("count").and("_id").as("tag");
        SortOperation sortTag = sort(Sort.by(Sort.Order.desc("count"), Sort.Order.asc("tag")));
        LimitOperation limitFacet = limit(facetLimit);

        // 3-3) total
        AggregationOperation totalCount = Aggregation.count().as("value");

        FacetOperation facetOperation = facet(addScoreOperation, sortOperation, projectionOperation, skipOperation, limitOperation).as("results")
                .and(unwindTags, groupTag, projectTag, sortTag, limitFacet).as("tagCounts")
                .and(totalCount).as("total");
        // 3-4) aggregation
        Aggregation aggregation = newAggregation(matchOperation, facetOperation);

        // 4) execute
        AggregationResults<Document> ar = mongoTemplate.aggregate(aggregation, "notes", Document.class);
        Document root = ar.getUniqueMappedResult();
        if (root == null) {
            return new TextSearchFacetedResult(Page.empty(pageable), List.of());
        }

        // 5) results 매핑 -> List<NoteTextHit> + total
        List<Document> resultsDocs = root.getList("results", Document.class, List.of());
        List<NoteTextHit> content = resultsDocs.stream()
                .map(doc -> (NoteTextHit) NoteTextHitDto.of(doc.get("id", ObjectId.class).toHexString(), doc.getString("title"), doc.get("createdAt", Date.class).toInstant(), doc.getDouble("score")))
                .toList();

        List<Document> totalArr = root.getList("total", Document.class, List.of());
        long total = totalArr.isEmpty() ? 0L : ((Number) totalArr.getFirst().get("value")).longValue();

        Page<NoteTextHit> page = new PageImpl<>(content, pageable, total);
        // 6) tagCounts 매핑
        List<Document> tagDocs = root.getList("tagCounts", Document.class, List.of());
        List<TagCount> tagCounts = tagDocs.stream()
                .map(doc -> proxyProjectionFactory.createProjection(TagCount.class, doc))
                .toList();

        // 7) 결과 반환
        return new TextSearchFacetedResult(page, tagCounts);
    }

    @Override
    public List<MonthlyCount> monthlyCountByKst(Instant from, Instant to) {
        if (ObjectUtils.isEmpty(from) || ObjectUtils.isEmpty(to) || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid parameter");
        }
        DateOperators.Timezone timezone = DateOperators.Timezone.valueOf("Asia/Seoul");

        MatchOperation matchOperation = match(where("created_at").gte(from).lte(to));
        AddFieldsOperation addFieldsOperation = addFields().addField("month").withValueOf(DateOperators.DateTrunc.truncateValueOf("created_at").to("month").withTimezone(timezone)).build();
        // raw document로 작성하는 방법
//        AggregationOperation addFieldsOperation = ctx -> new Document("$addFields",
//                new Document("month",
//                        new Document("$dateTrunc",
//                                new Document("date", "$created_at")
//                                        .append("unit", "month")
//                                        .append("timezone", "Asia/Seoul")
//                        )
//                )
//        );
        GroupOperation groupOperation = group("month").count().as("count");
        ProjectionOperation projectionOperation = project("count")
                .and(DateOperators.DateToString.dateOf("_id")
                        .toString("%Y-%m")
                        .withTimezone(timezone)).as("month");
        SortOperation sortOperation = sort(Sort.by(Sort.Order.asc("month")));
        Aggregation aggregation = newAggregation(
                matchOperation,
                addFieldsOperation,
                groupOperation,
                projectionOperation,
                sortOperation
        );

        AggregationResults<Document> notes = mongoTemplate.aggregate(aggregation, "notes", Document.class);
        List<Document> mappedResults = notes.getMappedResults();
        return mappedResults.stream()
                .map(doc -> proxyProjectionFactory.createProjection(MonthlyCount.class, doc))
                .toList();
    }

    @Override
    public List<TagCount> topTagsSince(Instant since, int limit) {
        if (ObjectUtils.isEmpty(since) || limit <= 0) {
            throw new IllegalArgumentException("Invalid Parameter");
        }
        Aggregation aggregation = getAggregation(since, limit);
        AggregationResults<Document> result = mongoTemplate.aggregate(aggregation, "notes", Document.class);
        List<Document> mappedResults = result.getMappedResults();
        return mappedResults.stream()
                .map(doc -> proxyProjectionFactory.createProjection(TagCount.class, doc))
                .toList();
    }

    private Aggregation getAggregation(Instant since, int limit) {
        MatchOperation matchOperation = match(where("created_at").gte(Date.from(since)));
        UnwindOperation unwindOperation = unwind("tags");
        GroupOperation groupOperation = group("tags").count().as("count");
        ProjectionOperation projectionOperation = project("count").and("_id").as("tag");
        SortOperation sortOperation = sort(Sort.by(Sort.Order.desc("count"), Sort.Order.asc("tag")));
        LimitOperation limitOperation = limit(limit);
        return newAggregation(
                matchOperation,
                unwindOperation,
                groupOperation,
                projectionOperation,
                sortOperation,
                limitOperation
        );
    }
}
