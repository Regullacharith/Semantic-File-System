package com.sfs.engine.pipeline;

import com.sfs.contracts.semantic.SemanticDnaView;
import com.sfs.engine.core.SemanticContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RelationshipAnalyzer implements Analyzer {

    private static final int MAX_RELATIONSHIPS = 6;
    private static final int MAX_OBJECT_WORDS = 6;
    private static final Pattern PATTERN = Pattern.compile(
            "^([A-Z][\\w&.-]*(?:\\s+[A-Z][\\w&.-]*){0,3})\\s+"
                    + "(is|are|was|were|has|have|hosts?|supports?|includes?|contains?|uses?|"
                    + "provides?|precedes|causes?|caused|covers?|stores?|feeds?|replaces?|feeds)\\s+"
                    + "(.+)$");
    private static final Pattern MEASURE = Pattern.compile(
            "(Q[1-4]\\s+\\d{4}|\\b(19|20)\\d{2}\\b|\\d{4}-\\d{2}-\\d{2}|\\d+([.,]\\d+)?\\s*(percent|%))");
    private static final Pattern QUALIFIER = Pattern.compile(
            "(?i)\\b(currently|as of|since|previously|temporarily|still)\\b");

    @Override
    public String name() {
        return "relationships";
    }

    @Override
    public void perform(SemanticContext context, SemanticIntermediateRepresentation ir) {
        List<SemanticDnaView.RelationshipView> relationships = new ArrayList<>();
        for (String sentence : ir.sentences()) {
            Matcher matcher = PATTERN.matcher(sentence.strip());
            if (!matcher.matches()) {
                continue;
            }
            String subject = matcher.group(1).strip();
            String type = matcher.group(2).toLowerCase(java.util.Locale.ROOT);
            String object = objectOf(matcher.group(3));
            if (subject.isEmpty() || object.isEmpty()) {
                continue;
            }
            relationships.add(new SemanticDnaView.RelationshipView(
                    subject, type, object,
                    qualifiersOf(sentence), confidenceOf(ir, sentence, subject, object)));
            if (relationships.size() >= MAX_RELATIONSHIPS) {
                break;
            }
        }
        ir.setRelationships(relationships);
    }

    private static double confidenceOf(SemanticIntermediateRepresentation ir,
                                       String sentence, String subject, String object) {
        double confidence = 0.6;
        boolean subjectKnown = ir.entities().stream()
                .anyMatch(entity -> entity.name().equalsIgnoreCase(subject)
                        || entity.aliases().stream()
                                .anyMatch(alias -> alias.equalsIgnoreCase(subject)));
        boolean objectKnown = ir.entities().stream()
                .anyMatch(entity -> entity.name().equalsIgnoreCase(object)
                        || entity.aliases().stream()
                                .anyMatch(alias -> alias.equalsIgnoreCase(object)));
        if (subjectKnown && objectKnown) {
            confidence += 0.15;
        }
        if (MEASURE.matcher(sentence).find()) {
            confidence += 0.1;
        }
        return Math.min(0.95, confidence);
    }

    private static List<String> qualifiersOf(String sentence) {
        Set<String> found = new LinkedHashSet<>();
        Matcher matcher = QUALIFIER.matcher(sentence);
        while (matcher.find()) {
            found.add(matcher.group().toLowerCase(java.util.Locale.ROOT));
        }
        return List.copyOf(found);
    }

    private static String objectOf(String remainder) {
        String stripped = remainder.strip().replaceAll("[.!?]+$", "");
        String[] words = stripped.split("\\s+");
        StringBuilder object = new StringBuilder();
        for (int i = 0; i < Math.min(words.length, MAX_OBJECT_WORDS); i++) {
            if (!object.isEmpty()) {
                object.append(' ');
            }
            object.append(words[i]);
        }
        return object.toString().strip();
    }
}
