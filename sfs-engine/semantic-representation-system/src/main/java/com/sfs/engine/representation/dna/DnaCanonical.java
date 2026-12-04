package com.sfs.engine.representation.dna;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DnaCanonical {

    private DnaCanonical() {
    }

    public static String serialize(SemanticDna dna) {
        return Json.write(toTree(dna));
    }

    public static SemanticDna deserialize(String canonicalJson) {
        Object tree = Json.parse(canonicalJson);
        String schemaVersion = Json.string(field(tree, "schemaVersion"));
        if (DnaSchemaValidator.CURRENT_SCHEMA_VERSION.equals(schemaVersion)) {
            return fromTree(tree);
        }
        throw new IllegalArgumentException(
                "unsupported DNA schema version " + schemaVersion
                        + "; use the migrator for older versions");
    }

    public static String integrityHash(SemanticDna dna) {
        return com.sfs.core.identity.Digests.sha256Hex(serialize(dna));
    }

    static Map<String, Object> toTree(SemanticDna dna) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", dna.schemaVersion());
        root.put("objectId", dna.objectId());
        root.put("dnaVersion", (double) dna.dnaVersion());
        root.put("engineVersion", dna.identity().engineVersion());
        root.put("generatedAt", dna.identity().generatedAt().toString());
        root.put("summary", dna.summary());
        root.put("concepts", dna.concepts().stream().map(Concept::name).toList());
        root.put("topics", dna.topics().stream().map(Topic::name).toList());
        root.put("entities", dna.entities().stream()
                .map(entity -> orderedMap(
                        "name", entity.name(),
                        "type", entity.type(),
                        "mentions", (double) entity.mentions(),
                        "aliases", entity.aliases(),
                        "attributes", entity.attributes().stream()
                                .map(attribute -> orderedMap(
                                        "key", attribute.key(),
                                        "value", attribute.value()))
                                .toList()))
                .toList());
        root.put("facts", dna.facts().stream()
                .map(fact -> orderedMap(
                        "statement", fact.statement(),
                        "critical", fact.critical(),
                        "confidence", fact.confidence(),
                        "qualifiers", fact.qualifiers(),
                        "negated", fact.negated(),
                        "conditions", fact.conditions(),
                        "numericValue", fact.numericValue() == null
                                ? "" : fact.numericValue(),
                        "unit", fact.unit() == null ? "" : fact.unit(),
                        "dateValue", fact.dateValue() == null ? "" : fact.dateValue(),
                        "sectionIndex", (double) fact.sectionIndex()))
                .toList());
        root.put("relationships", dna.relationships().stream()
                .map(relationship -> orderedMap(
                        "subject", relationship.subject(),
                        "type", relationship.type(),
                        "object", relationship.object(),
                        "qualifiers", relationship.qualifiers(),
                        "confidence", relationship.confidence()))
                .toList());
        root.put("structure", dna.structure().stream()
                .map(node -> orderedMap(
                        "heading", node.heading(),
                        "level", (double) node.level(),
                        "order", (double) node.order(),
                        "parentOrder", node.parentOrder() == null
                                ? -1.0 : (double) node.parentOrder(),
                        "purpose", node.purpose(),
                        "factIndexes", node.factIndexes().stream()
                                .map(index -> (double) index)
                                .toList()))
                .toList());
        Map<String, Object> embedding = new LinkedHashMap<>();
        embedding.put("algorithm", dna.embedding().algorithm());
        embedding.put("dimensions", (double) dna.embedding().dimensions());
        embedding.put("vector", dna.embedding().vector());
        root.put("embedding", embedding);
        Map<String, Object> behaviour = new LinkedHashMap<>();
        behaviour.put("documentType", dna.behaviour().documentType());
        behaviour.put("structured", dna.behaviour().structured());
        behaviour.put("averageSentenceWords", dna.behaviour().averageSentenceWords());
        behaviour.put("guidance", dna.behaviour().guidance());
        root.put("behaviour", behaviour);
        Map<String, Object> style = new LinkedHashMap<>();
        style.put("documentType", dna.styleProfile().documentType());
        style.put("register", dna.styleProfile().register());
        style.put("averageSentenceWords", dna.styleProfile().averageSentenceWords());
        style.put("passiveVoiceRatio", dna.styleProfile().passiveVoiceRatio());
        style.put("presentTenseRatio", dna.styleProfile().presentTenseRatio());
        style.put("terminology", dna.styleProfile().terminology());
        root.put("style", style);
        root.put("reconstructionRules", dna.reconstructionRules().stream()
                .map(rule -> orderedMap(
                        "ruleId", rule.ruleId(),
                        "ruleType", rule.ruleType(),
                        "version", rule.version()))
                .toList());
        Map<String, Object> fidelity = new LinkedHashMap<>();
        fidelity.put("extractionConfidence", dna.fidelity().extractionConfidence());
        fidelity.put("structuralCompleteness", dna.fidelity().structuralCompleteness());
        fidelity.put("analyzerVersion", dna.fidelity().analyzerVersion());
        root.put("fidelity", fidelity);
        Map<String, Object> security = new LinkedHashMap<>();
        security.put("handlingPolicy", dna.security().handlingPolicy());
        security.put("protectedReferences", dna.security().protectedReferences().stream()
                .map(reference -> orderedMap(
                        "referenceId", reference.referenceId(),
                        "sensitiveType", reference.sensitiveType(),
                        "semanticRole", reference.semanticRole(),
                        "location", reference.location()))
                .toList());
        root.put("security", security);
        Map<String, Object> hints = new LinkedHashMap<>();
        hints.put("sectionGroups", dna.reconstructionHints().sectionGroups().stream()
                .map(group -> group.stream().map(index -> (double) index).toList())
                .toList());
        hints.put("priorityOrder", dna.reconstructionHints().priorityOrder().stream()
                .map(index -> (double) index)
                .toList());
        root.put("reconstructionHints", hints);
        return root;
    }

    static SemanticDna fromTree(Object tree) {
        Map<String, Object> root = Json.object(tree);
        DnaIdentity identity = new DnaIdentity(
                Json.string(field(root, "objectId")),
                Json.string(field(root, "schemaVersion")),
                (int) Json.number(field(root, "dnaVersion")),
                Json.string(field(root, "engineVersion")),
                java.time.Instant.parse(Json.string(field(root, "generatedAt"))));
        Map<String, Object> embedding = Json.object(field(root, "embedding"));
        EmbeddingRef embeddingRef = new EmbeddingRef(
                Json.string(field(embedding, "algorithm")),
                (int) Json.number(field(embedding, "dimensions")),
                Json.array(field(embedding, "vector")).stream()
                        .map(Json::number)
                        .toList());
        Map<String, Object> behaviour = Json.object(field(root, "behaviour"));
        BehaviourProfile behaviourProfile = new BehaviourProfile(
                Json.string(field(behaviour, "documentType")),
                Json.bool(field(behaviour, "structured")),
                Json.number(field(behaviour, "averageSentenceWords")),
                Json.array(field(behaviour, "guidance")).stream()
                        .map(Json::string)
                        .toList());
        Map<String, Object> fidelity = Json.object(field(root, "fidelity"));
        FidelityProfile fidelityProfile = new FidelityProfile(
                Json.number(field(fidelity, "extractionConfidence")),
                Json.number(field(fidelity, "structuralCompleteness")),
                Json.string(field(fidelity, "analyzerVersion")));
        Map<String, Object> security = Json.object(field(root, "security"));
        SecurityProfile securityProfile = new SecurityProfile(
                Json.string(field(security, "handlingPolicy")),
                Json.array(field(security, "protectedReferences")).stream()
                        .map(reference -> {
                            Map<String, Object> ref = Json.object(reference);
                            return new ProtectedReference(
                                    Json.string(field(ref, "referenceId")),
                                    Json.string(field(ref, "sensitiveType")),
                                    Json.string(field(ref, "semanticRole")),
                                    Json.string(field(ref, "location")));
                        })
                        .toList());
        return new SemanticDna(
                identity,
                Json.string(field(root, "summary")),
                Json.array(field(root, "concepts")).stream()
                        .map(Json::string).map(Concept::new).toList(),
                Json.array(field(root, "topics")).stream()
                        .map(Json::string).map(Topic::new).toList(),
                Json.array(field(root, "entities")).stream()
                        .map(item -> {
                            Map<String, Object> entity = Json.object(item);
                            return new Entity(
                                    Json.string(field(entity, "name")),
                                    Json.string(field(entity, "type")),
                                    (int) Json.number(field(entity, "mentions")),
                                    optionalStrings(entity, "aliases"),
                                    optionalArray(entity, "attributes").stream()
                                            .map(a -> {
                                                Map<String, Object> attribute =
                                                        Json.object(a);
                                                return new EntityAttribute(
                                                        Json.string(field(attribute, "key")),
                                                        Json.string(field(attribute, "value")));
                                            })
                                            .toList());
                        })
                        .toList(),
                Json.array(field(root, "facts")).stream()
                        .map(item -> {
                            Map<String, Object> fact = Json.object(item);
                            return new Fact(
                                    Json.string(field(fact, "statement")),
                                    Json.bool(field(fact, "critical")),
                                    Json.number(field(fact, "confidence")),
                                    optionalStrings(fact, "qualifiers"),
                                    fact.containsKey("negated")
                                            && Json.bool(fact.get("negated")),
                                    optionalStrings(fact, "conditions"),
                                    optionalString(fact, "numericValue"),
                                    optionalString(fact, "unit"),
                                    optionalString(fact, "dateValue"),
                                    fact.containsKey("sectionIndex")
                                            ? (int) Json.number(fact.get("sectionIndex"))
                                            : -1);
                        })
                        .toList(),
                Json.array(field(root, "relationships")).stream()
                        .map(item -> {
                            Map<String, Object> rel = Json.object(item);
                            return new Relationship(
                                    Json.string(field(rel, "subject")),
                                    Json.string(field(rel, "type")),
                                    Json.string(field(rel, "object")),
                                    optionalStrings(rel, "qualifiers"),
                                    rel.containsKey("confidence")
                                            ? Json.number(rel.get("confidence"))
                                            : 0.5);
                        })
                        .toList(),
                Json.array(field(root, "structure")).stream()
                        .map(item -> {
                            Map<String, Object> node = Json.object(item);
                            double parent = node.containsKey("parentOrder")
                                    ? Json.number(node.get("parentOrder")) : -1.0;
                            return new StructureNode(
                                    Json.string(field(node, "heading")),
                                    (int) Json.number(field(node, "level")),
                                    (int) Json.number(field(node, "order")),
                                    parent < 0 ? null : (int) parent,
                                    node.containsKey("purpose")
                                            ? Json.string(node.get("purpose"))
                                            : "present content",
                                    optionalArray(node, "factIndexes").stream()
                                            .map(Json::number)
                                            .map(Double::intValue)
                                            .toList());
                        })
                        .toList(),
                embeddingRef,
                behaviourProfile,
                styleProfileFrom(root),
                Json.array(field(root, "reconstructionRules")).stream()
                        .map(item -> {
                            Map<String, Object> rule = Json.object(item);
                            return new ReconstructionRuleRef(
                                    Json.string(field(rule, "ruleId")),
                                    Json.string(field(rule, "ruleType")),
                                    Json.string(field(rule, "version")));
                        })
                        .toList(),
                fidelityProfile,
                securityProfile,
                hintsFrom(root));
    }

    private static StyleProfile styleProfileFrom(Object tree) {
        Map<String, Object> root = Json.object(tree);
        if (!root.containsKey("style")) {
            return StyleProfile.neutral("narrative", 0);
        }
        Map<String, Object> style = Json.object(root.get("style"));
        return new StyleProfile(
                Json.string(field(style, "documentType")),
                Json.string(field(style, "register")),
                Json.number(field(style, "averageSentenceWords")),
                Json.number(field(style, "passiveVoiceRatio")),
                Json.number(field(style, "presentTenseRatio")),
                optionalStrings(style, "terminology"));
    }

    private static ReconstructionHints hintsFrom(Object tree) {
        Map<String, Object> root = Json.object(tree);
        if (!root.containsKey("reconstructionHints")) {
            return ReconstructionHints.empty();
        }
        Map<String, Object> hints = Json.object(root.get("reconstructionHints"));
        return new ReconstructionHints(
                optionalArray(hints, "sectionGroups").stream()
                        .map(group -> Json.array(group).stream()
                                .map(Json::number)
                                .map(Double::intValue)
                                .toList())
                        .toList(),
                optionalArray(hints, "priorityOrder").stream()
                        .map(Json::number)
                        .map(Double::intValue)
                        .toList());
    }

    private static List<String> optionalStrings(Map<String, Object> map, String key) {
        if (!map.containsKey(key)) {
            return List.of();
        }
        return Json.array(map.get(key)).stream().map(Json::string).toList();
    }

    private static String optionalString(Map<String, Object> map, String key) {
        if (!map.containsKey(key)) {
            return null;
        }
        String value = Json.string(map.get(key));
        return value.isEmpty() ? null : value;
    }

    private static List<Object> optionalArray(Map<String, Object> map, String key) {
        if (!map.containsKey(key)) {
            return List.of();
        }
        return Json.array(map.get(key));
    }

    private static Object field(Object tree, String key) {
        Map<String, Object> map = Json.object(tree);
        Object value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("missing required DNA field '" + key + "'");
        }
        return value;
    }

    private static Map<String, Object> orderedMap(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
