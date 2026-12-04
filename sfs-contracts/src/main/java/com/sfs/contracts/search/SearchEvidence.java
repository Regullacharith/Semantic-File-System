package com.sfs.contracts.search;

import java.util.Objects;

public record SearchEvidence(EvidenceType type, String detail) {

    public SearchEvidence {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(detail, "detail must not be null");

        if (detail.isBlank()) {
            throw new IllegalArgumentException("detail must not be blank");
        }
    }

    public enum EvidenceType {

        CONCEPT("Concept"),

        TOPIC("Topic"),

        ENTITY("Entity"),

        FACT("Fact"),

        RELATIONSHIP("Relationship"),

        SUMMARY("Summary"),

        VECTOR_SIMILARITY("Semantic similarity");

        private final String label;

        EvidenceType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
