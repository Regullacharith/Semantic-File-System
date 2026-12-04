package com.sfs.reconstruction.model;

import java.util.List;
import java.util.Objects;

public record RealizationEntry(String elementType, String elementReference,
                               List<Integer> sentenceIndexes) {

    public RealizationEntry {
        Objects.requireNonNull(elementType, "element type must not be null");
        Objects.requireNonNull(elementReference, "element reference must not be null");
        if (elementType.isBlank()) {
            throw new IllegalArgumentException("element type must not be blank");
        }
        if (elementReference.isBlank()) {
            throw new IllegalArgumentException("element reference must not be blank");
        }
        sentenceIndexes = sentenceIndexes == null
                ? List.of() : List.copyOf(sentenceIndexes);
    }

    public static final String TYPE_FACT = "FACT";
    public static final String TYPE_ENTITY = "ENTITY";
    public static final String TYPE_RELATIONSHIP = "RELATIONSHIP";
    public static final String TYPE_SECTION = "SECTION";
}
