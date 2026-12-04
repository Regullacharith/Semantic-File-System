package com.sfs.app.automation;

import com.sfs.contracts.evaluation.EvaluationAvailability;
import com.sfs.contracts.evaluation.EvaluationService;
import com.sfs.contracts.evaluation.FidelityDimension;
import com.sfs.contracts.evaluation.FidelityReportView;
import com.sfs.contracts.reconstruction.ReconstructionService;
import com.sfs.contracts.reconstruction.ReconstructionStatus;
import com.sfs.contracts.security.Capability;
import com.sfs.contracts.security.Principal;
import com.sfs.engine.core.AnalysisCompletionListener;
import com.sfs.engine.representation.dna.DnaRepository;
import com.sfs.engine.representation.dna.DnaIdentity;
import com.sfs.engine.representation.dna.Fact;
import com.sfs.engine.representation.dna.SemanticDna;
import com.sfs.engine.representation.dna.StoredDna;
import com.sfs.lifecycle.core.FileLifecycleManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

public final class AutomationOrchestrator implements AnalysisCompletionListener {

    public static final Principal SYSTEM =
            new Principal("sfs-automation", "SFS automation pipeline",
                    Set.of(Capability.values()));

    private static final int MAX_REVISION_ROUNDS = 2;
    private static final long JOB_DEADLINE_MS = 90_000L;
    private static final double SEMANTIC_REVISION_FLOOR = 0.5;

    private final FileLifecycleManager lifecycleManager;
    private final ReconstructionService reconstructionService;
    private final EvaluationService evaluationService;
    private final DnaRepository dnaRepository;
    private final ExecutorService executor = Executors.newFixedThreadPool(2,
            runnable -> {
                Thread thread = new Thread(runnable, "sfs-automation");
                thread.setDaemon(true);
                return thread;
            });

    private final Map<String, String> latestArtifactJobs = new ConcurrentHashMap<>();
    private final Map<String, List<String>> automationLog = new ConcurrentHashMap<>();
    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();
    private final AtomicLong chainedRuns = new AtomicLong();
    private final AtomicLong revisionRounds = new AtomicLong();

    public AutomationOrchestrator(FileLifecycleManager lifecycleManager,
                                  ReconstructionService reconstructionService,
                                  EvaluationService evaluationService,
                                  DnaRepository dnaRepository) {
        this.lifecycleManager = Objects.requireNonNull(lifecycleManager,
                "lifecycleManager must not be null");
        this.reconstructionService = Objects.requireNonNull(reconstructionService,
                "reconstructionService must not be null");
        this.evaluationService = Objects.requireNonNull(evaluationService,
                "evaluationService must not be null");
        this.dnaRepository = Objects.requireNonNull(dnaRepository,
                "dnaRepository must not be null");
    }

    @Override
    public void onAnalysisSuccess(String objectId, String dnaVersion, Long durationMs) {
        if (!inFlight.add(objectId)) {
            return;
        }
        log(objectId, "analysis completed (semantic record " + dnaVersion + ")");
        executor.submit(() -> {
            try {
                runPipeline(objectId);
            } catch (Exception failure) {
                log(objectId, "automation stopped: " + failure.getMessage());
            } finally {
                inFlight.remove(objectId);
            }
        });
    }

    @Override
    public void onAnalysisFailure(String objectId, String reason) {
        log(objectId, "analysis failed, automation skipped: " + reason);
    }

    private void runPipeline(String objectId) {
        chainedRuns.incrementAndGet();
        String memorized = lifecycleManager.memorize(objectId, SYSTEM).message();
        log(objectId, memorized);
        reconstructAndJudge(objectId, MAX_REVISION_ROUNDS);
    }

    private void reconstructAndJudge(String objectId, int roundsLeft) {
        String jobId;
        try {
            jobId = reconstructionService.requestReconstruction(objectId).jobId();
        } catch (RuntimeException refused) {
            log(objectId, "reconstruction refused: " + refused.getMessage());
            return;
        }
        log(objectId, "reconstruction " + jobId + " started");
        ReconstructionOutcome outcome = awaitTerminal(objectId, jobId);
        if (!outcome.completed()) {
            log(objectId, "reconstruction " + jobId + " ended as " + outcome.status()
                    + "; the candidate was not accepted");
            return;
        }
        latestArtifactJobs.put(objectId, jobId);
        log(objectId, "reconstruction " + jobId + " completed and cached");

        EvaluationAvailability availability =
                evaluationService.findEvaluation(jobId);
        if (availability.status() == EvaluationAvailability.Status.ORIGINAL_UNAVAILABLE) {
            log(objectId, "evaluation honest limit: the original is unavailable, "
                    + "no score is estimated");
            return;
        }
        if (!availability.isAvailable()) {
            log(objectId, "evaluation unavailable: " + availability.reason());
            return;
        }
        FidelityReportView report = availability.report();
        double semantic = report.dimensionScores()
                .getOrDefault(FidelityDimension.SEMANTIC, 0.0);
        log(objectId, "evaluation measured: semantic " + Math.round(semantic * 100)
                + "%, critical facts " + report.criticalFactsPreserved() + "/"
                + report.criticalFactsTotal() + ", unsupported-content "
                + Math.round(report.dimensionScores()
                .getOrDefault(FidelityDimension.UNSUPPORTED, 1.0) * 100) + "%");
        if (report.criticalFactsTotal() == 0 && semantic < SEMANTIC_REVISION_FLOOR
                && roundsLeft > 0) {
            reviseSemanticRecord(objectId);
            reconstructionService.findJob(jobId);
            reconstructAndJudge(objectId, roundsLeft - 1);
        }
    }

