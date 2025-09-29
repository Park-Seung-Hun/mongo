package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataMongoTest
@ActiveProfiles("test")
class NoteDocumentRepositoryTest {
    @Autowired
    NoteDocumentRepository noteDocumentRepository;
    @Autowired
    MongoTemplate mongoTemplate;

    @Nested
    @DisplayName("연결/CRUD 스모크")
    class Smoke {
        @Test
        @DisplayName("성공 케이스 : save → findAll 로 1건 확인")
        void save_and_find() {
            String title = "mongo start";
            String content = "hello";
            List<String> tags = List.of("mongodb", "study");
            Note note = new Note(title, content, tags);
            noteDocumentRepository.save(note);

            List<Note> all = noteDocumentRepository.findAll();
            assertThat(all)
                    .hasSize(1)
                    .first()
                    .extracting(Note::getTitle, Note::getContent, Note::getTags)
                    .containsExactly(title, content, tags);
        }
    }
}