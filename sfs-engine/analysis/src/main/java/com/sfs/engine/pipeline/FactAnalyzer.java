package com.sfs.engine.pipeline;

import com.sfs.contracts.semantic.SemanticDnaView;
import com.sfs.engine.core.SemanticContext;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FactAnalyzer implements Analyzer {

    private static final int MAX_FACTS = 8;
    private static final int MAX_STATEMENT_LENGTH = 220;
    private static final int MAX_QUALIFIERS = 4;
    private static final int MAX_CONDITION_LENGTH = 120;
    private static final Pattern PERCENT = Pattern.compile("\\d+([.,]\\d+)?\\s*(percent|%)");
    private static final Pattern DATE = Pattern.compile(
            "(Q[1-4]\\s+\\d{4}|\\b(19|20)\\d{2}\\b|\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern SIGNAL_WORDS = Pattern.compile(
            "(?i)(decreas|increas|reduc|improv|schedul|target|deliver|launch|release|complete|adopt|migrat|verify|precedes|hosts|feeds)");
    private static final Pattern NUMBER = Pattern.compile("\\d+([.,]\\d+)?");
    private static final Pattern UNIT = Pattern.compile(
            "(?i)\\s*(percent|%|ms|milliseconds?|seconds?|minutes?|hours?|days?|weeks?|months?|quarters?|years?|gb|mb|kb|tb|users?|items?|documents?|files?|requests?|queries?)");
    private static final Pattern QUALIFIER = Pattern.compile(
            "(?i)\\b(approximately|about|roughly|around|nearly|over|under|at least|at most|up to|less than|more than|only|typically|usually|often|rarely)\\b");
    private static final Pattern NEGATION = Pattern.compile(
            "(?i)\\b(not|never|without|cannot|doesn't|don't|didn't|won't)\\b");
    private static final Pattern CONDITION = Pattern.compile(
            "(?i)\\b(if|when|unless|while|during|after|before)\\b");

    @Override
    public String name() {
        return "facts";
    }

    @Override
    public void perform(SemanticContext context, SemanticIntermediateRepresentation ir) {
        List<SectionAnchor> anchors = sectionAnchors(ir);
        List<SemanticDnaView.FactView> facts = new ArrayList<>();
        int scanFrom = 0;
        for (String sentence : ir.sentences()) {
            int offset = ir.rawText().indexOf(sentence, scanFrom);
            if (offset >= 0) {
                scanFrom = offset + 1;
            }
            int signals = signalsIn(sentence);
            if (signals == 0) {
                continue;
            }
            boolean critical = PERCENT.matcher(sentence).find()
                    || DATE.matcher(sentence).find();
            double confidence = Math.min(0.95, 0.72 + 0.05 * signals);
            String numericValue = numericValueOf(sentence);
            String unit = unitOf(sentence, numericValue);
            String dateValue = dateOf(sentence);
            int sectionIndex = sectionOf(offset, anchors,
                    ir.structure().size());
            facts.add(new SemanticDnaView.FactView(
                    trim(sentence), critical, confidence,
                    qualifiersOf(sentence), NEGATION.matcher(sentence).find(),
                    conditionsOf(sentence), numericValue, unit, dateValue,
                    sectionIndex));
        }
        facts.sort(Comparator.comparing(SemanticDnaView.FactView::critical).reversed()
                .thenComparing(fact -> -fact.confidence()));
        ir.setFacts(facts.size() > MAX_FACTS ? new ArrayList<>(facts.subList(0, MAX_FACTS)) : facts);
    }

    private static List<SectionAnchor> sectionAnchors(
            SemanticIntermediateRepresentation ir) {
        List<SectionAnchor> anchors = new ArrayList<>();
        int searchFrom = 0;
        for (SemanticDnaView.StructureNodeView node : ir.structure()) {
            int offset = ir.rawText().indexOf(node.heading(), searchFrom);
            if (offset >= 0) {
                anchors.add(new SectionAnchor(offset, node.order()));
                searchFrom = offset + node.heading().length();
            }
        }
        return anchors;
    }

    private static int sectionOf(int sentenceOffset, List<SectionAnchor> anchors,
                                 int structureSize) {
        if (structureSize == 1) {
            return 0;
        }
        int best = -1;
        for (SectionAnchor anchor : anchors) {
            if (sentenceOffset >= 0 && anchor.offset() <= sentenceOffset
                    && anchor.order() > best) {
                best = anchor.order();
            }
        }
        return best;
    }

    private static String numericValueOf(String sentence) {
        Matcher date = DATE.matcher(sentence);
        List<int[]> dateSpans = new ArrayList<>();
        while (date.find()) {
            dateSpans.add(new int[]{date.start(), date.end()});
        }
        Matcher number = NUMBER.matcher(sentence);
        while (number.find()) {
            boolean insideDate = dateSpans.stream()
                    .anyMatch(span -> number.start() >= span[0] && number.end() <= span[1]);
            if (!insideDate) {
                return number.group().replace(',', '.');
            }
        }
        return null;
    }

    private static String unitOf(String sentence, String numericValue) {
        if (numericValue == null) {
            return null;
        }
        int at = sentence.indexOf(numericValue.contains(".")
                ? numericValue : numericValue.replace(".", ","));
        if (at < 0) {
            at = sentence.indexOf(numericValue);
        }
        if (at < 0) {
            return null;
        }
        Matcher unit = UNIT.matcher(sentence.substring(at + numericValue.length()));
        if (unit.find() && unit.start() == 0) {
            String value = unit.group().strip();
            return "%".equals(value) ? "%" : value;
        }
        return null;
    }

    private static String dateOf(String sentence) {
        Matcher date = DATE.matcher(sentence);
        return date.find() ? date.group() : null;
    }

    private static List<String> qualifiersOf(String sentence) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = QUALIFIER.matcher(sentence);
        while (matcher.find() && found.size() < MAX_QUALIFIERS) {
            found.add(matcher.group().toLowerCase(java.util.Locale.ROOT));
        }
        return List.copyOf(found);
    }

    private static List<String> conditionsOf(String sentence) {
        Matcher matcher = CONDITION.matcher(sentence);
        if (!matcher.find()) {
            return List.of();
        }
        String clause = sentence.substring(matcher.start()).strip();
        if (clause.endsWith(".")) {
            clause = clause.substring(0, clause.length() - 1);
        }
        if (clause.length() > MAX_CONDITION_LENGTH) {
            clause = clause.substring(0, MAX_CONDITION_LENGTH).strip();
        }
        return List.of(clause);
    }

    private int signalsIn(String sentence) {
        int signals = 0;
        if (PERCENT.matcher(sentence).find()) {
            signals++;
        }
        if (DATE.matcher(sentence).find()) {
            signals++;
        }
        if (SIGNAL_WORDS.matcher(sentence).find()) {
            signals++;
        }
        return signals;
    }

    private static String trim(String sentence) {
        String stripped = sentence.strip();
        if (stripped.length() <= MAX_STATEMENT_LENGTH) {
            return stripped;
        }
        return stripped.substring(0, MAX_STATEMENT_LENGTH - 1).strip() + "…";
    }

    private record SectionAnchor(int offset, int order) {
    }
}
