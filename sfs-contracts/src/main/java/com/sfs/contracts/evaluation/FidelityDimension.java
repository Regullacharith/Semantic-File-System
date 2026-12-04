package com.sfs.contracts.evaluation;

public enum FidelityDimension {

    SEMANTIC("Semantic similarity",
            "How closely the reconstructed meaning matches the original.",
            false),

    STRUCTURAL("Structural similarity",
            "How closely hierarchy, section order and organisation are preserved.",
            false),

    FACTUAL("Factual / content fidelity",
            "Whether claims, numbers, dates and quantities are preserved.",
            true),

    ENTITY("Entity preservation",
            "Whether named entities are preserved without substitution.",
            true),

    RELATIONSHIP("Relationship preservation",
            "Whether relationships are preserved with their direction intact.",
            true),

    COMPLETENESS("Completeness",
            "How much of the required semantic information survived.",
            false),

    UNSUPPORTED("Unsupported content",
            "Whether the reconstruction introduces claims or values the record does not ground.",
            true);

    private final String label;
    private final String description;
    private final boolean correctnessCritical;

    FidelityDimension(String label, String description, boolean correctnessCritical) {
        this.label = label;
        this.description = description;
        this.correctnessCritical = correctnessCritical;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public boolean isCorrectnessCritical() {
        return correctnessCritical;
    }
}
