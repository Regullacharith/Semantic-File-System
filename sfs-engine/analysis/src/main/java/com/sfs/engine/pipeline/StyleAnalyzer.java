package com.sfs.engine.pipeline;

import com.sfs.engine.core.SemanticContext;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class StyleAnalyzer implements Analyzer {

    private static final Pattern PASSIVE = Pattern.compile(
            "\\b(is|are|was|were|be|been|being)\\s+\\w+(ed|en)\\b");
    private static final Pattern PAST_MARKER = Pattern.compile(
            "\\b(was|were|had|did)\\b|\\w+ed\\b");

    @Override
    public String name() {
        return "style";
    }

    @Override
    public void perform(SemanticContext context, SemanticIntermediateRepresentation ir) {
        int sentenceCount = Math.max(1, ir.sentences().size());
        double averageSentenceWords = (double) ir.tokens().size() / sentenceCount;
        long passive = ir.sentences().stream()
                .filter(sentence -> PASSIVE.matcher(sentence).find())
                .count();
        long presentTense = ir.sentences().stream()
                .filter(sentence -> !PAST_MARKER.matcher(sentence).find())
                .count();
        String documentType = ir.structure().size() >= 2
                ? "structured-document"
                : (ir.structure().size() == 1
                        && !"Body".equals(ir.structure().getFirst().heading())
                        ? "headed-note"
                        : "narrative");
        Set<String> terminology = new LinkedHashSet<>();
        for (var entity : ir.entities()) {
            terminology.add(entity.name());
            if (terminology.size() >= 8) {
                break;
            }
        }
        for (String concept : ir.concepts()) {
            if (terminology.size() >= 8) {
                break;
            }
            terminology.add(concept);
        }
        String register = averageSentenceWords > 18 || terminology.size() >= 5
                ? "formal-technical"
                : (averageSentenceWords < 10 ? "casual" : "neutral");
        ir.setStyleSnapshot(new SemanticIntermediateRepresentation.StyleSnapshot(
                documentType,
                register,
                averageSentenceWords,
                (double) passive / sentenceCount,
                (double) presentTense / sentenceCount,
                List.copyOf(terminology)));
    }
}
