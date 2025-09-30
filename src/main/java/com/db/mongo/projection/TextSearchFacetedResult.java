package com.db.mongo.projection;

import org.springframework.data.domain.Page;

import java.util.List;

public record TextSearchFacetedResult(
        Page<NoteTextHit> page,
        List<TagCount> tagCounts) {
}
