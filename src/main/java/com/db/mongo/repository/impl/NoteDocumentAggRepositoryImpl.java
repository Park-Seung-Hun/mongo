package com.db.mongo.repository.impl;

import com.db.mongo.projection.MonthlyCount;
import com.db.mongo.projection.TagCount;
import com.db.mongo.repository.NoteDocumentAggRepository;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.*;
import org.springframework.data.projection.SpelAwareProxyProjectionFactory;
import org.springframework.stereotype.Repository;
import org.springframework.util.ObjectUtils;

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
