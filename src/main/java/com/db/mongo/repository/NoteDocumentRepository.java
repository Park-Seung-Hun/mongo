package com.db.mongo.repository;

import com.db.mongo.document.Note;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface NoteDocumentRepository extends MongoRepository<Note, String> {
}
