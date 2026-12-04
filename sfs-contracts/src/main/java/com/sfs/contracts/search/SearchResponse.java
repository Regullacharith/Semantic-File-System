package com.sfs.contracts.search;

import java.util.List;
import java.util.Objects;

public record SearchResponse(
        String query,
        List<SearchResult> results,
        RetrievalMode retrieval,
        long tookMillis) {

    public SearchResponse {
        Objects.requireNonNull(query, "query must not be null");
        Objects.requireNonNull(results, "results must not be null");
        Objects.requireNonNull(retrieval, "retrieval must not be null");

        if (query.isBlank()) {
            throw new IllegalArgumentException("query must not be blank");
        }
        if (tookMillis < 0) {
            throw new IllegalArgumentException("tookMillis must not be negative");
        }

        results = List.copyOf(results);
    }

    public boolean isEmpty() {
        return results.isEmpty();
    }

    public int resultCount() {
        return results.size();
    }

    public enum RetrievalMode {

        OBJECT_ID_LOOKUP("Direct Object ID lookup"),

        SEMANTIC("Semantic similarity search");

        private final String label;

        RetrievalMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
