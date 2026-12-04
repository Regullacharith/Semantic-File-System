package com.sfs.engine.representation.dna;

import java.util.List;
import java.util.Objects;

public record Fact(
        String statement,
        boolean critical,
        double confidence,
        List<String> qualifiers,
        boolean negated,
        List<String> conditions,
        String numericValue,
        String unit,
        String dateValue,
        int sectionIndex) {

    public Fact {
        Objects.requireNonNull(statement, "statement must not be null");
        if (statement.isBlank()) {
            throw new IllegalArgumentException("fact statement must not be blank");
        }
        if (confidence < 0.0 || confidence > 1.0) {
            throw new IllegalArgumentException("confidence must be between 0.0 and 1.0");
        }
        if (sectionIndex < -1) {
            throw new IllegalArgumentException("section index must be -1 or a valid position");
        }
        qualifiers = qualifiers == null ? List.of() : List.copyOf(qualifiers);
        conditions = conditions == null ? List.of() : List.copyOf(conditions);
    }

    public Fact(String statement, boolean critical, double confidence) {
        this(statement, critical, confidence, List.of(), false, List.of(),
                null, null, null, -1);
    }
}
