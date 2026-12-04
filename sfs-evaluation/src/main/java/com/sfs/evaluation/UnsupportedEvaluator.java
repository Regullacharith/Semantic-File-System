package com.sfs.evaluation;

import com.sfs.engine.pipeline.ClaimTripleExtractor;
import com.sfs.engine.representation.dna.SemanticDna;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class UnsupportedEvaluator implements Evaluator<UnsupportedScore> {

    private static final Pattern NUMBER = Pattern.compile("\\d+([.,]\\d+)?");
    private static final Pattern DATE = Pattern.compile(
            "(?i)(Q[1-4]\\s+\\d{4}|\\b(19|20)\\d{2}\\b|\\d{4}-\\d{2}-\\d{2})");

    @Override
    public UnsupportedScore evaluate(EvaluationInput input) {
        Objects.requireNonNull(input, "input must not be null");
        SemanticDna dna = input.dna();
        Set<String> dnaSubjects = new LinkedHashSet<>();
        Set<String> dnaObjects = new LinkedHashSet<>();
        Set<String> dnaEdges = new LinkedHashSet<>();
        for (var relationship : dna.relationships()) {
            String subject = normalized(relationship.subject());
            String object = normalized(relationship.object());
            dnaSubjects.add(subject);
            dnaObjects.add(object);
            dnaEdges.add(subject + "|" + normalized(relationship.type()) + "|" + object);
        }
        for (var entity : dna.entities()) {
            dnaSubjects.add(normalized(entity.name()));
            dnaObjects.add(normalized(entity.name()));
            for (String alias : entity.aliases()) {
                dnaSubjects.add(normalized(alias));
                dnaObjects.add(normalized(alias));
            }
        }

        Set<String> knownValues = inventoryOf(dna);
        List<String> inventedValues = new ArrayList<>();
        TreeSet<String> artifactValues = valuesOf(bodyOf(input.artifactText()));
        for (String value : artifactValues) {
            if (!knownValues.contains(value)) {
                inventedValues.add(value);
            }
        }

        List<ClaimTripleExtractor.Claim> claims =
                ClaimTripleExtractor.extract(bodyOf(input.artifactText()));
        List<String> unsupported = new ArrayList<>();
        for (ClaimTripleExtractor.Claim claim : claims) {
            String subject = normalized(claim.subject());
            String object = normalized(claim.object());
            boolean subjectGrounded = dnaSubjects.contains(subject);
            boolean objectGrounded = dnaObjects.contains(object)
                    || containsToken(dnaSubjects, object);
            boolean edgeKnown = dnaEdges.contains(subject + "|"
                    + normalized(claim.predicate()) + "|" + object);
            if (!edgeKnown && (!subjectGrounded || !objectGrounded)) {
                unsupported.add(claim.display());
            }
        }
        return new UnsupportedScore(claims.size(), unsupported.size(),
                unsupported, List.copyOf(inventedValues));
    }

    private static String bodyOf(String artifactText) {
        List<String> kept = new ArrayList<>();
        int rulesSeen = 0;
        for (String line : artifactText.split("\n", -1)) {
            String stripped = line.strip();
            boolean isRule = stripped.matches("=+");
            if (isRule) {
                rulesSeen++;
                continue;
            }
            if (rulesSeen < 3 || rulesSeen >= 4) {
                continue;
            }
            kept.add(line);
        }
        return String.join("\n", kept);
    }

    private static Set<String> inventoryOf(SemanticDna dna) {
        Set<String> known = new TreeSet<>();
        StringBuilder corpus = new StringBuilder(dna.summary()).append('\n');
        for (var fact : dna.facts()) {
            corpus.append(fact.statement()).append('\n');
            if (fact.numericValue() != null) {
                known.add(fact.numericValue());
            }
            if (fact.dateValue() != null) {
                known.add(normalized(fact.dateValue()));
            }
        }
        for (var entity : dna.entities()) {
            corpus.append(entity.name()).append('\n');
        }
        for (var relationship : dna.relationships()) {
            corpus.append(relationship.subject()).append(' ')
                    .append(relationship.object()).append('\n');
        }
        for (var node : dna.structure()) {
            corpus.append(node.heading()).append('\n');
        }
        Matcher date = DATE.matcher(corpus.toString());
        while (date.find()) {
            known.add(normalized(date.group()));
        }
        Matcher number = NUMBER.matcher(corpus.toString());
        while (number.find()) {
            known.add(number.group().replace(',', '.'));
        }
        return known;
    }

    private static TreeSet<String> valuesOf(String text) {
        TreeSet<String> values = new TreeSet<>();
        Matcher date = DATE.matcher(text);
        while (date.find()) {
            values.add(normalized(date.group()));
        }
        Matcher number = NUMBER.matcher(text);
        while (number.find()) {
            values.add(number.group().replace(',', '.'));
        }
        return values;
    }

    private static boolean containsToken(Set<String> grounded, String candidate) {
        for (String known : grounded) {
            if (candidate.contains(known) || known.contains(candidate)) {
                return true;
            }
        }
        return false;
    }

    private static String normalized(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }
}
