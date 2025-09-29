package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

@DataMongoTest
@ActiveProfiles("test")
abstract class NoteDocumentCudRepositoryTest {
    @Autowired
    protected NoteDocumentRepository noteRepository;
    @Autowired
    protected MongoTemplate mongoTemplate;

    @BeforeEach
    void clean() {
        // 인덱스 보전이 필요하면 drop 대신 deleteAll
        noteRepository.deleteAll();
    }

    protected String saveNote(String title, List<String> tags) {
        Note n = new Note(title, "content", tags);
        return noteRepository.save(n).getId(); // ObjectId 문자열 반환
    }

}