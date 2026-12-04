package com.sfs.reconstruction.model;

import java.util.List;
import java.util.Objects;

public record ModelOutput(String modelId, String draftText, List<String> notes,
                          List<RealizationEntry> realizationTrace,
                          double modelConfidence) {

    public ModelOutput {
        Objects.requireNonNull(modelId, "modelId must not be null");
        Objects.requireNonNull(draftText, "draftText must not be null");
        Objects.requireNonNull(notes, "notes must not be null");
        if (modelId.isBlank()) {
            throw new IllegalArgumentException("modelId must not be blank");
        }
        if (modelConfidence < 0.0 || modelConfidence > 1.0) {
            throw new IllegalArgumentException(
                    "modelConfidence must be between 0.0 and 1.0");
        }
        notes = List.copyOf(notes);
        realizationTrace = realizationTrace == null
                ? List.of() : List.copyOf(realizationTrace);
    }

    public ModelOutput(String modelId, String draftText, List<String> notes) {
        this(modelId, draftText, notes, List.of(), 0.5);
    }
}
