package com.sfs.reconstruction.model;

import com.sfs.reconstruction.model.Decoder;
import com.sfs.reconstruction.model.ModelInput;
import com.sfs.reconstruction.model.ModelOutput;
import com.sfs.reconstruction.model.RealizationEntry;
import com.sfs.reconstruction.model.SFSReconstructionModel;
import com.sfs.reconstruction.model.decode.TemplatedDecoder;
import com.sfs.reconstruction.model.encode.EncodedFact;
import com.sfs.reconstruction.model.encode.SemanticDnaEncoder;
import com.sfs.reconstruction.model.encode.UnifiedRepresentation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class DeterministicBaselineRenderer implements SFSReconstructionModel {

    public static final String MODEL_ID =
            "sfs-reconstruction/deterministic-baseline/0.1";

    private final SemanticDnaEncoder encoder = new SemanticDnaEncoder();
    private final Decoder decoder;

    public DeterministicBaselineRenderer(Decoder decoder) {
        this.decoder = Objects.requireNonNull(decoder, "decoder must not be null");
    }

    public DeterministicBaselineRenderer() {
        this(new TemplatedDecoder());
    }

    @Override
    public String modelId() {
        return MODEL_ID;
    }

    @Override
    public ModelOutput reconstruct(ModelInput input) {
        Objects.requireNonNull(input, "input must not be null");
        UnifiedRepresentation representation = encoder.encode(input);
        String draft = decoder.decode(representation);
        List<RealizationEntry> trace = realizationTrace(representation, draft);
        double confidence = confidenceOf(representation, trace);
        return new ModelOutput(MODEL_ID, draft, List.of(decoder.decoderId()),
                trace, confidence);
    }

    @Override
    public ModelOutput reconstruct(ModelInput input, RepairInstruction instruction) {
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(instruction, "instruction must not be null");
        if (instruction.isEmpty()) {
            return reconstruct(input);
        }
        UnifiedRepresentation representation = encoder.encode(input);
        UnifiedRepresentation repaired = repair(representation, instruction);
        String draft = decoder.decode(repaired);
        List<RealizationEntry> trace = realizationTrace(repaired, draft);
        double confidence = confidenceOf(repaired, trace);
        return new ModelOutput(MODEL_ID, draft,
                List.of(decoder.decoderId(), "repair-pass"), trace, confidence);
    }

    static UnifiedRepresentation repair(UnifiedRepresentation representation,
                                        RepairInstruction instruction) {
        java.util.Set<String> existing = new java.util.HashSet<>();
        for (EncodedFact fact : representation.content().facts()) {
            existing.add(normalized(fact.statement()));
        }
        List<EncodedFact> reinforced = new ArrayList<>(representation.content().facts());
        for (String inclusion : instruction.requiredInclusions()) {
            if (!normalized(inclusion).isEmpty()
                    && existing.stream().noneMatch(value -> value.contains(normalized(inclusion))
                            || normalized(inclusion).contains(value))) {
                reinforced.add(new EncodedFact(inclusion, true, 0.99, true));
                existing.add(normalized(inclusion));
            }
        }
        return new UnifiedRepresentation(
                representation.summary(),
                representation.sections(),
                new com.sfs.reconstruction.model.encode.EncodedContent(
                        reinforced,
                        representation.content().entities(),
                        representation.content().concepts(),
                        representation.content().topics()),
                representation.relationships(),
                representation.protectedReferenceCount());
    }

    private static String normalized(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    static List<RealizationEntry> realizationTrace(UnifiedRepresentation representation,
                                                   String draft) {
        List<String> sentences = sentencesOf(draft);
        List<RealizationEntry> trace = new ArrayList<>();
        List<EncodedFact> facts = representation.content().facts();
        for (int i = 0; i < facts.size(); i++) {
            EncodedFact fact = facts.get(i);
            trace.add(new RealizationEntry(RealizationEntry.TYPE_FACT,
                    "F" + (i + 1) + ": " + fact.statement(),
                    sentenceIndexes(sentences, fact.statement())));
        }
        for (var entity : representation.content().entities()) {
            trace.add(new RealizationEntry(RealizationEntry.TYPE_ENTITY,
                    entity.name(), sentenceIndexes(sentences, entity.name())));
        }
        for (var relationship : representation.relationships()) {
            String clause = relationship.subject() + " " + relationship.type()
                    + " " + relationship.object();
            trace.add(new RealizationEntry(RealizationEntry.TYPE_RELATIONSHIP,
                    clause, sentenceIndexes(sentences, clause)));
        }
        for (var section : representation.sections()) {
            trace.add(new RealizationEntry(RealizationEntry.TYPE_SECTION,
                    section.heading(), sentenceIndexes(sentences, section.heading())));
        }
        return List.copyOf(trace);
    }

    private static double confidenceOf(UnifiedRepresentation representation,
                                       List<RealizationEntry> trace) {
        List<EncodedFact> facts = representation.content().facts();
        long critical = facts.stream().filter(EncodedFact::critical).count();
        if (critical == 0) {
            long realized = trace.stream()
                    .filter(entry -> entry.elementType().equals(RealizationEntry.TYPE_FACT))
                    .filter(entry -> !entry.sentenceIndexes().isEmpty())
                    .count();
            long total = trace.stream()
                    .filter(entry -> entry.elementType().equals(RealizationEntry.TYPE_FACT))
                    .count();
            return total == 0 ? 1.0 : (double) realized / total;
        }
        long criticalRealized = 0;
        int factIndex = 0;
        for (EncodedFact fact : facts) {
            if (fact.critical()
                    && !trace.get(factIndex).sentenceIndexes().isEmpty()) {
                criticalRealized++;
            }
            factIndex++;
        }
        return (double) criticalRealized / critical;
    }

    private static List<Integer> sentenceIndexes(List<String> sentences, String needle) {
        String target = PlanCheckerNormalize.normalize(needle);
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < sentences.size(); i++) {
            if (PlanCheckerNormalize.normalize(sentences.get(i)).contains(target)) {
                indexes.add(i);
            }
        }
        return indexes;
    }

    static List<String> sentencesOf(String draft) {
        return List.of(draft.split("(?<=\\n)|(?<=[.!?])\\s+"));
    }

    private static final class PlanCheckerNormalize {

        private static String normalize(String text) {
            return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
        }
    }
}
