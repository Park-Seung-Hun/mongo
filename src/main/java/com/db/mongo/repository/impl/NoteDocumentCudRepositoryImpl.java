package com.db.mongo.repository.impl;

import com.db.mongo.document.Note;
import com.db.mongo.repository.NoteDocumentCudRepository;
import com.mongodb.client.result.UpdateResult;
import lombok.RequiredArgsConstructor;
import org.bson.types.ObjectId;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class NoteDocumentCudRepositoryImpl implements NoteDocumentCudRepository {
    private final MongoTemplate mongoTemplate;

    @Override
    public long archiveAttachmentsLargerThan(String id, long minSizeBytes) {
        if (minSizeBytes < 0) {
            throw new IllegalArgumentException("Invalid mis size bytes");
        }

        Criteria criteria = buildIdCriteria(id);

        Query query = new Query(criteria);

        Criteria criteria1 = Criteria.where("elem.size").gte(minSizeBytes).and("elem.archived").is(false);
        Update update = new Update()
                .set("attachments.$[elem].archived", true)
                .filterArray(criteria1);

        UpdateResult updateResult = mongoTemplate.updateFirst(query, update, Note.class);

        if (updateResult.getMatchedCount() == 0) {
            throw new IllegalArgumentException("Note Collection not found by id : " + id);
        }
        return updateResult.getModifiedCount();
    }

    @Override
    public long removeTag(String id, String tag) {
        if (!StringUtils.hasText(tag)) {
            throw new IllegalArgumentException("tag must not be blank.");
        }
        Criteria criteria = buildIdCriteria(id);
        Query query = new Query(criteria);
        Update update = new Update().pull("tags", tag);
        UpdateResult updateResult = mongoTemplate.updateFirst(query, update, Note.class);
        if (updateResult.getMatchedCount() == 0) {
            throw new IllegalArgumentException("Note Collection not found by id : " + id);
        }
        return updateResult.getModifiedCount();
    }

    @Override
    public long addTagIfAbsent(String id, String tag) {
        if (!StringUtils.hasText(tag)) {
            throw new IllegalArgumentException("tag must not be blank.");
        }

        Criteria criteria = buildIdCriteria(id);
        Query query = new Query(criteria);
        Update update = new Update().addToSet("tags", tag);

        UpdateResult updateResult = mongoTemplate.updateFirst(query, update, Note.class);
        if (updateResult.getMatchedCount() == 0) {
            throw new IllegalArgumentException("Note Collection not found by id : " + id);
        }
        return updateResult.getModifiedCount();
    }

    private Criteria buildIdCriteria(String id) {
        if (ObjectId.isValid(id)) {
            return Criteria.where("_id").is(new ObjectId(id));
        }
        return Criteria.where("_id").is(id);
    }
}
