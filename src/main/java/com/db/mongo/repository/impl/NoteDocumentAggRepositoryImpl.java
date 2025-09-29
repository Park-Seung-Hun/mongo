package com.db.mongo.repository.impl;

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
