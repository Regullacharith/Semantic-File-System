package com.sfs.engine.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class PlanChecker {

    public PlanCompliance check(ReconstructionPlan plan, String candidateText) {
        Objects.requireNonNull(plan, "plan must not be null");
        Objects.requireNonNull(candidateText, "candidateText must not be null");
        String candidate = normalize(candidateText);
        List<String> violations = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        for (RequiredFact fact : plan.requiredFacts()) {
            if (!candidate.contains(normalize(fact.statement()))) {
                violations.add("required fact missing: " + fact.statement());
            }
        }
        for (RequiredEntity entity : plan.requiredEntities()) {
            long mentions = countOccurrences(candidate, normalize(entity.name()));
            if (mentions < entity.minMentions()) {
                violations.add("required entity '" + entity.name() + "' appears " + mentions
                        + " time(s) but at least " + entity.minMentions()
                        + " are required");
            }
        }
        for (com.sfs.engine.representation.dna.Relationship relationship : plan.requiredRelationships()) {
            boolean subjectPresent =
                    candidate.contains(normalize(relationship.subject()));
            boolean objectPresent =
                    candidate.contains(normalize(relationship.object()));
            if (!subjectPresent || !objectPresent) {
                violations.add("required relationship '"
                        + relationship.subject() + " " + relationship.type() + " "
                        + relationship.object() + "' is not expressible in the candidate");
            }
        }
        checkSectionOrder(plan, candidate, violations);
        checkContent(plan, candidate, violations);
        checkProhibitions(plan, candidate, violations);
        return new PlanCompliance(violations, warnings);
    }

    private static final java.util.regex.Pattern NUMBER = java.util.regex.Pattern.compile("\\d+([.,]\\d+)?");
    private static final java.util.regex.Pattern DATE = java.util.regex.Pattern.compile(
            "(Q[1-4]\\s+\\d{4}|\\b(19|20)\\d{2}\\b|\\d{4}-\\d{2}-\\d{2})");

    private void checkProhibitions(ReconstructionPlan plan, String candidate,
                                   List<String> violations) {
        ReconstructionPlan.ValidationContract validation = plan.validation();
        if (validation.forbidNewDates()) {
            java.util.Set<String> known = normalizedValues(validation.knownDates());
            java.util.Set<String> unsupported = new java.util.TreeSet<>();
            java.util.regex.Matcher matcher = DATE.matcher(candidate);
            while (matcher.find()) {
                String value = normalize(matcher.group());
                if (!known.contains(value)) {
                    unsupported.add(value);
                }
            }
            if (!unsupported.isEmpty()) {
                violations.add("the draft introduces date(s) absent from the semantic "
                        + "record: " + String.join(", ", unsupported));
            }
        }
        if (validation.forbidNewNumericValues()) {
            java.util.Set<String> known = normalizedValues(validation.knownNumericValues());
            java.util.List<int[]> dateSpans = new ArrayList<>();
            java.util.regex.Matcher dateMatcher = DATE.matcher(candidate);
            while (dateMatcher.find()) {
                dateSpans.add(new int[]{dateMatcher.start(), dateMatcher.end()});
            }
            java.util.Set<String> unsupported = new java.util.TreeSet<>();
            java.util.regex.Matcher matcher = NUMBER.matcher(candidate);
            while (matcher.find()) {
                boolean insideDate = dateSpans.stream()
                        .anyMatch(span -> matcher.start() >= span[0]
                                && matcher.end() <= span[1]);
                if (insideDate) {
                    continue;
                }
                String value = normalize(matcher.group()).replace(',', '.');
                if (value.matches("(19|20)\\d{2}")) {
                    continue;
                }
                if (!known.contains(value)) {
                    unsupported.add(value);
                }
            }
            if (!unsupported.isEmpty()) {
                violations.add("the draft introduces numeric value(s) absent from the "
                        + "semantic record: " + String.join(", ", unsupported));
            }
        }
    }

    private static java.util.Set<String> normalizedValues(List<String> values) {
        java.util.Set<String> normalized = new java.util.HashSet<>();
        for (String value : values) {
            normalized.add(normalize(value).replace(',', '.'));
        }
        return normalized;
    }

    private void checkSectionOrder(ReconstructionPlan plan, String candidate,
                                   List<String> violations) {
        if (plan.sectionOrder().size() < 2) {
            return;
        }
        int cursor = -1;
        for (String heading : plan.sectionOrder()) {
            int index = candidate.indexOf(normalize(heading));
            if (index < 0) {
                violations.add("required heading missing: " + heading);
                return;
            }
            if (index < cursor) {
                violations.add("section order broken at heading: " + heading);
                return;
            }
            cursor = index;
        }
    }

    private void checkContent(ReconstructionPlan plan, String candidate,
                              List<String> violations) {
        ReconstructionPlan.ContentContract content = plan.content();
        if (content.preserveSummaryVerbatim() && !content.summary().isBlank()) {
            if (!candidate.contains(normalize(content.summary()))) {
                violations.add("the summary is not preserved verbatim");
            }
        }
    }
    
    public static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
    }

    private static long countOccurrences(String text, String needle) {
        long count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }
}
