package com.sfs.engine.representation.dna;

import java.util.Objects;

public record EntityAttribute(String key, String value) {

    public EntityAttribute {
        Objects.requireNonNull(key, "attribute key must not be null");
        Objects.requireNonNull(value, "attribute value must not be null");
        if (key.isBlank()) {
            throw new IllegalArgumentException("attribute key must not be blank");
        }
        if (value.isBlank()) {
            throw new IllegalArgumentException("attribute value must not be blank");
        }
    }
}
