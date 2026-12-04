package com.sfs.engine.rules;

import com.sfs.engine.representation.dna.DnaCanonical;
import com.sfs.engine.representation.dna.SemanticDna;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class RuleDeriver {

    private static final int MAX_REQUIRED_ENTITIES = 8;
    private static final int MAX_REQUIRED_RELATIONSHIPS = 6;

    public RuleSet derive(SemanticDna dna) {
        Objects.requireNonNull(dna, "dna must not be null");
        List<Rule> rules = new ArrayList<>();
        DocumentRuleTemplates.contentRule(dna).ifPresent(rules::add);
        DocumentRuleTemplates.structureRule(dna).ifPresent(rules::add);
        rules.add(factRule(dna));
        entityRule(dna).ifPresent(rules::add);
        relationshipRule(dna).ifPresent(rules::add);
        DocumentRuleTemplates.orderingRule(dna).ifPresent(rules::add);
        rules.add(DocumentRuleTemplates.validationRule(dna));
        rules.add(prohibitionRule(dna));
        return new RuleSet(
                dna.objectId(),
                dna.dnaVersion(),
                DnaCanonical.integrityHash(dna),
                RuleSetCanonical.RULES_SCHEMA_VERSION,
                rules);
    }

    private static Rule prohibitionRule(SemanticDna dna) {
        java.util.LinkedHashSet<String> corpus = new java.util.LinkedHashSet<>();
        corpus.add(dna.summary());
        for (var fact : dna.facts()) {
            corpus.add(fact.statement());
        }
        for (var entity : dna.entities()) {
            corpus.add(entity.name());
        }
        for (var relationship : dna.relationships()) {
            corpus.add(relationship.subject());
            corpus.add(relationship.type());
            corpus.add(relationship.object());
        }
        for (var node : dna.structure()) {
            corpus.add(node.heading());
        }
        java.util.Set<String> numbers = new java.util.TreeSet<>();
        java.util.Set<String> dates = new java.util.TreeSet<>();
        java.util.regex.Pattern numberPattern =
                java.util.regex.Pattern.compile("\\d+([.,]\\d+)?");
        java.util.regex.Pattern datePattern =
                java.util.regex.Pattern.compile("(?i)(Q[1-4]\\s+\\d{4}|\\b(19|20)\\d{2}\\b|\\d{4}-\\d{2}-\\d{2})");
        for (String text : corpus) {
            java.util.regex.Matcher dateMatcher = datePattern.matcher(text);
            while (dateMatcher.find()) {
                dates.add(dateMatcher.group());
            }
            java.util.regex.Matcher numberMatcher = numberPattern.matcher(text);
            while (numberMatcher.find()) {
                String value = numberMatcher.group().replace(',', '.');
                if (value.matches("(19|20)\\d{2}")) {
                    dates.add(value);
                    numbers.add(value);
                } else {
                    numbers.add(value);
                }
            }
        }
        for (var fact : dna.facts()) {
            if (fact.numericValue() != null) {
                numbers.add(fact.numericValue());
            }
            if (fact.dateValue() != null) {
                dates.add(fact.dateValue());
            }
        }
        ForbiddenContentConstraint constraint = new ForbiddenContentConstraint(
                true, true, List.copyOf(numbers), List.copyOf(dates));
        return new Rule(
                "no-unsupported-content",
                RuleType.PROHIBITION,
                RulePriority.CRITICAL,
                "The reconstruction must not introduce numeric values or dates that are"
                        + " absent from the semantic record.",
                List.of(constraint));
    }

    private static Rule factRule(SemanticDna dna) {
        List<Constraint> constraints = dna.facts().stream()
                .filter(com.sfs.engine.representation.dna.Fact::critical)
                .map(fact -> (Constraint) new RequiredFactConstraint(
                        fact.statement(), true))
                .toList();
        if (constraints.isEmpty()) {
            constraints = List.of((Constraint) new RequiredFactConstraint(
                    dna.facts().isEmpty()
                            ? dna.summary()
                            : dna.facts().getFirst().statement(),
                    true));
        }
        return new Rule(
                "required-facts",
                RuleType.FACT,
                RulePriority.CRITICAL,
                "Critical facts must survive reconstruction.",
                constraints);
    }

    private static Optional<Rule> entityRule(SemanticDna dna) {
        List<Constraint> constraints = dna.entities().stream()
                .filter(entity -> entity.mentions() >= 2)
                .limit(MAX_REQUIRED_ENTITIES)
                .map(entity -> (Constraint) new RequiredEntityConstraint(
                        entity.name(), entity.mentions()))
                .toList();
        if (constraints.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Rule(
                "required-entities",
                RuleType.ENTITY,
                RulePriority.HIGH,
                "Recurring entities must appear the recorded number of times.",
                constraints));
    }

    private static Optional<Rule> relationshipRule(SemanticDna dna) {
        List<Constraint> constraints = dna.relationships().stream()
                .limit(MAX_REQUIRED_RELATIONSHIPS)
                .map(relationship -> (Constraint) new RelationshipConstraint(
                        relationship.subject(), relationship.type(),
                        relationship.object(), true))
                .toList();
        if (constraints.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Rule(
                "required-relationships",
                RuleType.RELATIONSHIP,
                RulePriority.NORMAL,
                "Recorded relationships must remain expressible in the reconstruction.",
                constraints));
    }
}
