package com.sfs.contracts.search;

import java.util.Objects;

public record SearchQuery(String text, int maxResults) {

    public static final int DEFAULT_MAX_RESULTS = 20;

    public static final int MAX_ALLOWED_RESULTS = 100;

    public static final int MAX_QUERY_LENGTH = 500;

    private static final String OBJECT_ID_PATTERN = "^sfs-obj-[a-z0-9]{26}$";

    public SearchQuery {
        Objects.requireNonNull(text, "text must not be null");

        text = text.strip();

        if (text.isBlank()) {
            throw new IllegalArgumentException("query text must not be blank");
        }
        if (text.length() > MAX_QUERY_LENGTH) {
            throw new IllegalArgumentException(
                    "query text must not exceed " + MAX_QUERY_LENGTH + " characters");
        }
        if (maxResults < 1 || maxResults > MAX_ALLOWED_RESULTS) {
            throw new IllegalArgumentException(
                    "maxResults must be between 1 and " + MAX_ALLOWED_RESULTS);
        }
    }

    public static SearchQuery of(String text) {
        return new SearchQuery(text, DEFAULT_MAX_RESULTS);
    }

    public boolean isObjectIdLookup() {
        return text.matches(OBJECT_ID_PATTERN);
    }
}
