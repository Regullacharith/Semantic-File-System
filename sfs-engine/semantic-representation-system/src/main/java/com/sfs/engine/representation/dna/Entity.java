package com.sfs.engine.representation.dna;

import java.util.List;
import java.util.Objects;

public record Entity(String name, String type, int mentions,
                     List<String> aliases, List<EntityAttribute> attributes) {

    public Entity {
        Objects.requireNonNull(name, "entity name must not be null");
        Objects.requireNonNull(type, "entity type must not be null");
        if (name.isBlank()) {
            throw new IllegalArgumentException("entity name must not be blank");
        }
        if (type.isBlank()) {
            throw new IllegalArgumentException("entity type must not be blank");
        }
        if (mentions < 1) {
            throw new IllegalArgumentException("mentions must be at least 1");
        }
        aliases = aliases == null ? List.of() : List.copyOf(aliases);
        attributes = attributes == null ? List.of() : List.copyOf(attributes);
    }

    public Entity(String name, String type, int mentions) {
        this(name, type, mentions, List.of(), List.of());
    }
}
