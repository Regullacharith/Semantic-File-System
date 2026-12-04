package com.sfs.engine.pipeline;

import com.sfs.contracts.semantic.ProtectedReferenceView;
import com.sfs.contracts.semantic.SemanticDnaView;
import com.sfs.engine.representation.dna.DnaSchemaValidator;
import com.sfs.engine.representation.dna.EmbeddingRef;
import com.sfs.engine.representation.dna.Fact;
import com.sfs.engine.representation.dna.SemanticDna;
import com.sfs.engine.representation.dna.SemanticDnaBuilder;
import com.sfs.engine.representation.dna.StructureNode;
import com.sfs.engine.core.SemanticContext;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DnaBuilderAnalyzer implements Analyzer {

    public static final String SCHEMA_VERSION = "sfs-dna/0.3";

    private final DnaSchemaValidator validator = new DnaSchemaValidator();

    @Override
    public String name() {
        return "dna-builder";
    }

    @Override
    public void perform(SemanticContext context, SemanticIntermediateRepresentation ir) {
        double[] vector = ir.embedding();
        EmbeddingRef embedding = vector.length == 0
                ? EmbeddingRef.absent()
                : new EmbeddingRef("feature-hashing/0.1", vector.length,
                        Arrays.stream(vector).boxed().toList());

        List<ProtectedReferenceView> sourceReferences = ir.protectedReferences();
        List<com.sfs.engine.representation.dna.ProtectedReference> references = new ArrayList<>();
        for (ProtectedReferenceView source : sourceReferences) {
            references.add(new com.sfs.engine.representation.dna.ProtectedReference(
                    source.referenceId(),
                    source.sensitiveType().name(),
                    source.semanticRole(),
                    source.location()));
        }

        int sentenceCount = Math.max(1, ir.sentences().size());
        double averageSentenceWords = (double) ir.tokens().size() / sentenceCount;

        SemanticDna dna = SemanticDnaBuilder
                .forIdentity(new com.sfs.engine.representation.dna.DnaIdentity(
                        context.objectId(),
                        SCHEMA_VERSION,
                        context.dnaVersion(),
                        context.engineVersion(),
                        context.submittedAt()))
                .summary(ir.summary())
                .concepts(ir.concepts())
                .topics(ir.topics())
                .entities(ir.entities().stream()
                        .map(entity -> new com.sfs.engine.representation.dna.Entity(
                                entity.name(), entity.type(), entity.mentions(),
                                entity.aliases(),
                                entity.attributes().stream()
                                        .map(attribute -> new com.sfs.engine.representation.dna.EntityAttribute(
                                                attribute.key(), attribute.value()))
                                        .toList()))
                        .toList())
                .facts(ir.facts().stream()
                        .map(fact -> new Fact(
                                fact.statement(), fact.critical(), fact.confidence(),
                                fact.qualifiers(), fact.negated(), fact.conditions(),
                                fact.numericValue(), fact.unit(), fact.dateValue(),
                                fact.sectionIndex()))
                        .toList())
                .relationships(ir.relationships().stream()
                        .map(relationship -> new com.sfs.engine.representation.dna.Relationship(
                                relationship.subject(), relationship.type(),
                                relationship.object(), relationship.qualifiers(),
                                relationship.confidence()))
                        .toList())
                .structure(withCoverage(ir))
                .embedding(embedding)
                .protectedReferences(references)
                .averageSentenceWords(averageSentenceWords)
                .styleProfile(styleProfile(ir))
                .reconstructionHints(hints(ir))
                .fidelity(new com.sfs.engine.representation.dna.FidelityProfile(
                        extractionConfidence(ir),
                        structuralCompleteness(ir),
                        context.engineVersion()))
                .build();

        List<String> issues = validator.validate(dna);
        if (!issues.isEmpty()) {
            throw new IllegalStateException(
                    "built DNA is not schema-valid: " + String.join("; ", issues));
        }
        ir.setDnaDraft(dna);
    }

    static double extractionConfidence(SemanticIntermediateRepresentation ir) {
        double confidence = 0.55
                + 0.03 * Math.min(ir.facts().size(), 8)
                + 0.02 * Math.min(ir.entities().size(), 8);
        return Math.min(0.95, confidence);
    }

    private static List<StructureNode> withCoverage(SemanticIntermediateRepresentation ir) {
        List<List<Integer>> coverage = new ArrayList<>();
        for (int i = 0; i < ir.structure().size(); i++) {
            coverage.add(new ArrayList<>());
        }
        for (int i = 0; i < ir.facts().size(); i++) {
            int section = ir.facts().get(i).sectionIndex();
            if (section >= 0 && section < coverage.size()) {
                coverage.get(section).add(i);
            }
        }
        List<StructureNode> nodes = new ArrayList<>();
        for (int i = 0; i < ir.structure().size(); i++) {
            SemanticDnaView.StructureNodeView node = ir.structure().get(i);
            nodes.add(new StructureNode(
                    node.heading(), node.level(), node.order(),
                    node.parentOrder(), node.purpose(),
                    List.copyOf(coverage.get(i))));
        }
        return nodes;
    }

    private static com.sfs.engine.representation.dna.StyleProfile styleProfile(
            SemanticIntermediateRepresentation ir) {
        SemanticIntermediateRepresentation.StyleSnapshot snapshot = ir.styleSnapshot();
        return new com.sfs.engine.representation.dna.StyleProfile(
                snapshot.documentType(),
                snapshot.register(),
                snapshot.averageSentenceWords(),
                snapshot.passiveVoiceRatio(),
                snapshot.presentTenseRatio(),
                snapshot.terminology());
    }

    private static com.sfs.engine.representation.dna.ReconstructionHints hints(
            SemanticIntermediateRepresentation ir) {
        List<Integer> priorityOrder = new ArrayList<>();
        for (int i = 0; i < ir.facts().size(); i++) {
            priorityOrder.add(i);
        }
        priorityOrder.sort((a, b) -> {
            SemanticDnaView.FactView first = ir.facts().get(a);
            SemanticDnaView.FactView second = ir.facts().get(b);
            if (first.critical() != second.critical()) {
                return first.critical() ? -1 : 1;
            }
            int byConfidence = Double.compare(second.confidence(), first.confidence());
            return byConfidence != 0 ? byConfidence : Integer.compare(a, b);
        });
        Map<Integer, List<Integer>> bySection = new LinkedHashMap<>();
        for (int index : priorityOrder) {
            int section = ir.facts().get(index).sectionIndex();
            if (section >= 0) {
                bySection.computeIfAbsent(section, ignored -> new ArrayList<>())
                        .add(index);
            }
        }
        return new com.sfs.engine.representation.dna.ReconstructionHints(
                List.copyOf(bySection.values()), priorityOrder);
    }

    static double structuralCompleteness(SemanticIntermediateRepresentation ir) {
        double completeness = 0.4 + 0.12 * Math.min(ir.structure().size(), 4);
        return Math.min(0.95, completeness);
    }
}
