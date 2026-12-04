package com.sfs.engine.representation.dna;

import java.util.List;
import java.util.Objects;

public record StyleProfile(
        String documentType,
        String register,
        double averageSentenceWords,
        double passiveVoiceRatio,
        double presentTenseRatio,
        List<String> terminology) {

    public StyleProfile {
        Objects.requireNonNull(documentType, "document type must not be null");
        Objects.requireNonNull(register, "register must not be null");
        if (documentType.isBlank()) {
            throw new IllegalArgumentException("document type must not be blank");
        }
        if (register.isBlank()) {
            throw new IllegalArgumentException("register must not be blank");
        }
        if (averageSentenceWords < 0) {
            throw new IllegalArgumentException("average sentence words must not be negative");
        }
        if (passiveVoiceRatio < 0.0 || passiveVoiceRatio > 1.0) {
            throw new IllegalArgumentException("passive voice ratio must be between 0.0 and 1.0");
        }
        if (presentTenseRatio < 0.0 || presentTenseRatio > 1.0) {
            throw new IllegalArgumentException("present tense ratio must be between 0.0 and 1.0");
        }
        terminology = terminology == null ? List.of() : List.copyOf(terminology);
    }

    public static StyleProfile neutral(String documentType, double averageSentenceWords) {
        return new StyleProfile(documentType, "neutral", averageSentenceWords,
                0.0, 0.0, List.of());
    }
}
