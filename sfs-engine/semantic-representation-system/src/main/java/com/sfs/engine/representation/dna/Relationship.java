package com.sfs.engine.representation.dna;

import java.util.List;
import java.util.Objects;

public record Relationship(String subject, String type, String object,
                           List<String> qualifiers, double confidence) {

    public Relationship {
        Objects.requireNonNull(subject, "subject must not be null");
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(object, "object must not be null");
        if (subject.isBlank() || type.isBlank() || object.isBlank()) {
            throw new IllegalArgumentException("relationship parts must not be blank");
        }
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("confidence must be between 0.0 and 1.0");
        }
        qualifiers = qualifiers == null ? List.of() : List.copyOf(qualifiers);
    }

    public Relationship(String subject, String type, String object) {
        this(subject, type, object, List.of(), 0.5);
    }
}
