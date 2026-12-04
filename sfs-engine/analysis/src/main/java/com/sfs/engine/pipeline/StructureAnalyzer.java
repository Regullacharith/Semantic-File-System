package com.sfs.engine.pipeline;

import com.sfs.adapters.text.StructuralParser;
import com.sfs.contracts.semantic.SemanticDnaView;
import com.sfs.engine.core.SemanticContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public final class StructureAnalyzer implements Analyzer {

    private final StructuralParser structuralParser = new StructuralParser();

    @Override
    public String name() {
        return "structure";
    }

    @Override
    public void perform(SemanticContext context, SemanticIntermediateRepresentation ir) {
        if (!ir.structure().isEmpty()) {
            return;
        }
        List<SemanticDnaView.StructureNodeView> parsed = structuralParser.parse(ir.rawText());
        List<SemanticDnaView.StructureNodeView> enriched = new ArrayList<>();
        Deque<SemanticDnaView.StructureNodeView> stack = new ArrayDeque<>();
        for (SemanticDnaView.StructureNodeView node : parsed) {
            while (!stack.isEmpty() && stack.peek().level() >= node.level()) {
                stack.pop();
            }
            Integer parent = stack.isEmpty() ? null : stack.peek().order();
            enriched.add(new SemanticDnaView.StructureNodeView(
                    node.heading(), node.level(), node.order(),
                    parent, purposeOf(node.heading()), List.of()));
            stack.push(enriched.getLast());
        }
        ir.setStructure(enriched);
    }

    static String purposeOf(String heading) {
        String lower = heading.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("introduction") || lower.contains("overview")) {
            return "introduce the document";
        }
        if (lower.contains("background") || lower.contains("context")) {
            return "give background";
        }
        if (lower.contains("architecture") || lower.contains("design")
                || lower.contains("structure")) {
            return "describe structure and design";
        }
        if (lower.contains("approach") || lower.contains("method")) {
            return "describe the method";
        }
        if (lower.contains("result") || lower.contains("evaluation")
                || lower.contains("finding")) {
            return "report findings";
        }
        if (lower.contains("conclusion") || lower.contains("summary")) {
            return "conclude and summarize";
        }
        if (lower.contains("agenda") || lower.contains("minutes")) {
            return "record agenda items";
        }
        if (lower.contains("note")) {
            return "capture notes";
        }
        return "present content";
    }
}