    private void reviseSemanticRecord(String objectId) {
        Optional<StoredDna> stored = dnaRepository.find(objectId);
        if (stored.isEmpty()) {
            return;
        }
        SemanticDna dna = stored.get().dna();
        Set<Integer> priority = new LinkedHashSet<>(dna.reconstructionHints().priorityOrder());
        List<Fact> revisedFacts = new ArrayList<>();
        int promoted = 0;
        for (int i = 0; i < dna.facts().size(); i++) {
            Fact fact = dna.facts().get(i);
            if (!fact.critical() && promoted < 3 && priority.contains(i)) {
                revisedFacts.add(new Fact(fact.statement(), true, fact.confidence(),
                        fact.qualifiers(), fact.negated(), fact.conditions(),
                        fact.numericValue(), fact.unit(), fact.dateValue(),
                        fact.sectionIndex()));
                promoted++;
            } else {
                revisedFacts.add(fact);
            }
        }
        if (promoted == 0) {
            return;
        }
        int nextVersion = Math.max(dna.dnaVersion() + 1, dnaRepository.nextDnaVersion(objectId));
        SemanticDna revised = new SemanticDna(
                new DnaIdentity(objectId, dna.schemaVersion(), nextVersion,
                        dna.identity().engineVersion(), Instant.now()),
                dna.summary(), dna.concepts(), dna.topics(), dna.entities(),
                revisedFacts, dna.relationships(), dna.structure(), dna.embedding(),
                dna.behaviour(), dna.styleProfile(), dna.reconstructionRules(),
                dna.fidelity(), dna.security(), dna.reconstructionHints());
        dnaRepository.save(revised, Instant.now());
        revisionRounds.incrementAndGet();
        log(objectId, "analyzer planner revised the semantic record: promoted "
                + promoted + " fact(s) to critical as semantic DNA v" + nextVersion
                + "; reconstructing again");
    }

    public void reconstructIfNeeded(String objectId) {
        if (latestArtifactJobs.containsKey(objectId) || inFlight.contains(objectId)) {
            return;
        }
        executor.submit(() -> {
            try {
                log(objectId, "search triggered reconstruction");
                reconstructAndJudge(objectId, 0);
            } catch (Exception failure) {
                log(objectId, "search-triggered reconstruction failed: "
                        + failure.getMessage());
            }
        });
    }

    private ReconstructionOutcome awaitTerminal(String objectId, String jobId) {
        long deadline = System.currentTimeMillis() + JOB_DEADLINE_MS;
        while (System.currentTimeMillis() < deadline) {
            Optional<com.sfs.contracts.reconstruction.ReconstructionJobView> job =
                    reconstructionService.findJob(jobId);
            if (job.isPresent() && job.get().status().isTerminal()) {
                return new ReconstructionOutcome(job.get().status());
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return new ReconstructionOutcome(ReconstructionStatus.FAILED);
            }
        }
        return new ReconstructionOutcome(ReconstructionStatus.FAILED);
    }

    public Optional<String> latestArtifactJob(String objectId) {
        return Optional.ofNullable(latestArtifactJobs.get(objectId));
    }

    public List<String> logFor(String objectId) {
        return List.copyOf(automationLog.getOrDefault(objectId, List.of()));
    }

    public long chainedRuns() {
        return chainedRuns.get();
    }

    public long revisionRounds() {
        return revisionRounds.get();
    }

    private void log(String objectId, String entry) {
        automationLog.computeIfAbsent(objectId, ignored -> new CopyOnWriteArrayList<>())
                .add(entry);
    }

    private record ReconstructionOutcome(ReconstructionStatus status) {

        private boolean completed() {
            return status == ReconstructionStatus.COMPLETED;
        }
    }
}
