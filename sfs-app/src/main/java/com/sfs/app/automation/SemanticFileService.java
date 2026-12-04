package com.sfs.app.automation;

import com.sfs.contracts.file.FileImportRequest;
import com.sfs.contracts.file.FileOperationResult;
import com.sfs.engine.representation.dna.DnaCanonical;
import com.sfs.engine.representation.dna.Json;
import com.sfs.engine.rules.RuleDeriver;
import com.sfs.engine.rules.RuleSet;
import com.sfs.engine.rules.RuleSetCanonical;
import com.sfs.lifecycle.core.FileLifecycleManager;
import com.sfs.lifecycle.store.RawContentStore;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class SemanticFileService {

    public static final String FORMAT = "sfs-semantic-file/1.0";

    private final FileLifecycleManager lifecycleManager;
    private final RawContentStore rawContentStore;
    private final com.sfs.engine.representation.dna.DnaRepository dnaRepository;

    public SemanticFileService(FileLifecycleManager lifecycleManager,
                               RawContentStore rawContentStore,
                               com.sfs.engine.representation.dna.DnaRepository dnaRepository) {
        this.lifecycleManager = Objects.requireNonNull(lifecycleManager,
                "lifecycleManager must not be null");
        this.rawContentStore = Objects.requireNonNull(rawContentStore,
                "rawContentStore must not be null");
        this.dnaRepository = Objects.requireNonNull(dnaRepository,
                "dnaRepository must not be null");
    }

    public boolean looksLikeSemanticFile(String content) {
        return content != null && content.strip().startsWith("{")
                && content.contains("\"" + "format" + "\"")
                && content.contains(FORMAT);
    }

    public String export(String objectId) {
        com.sfs.engine.representation.dna.StoredDna stored =
                dnaRepository.find(objectId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "no semantic memory exists for " + objectId));
        RuleSet rules = new RuleDeriver().derive(stored.dna());
        String raw = rawContentStore.retrieve(objectId)
                .map(bytes -> new String(bytes, StandardCharsets.UTF_8))
                .orElse(null);
        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("format", FORMAT);
        envelope.put("objectId", objectId);
        envelope.put("fileName", fileNameOf(objectId));
        envelope.put("exportedAt", Instant.now().toString());
        envelope.put("dna", Json.parse(DnaCanonical.serialize(stored.dna())));
        envelope.put("reconstructionRules", Json.parse(RuleSetCanonical.serialize(rules)));
        envelope.put("rawContent", raw);
        return Json.write(envelope);
    }

    public FileOperationResult importSemanticFile(String envelopeText) {
        Objects.requireNonNull(envelopeText, "envelopeText must not be null");
        Object tree;
        try {
            tree = Json.parse(envelopeText);
        } catch (RuntimeException malformed) {
            throw new IllegalArgumentException(
                    "the semantic file is not valid JSON: " + malformed.getMessage());
        }
        Map<String, Object> envelope = Json.object(tree);
        String format = Json.string(field(envelope, "format"));
        if (!FORMAT.equals(format)) {
            throw new IllegalArgumentException(
                    "unsupported semantic file format " + format + "; expected " + FORMAT);
        }
        String objectId = Json.string(field(envelope, "objectId"));
        String rawContent = envelope.containsKey("rawContent")
                ? Json.string(envelope.get("rawContent")) : null;
        if (rawContent == null || rawContent.isBlank()) {
            throw new IllegalArgumentException(
                    "the semantic file carries no raw content, so there is nothing "
                            + "to re-analyze");
        }
        if (lifecycleManager.registeredFile(objectId).isPresent()) {
            rawContentStore.store(objectId, rawContent.getBytes(StandardCharsets.UTF_8));
            return lifecycleManager.requestAnalysis(objectId);
        }
        String fileName = envelope.containsKey("fileName")
                ? Json.string(envelope.get("fileName")) : objectId + ".txt";
        return lifecycleManager.importFile(new FileImportRequest(
                fileName, rawContent, "text/plain"));
    }

    public String exportName(String objectId) {
        return fileNameOf(objectId);
    }

    private String fileNameOf(String objectId) {
        return lifecycleManager.findByObjectId(objectId)
                .map(file -> file.displayName())
                .orElse(objectId + ".txt");
    }

    private static Object field(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value == null) {
            throw new IllegalArgumentException("semantic file is missing '" + key + "'");
        }
        return value;
    }
}
