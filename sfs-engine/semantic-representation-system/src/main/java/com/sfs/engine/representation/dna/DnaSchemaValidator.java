package com.sfs.engine.representation.dna;

import java.util.ArrayList;
import java.util.List;

public final class DnaSchemaValidator {

    public static final String CURRENT_SCHEMA_VERSION = "sfs-dna/0.3";

    public List<String> validate(SemanticDna dna) {
        List<String> issues = new ArrayList<>();
        if (!CURRENT_SCHEMA_VERSION.equals(dna.schemaVersion())) {
            issues.add("schema version must be " + CURRENT_SCHEMA_VERSION
                    + " but was " + dna.schemaVersion());
        }
        if (dna.summary() == null || dna.summary().isBlank()) {
            issues.add("summary is required");
        }
        if (dna.embedding() == null) {
            issues.add("embedding reference is required");
        }
        if (dna.structure().isEmpty()) {
            issues.add("structure is required");
        }
        if (dna.fidelity() == null) {
            issues.add("fidelity profile is required");
        }
        if (dna.behaviour() == null) {
            issues.add("behaviour profile is required");
        }
        if (dna.styleProfile() == null) {
            issues.add("style profile is required");
        }
        if (dna.security() == null) {
            issues.add("security profile is required");
        }
        if (dna.reconstructionHints() == null) {
            issues.add("reconstruction hints are required");
        }
        boolean declaredProtected = dna.security() != null
                && dna.security().containsProtectedReferences();
        if (!dna.security().protectedReferences().isEmpty() && !declaredProtected) {
            issues.add("security profile flag is inconsistent with its references");
        }
        for (Fact fact : dna.facts()) {
            if (fact.confidence() < 0.0 || fact.confidence() > 1.0) {
                issues.add("fact confidence out of range");
                break;
            }
            if (fact.sectionIndex() >= dna.structure().size()) {
                issues.add("fact section index is outside the structure");
                break;
            }
        }
        for (Relationship relationship : dna.relationships()) {
            if (relationship.confidence() < 0.0 || relationship.confidence() > 1.0) {
                issues.add("relationship confidence out of range");
                break;
            }
        }
        for (int i = 0; i < dna.structure().size(); i++) {
            if (dna.structure().get(i).order() != i) {
                issues.add("structure order must be contiguous from zero");
                break;
            }
        }
        for (StructureNode node : dna.structure()) {
            boolean validParent = node.parentOrder() == null
                    || node.parentOrder() < node.order();
            if (!validParent) {
                issues.add("structure parent order must precede the node order");
                break;
            }
            boolean validCoverage = node.factIndexes().stream()
                    .allMatch(index -> index >= 0 && index < dna.facts().size());
            if (!validCoverage) {
                issues.add("structure coverage references unknown facts");
                break;
            }
        }
        if (dna.reconstructionHints() != null) {
            boolean validPriority = dna.reconstructionHints().priorityOrder().stream()
                    .allMatch(index -> index >= 0 && index < dna.facts().size());
            if (!validPriority) {
                issues.add("reconstruction hints reference unknown facts");
            }
        }
        return issues;
    }

    public boolean isValid(SemanticDna dna) {
        return validate(dna).isEmpty();
    }
}
