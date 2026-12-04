package com.sfs.engine.representation.dna;

import java.util.List;
import java.util.Objects;

public record StructureNode(String heading, int level, int order,
                            Integer parentOrder, String purpose,
                            List<Integer> factIndexes) {

    public StructureNode {
        Objects.requireNonNull(heading, "heading must not be null");
        if (heading.isBlank()) {
            throw new IllegalArgumentException("heading must not be blank");
        }
        if (level < 1 || level > 6) {
            throw new IllegalArgumentException("level must be between 1 and 6");
        }
        if (order < 0) {
            throw new IllegalArgumentException("order must not be negative");
        }
        Objects.requireNonNull(purpose, "purpose must not be null");
        if (purpose.isBlank()) {
            throw new IllegalArgumentException("purpose must not be blank");
        }
        if (parentOrder != null && parentOrder >= order) {
            throw new IllegalArgumentException("parent order must precede the node order");
        }
        factIndexes = factIndexes == null ? List.of() : List.copyOf(factIndexes);
    }

    public StructureNode(String heading, int level, int order) {
        this(heading, level, order, null, "present content", List.of());
    }
}
