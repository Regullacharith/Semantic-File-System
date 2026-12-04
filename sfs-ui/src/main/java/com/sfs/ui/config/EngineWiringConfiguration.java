package com.sfs.ui.config;

import com.sfs.adapters.registry.AdapterRegistry;
import com.sfs.adapters.resolve.AdapterResolver;
import com.sfs.adapters.resolve.UnsupportedFileTypeException;
import com.sfs.adapters.text.TextAdapter;
import com.sfs.app.service.JobRegistry;
import com.sfs.app.service.ReconstructionApplicationService;
import com.sfs.engine.cache.AnalysisCache;
import com.sfs.engine.core.AnalysisCompletionListener;
import com.sfs.engine.core.AnalysisInput;
import com.sfs.engine.core.AnalysisInputProvider;
import com.sfs.engine.core.AnalysisJob;
import com.sfs.engine.core.AnalysisJobListener;
import com.sfs.engine.core.SemanticEngine;
import com.sfs.lifecycle.core.ImportAcceptancePolicy;
import com.sfs.lifecycle.core.LifecyclePersistence;
import com.sfs.lifecycle.store.RawContentStore;
import com.sfs.memory.H2LifecyclePersistence;
import com.sfs.memory.H2MemoryDatabase;
import com.sfs.memory.H2RawContentStore;
import com.sfs.memory.MemoryDnaRepository;
import com.sfs.memory.VectorIndex;
import com.sfs.engine.level.AnalysisLevelPolicy;
import com.sfs.engine.record.InMemorySemanticRecordStore;
import com.sfs.lifecycle.core.AnalysisDispatcher;
import com.sfs.lifecycle.core.FileLifecycleManager;
import com.sfs.lifecycle.store.RawContentStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class EngineWiringConfiguration {

    @Bean
    public InMemorySemanticRecordStore semanticRecordStore(
            com.sfs.engine.representation.dna.DnaRepository dnaRepository) {
        return new InMemorySemanticRecordStore(dnaRepository);
    }

    @Bean
    public AnalysisCache analysisCache() {
        return new AnalysisCache();
    }

    @Bean
    public AnalysisLevelPolicy analysisLevelPolicy() {
        return AnalysisLevelPolicy.v1();
    }

    @Bean(destroyMethod = "close")
    public H2MemoryDatabase memoryDatabase(
            @org.springframework.beans.factory.annotation.Value("${sfs.memory.path:${user.home}/.sfs/memory}")
            String memoryPath) {
        boolean absolute = memoryPath.matches("^[A-Za-z]:[\\\\/].*")
                || memoryPath.startsWith("/")
                || memoryPath.startsWith("~");
        H2MemoryDatabase database = new H2MemoryDatabase(
                "jdbc:h2:file:" + (absolute ? "" : "./") + memoryPath
                        + ";AUTO_SERVER=FALSE");
        database.initialize();
        return database;
    }

    @Bean
    public VectorIndex vectorIndex() {
        return new VectorIndex();
    }

    @Bean
    public com.sfs.engine.representation.dna.DnaRepository dnaRepository(H2MemoryDatabase memoryDatabase,
                                                        VectorIndex vectorIndex) {
        return new MemoryDnaRepository(memoryDatabase, vectorIndex);
    }

    @Bean
    public RawContentStore rawContentStore(H2MemoryDatabase memoryDatabase) {
        return new H2RawContentStore(memoryDatabase);
    }

    @Bean
    public LifecyclePersistence lifecyclePersistence(H2MemoryDatabase memoryDatabase) {
        return new H2LifecyclePersistence(memoryDatabase);
    }

    @Bean
    public com.sfs.contracts.search.SearchService searchService(
            VectorIndex vectorIndex,
            H2MemoryDatabase memoryDatabase) {
        return new com.sfs.search.SearchEngine(vectorIndex, memoryDatabase);
    }

    @Bean
    public com.sfs.engine.rules.RuleRepository ruleRepository(
            H2MemoryDatabase memoryDatabase) {
        com.sfs.engine.rules.RuleRepository repository = new com.sfs.engine.rules.RuleRepository();
        for (com.sfs.engine.rules.RuleSet loaded : memoryDatabase.loadRuleSets()) {
            repository.save(loaded, java.time.Instant.now());
        }
        repository.setDerivationSink(set -> memoryDatabase.saveRuleSet(
                set.objectId(), set.dnaVersion(),
                com.sfs.engine.rules.RuleSetCanonical.serialize(set),
                com.sfs.engine.rules.RuleSetCanonical.integrityHash(set),
                java.time.Instant.now()));
        return repository;
    }

    @Bean
    public com.sfs.engine.rules.ReconstructionPlanner reconstructionPlanner(
            com.sfs.engine.rules.RuleRepository ruleRepository) {
        return new com.sfs.engine.rules.ReconstructionPlanner(ruleRepository);
    }

    @Bean
    public com.sfs.reconstruction.model.SFSReconstructionModel reconstructionModel() {
        return new com.sfs.reconstruction.model.DeterministicBaselineRenderer();
    }

    @Bean(destroyMethod = "shutdown")
    public com.sfs.reconstruction.engine.ReconstructionEngine reconstructionEngine(
            com.sfs.engine.representation.dna.DnaRepository dnaRepository,
            com.sfs.engine.rules.ReconstructionPlanner reconstructionPlanner,
            com.sfs.reconstruction.model.SFSReconstructionModel reconstructionModel,
            com.sfs.contracts.file.FileService fileService) {
        return new com.sfs.reconstruction.engine.ReconstructionEngine(
                new com.sfs.reconstruction.engine.DnaRuleLoader(
                        dnaRepository, fileService),
                reconstructionPlanner,
                reconstructionModel,
                new com.sfs.reconstruction.model.PlanConstraintInterface(),
                new com.sfs.reconstruction.engine.ReconstructionPostProcessor(),
                new com.sfs.reconstruction.engine.ReconstructionArtifactFactory());
    }

    @Bean
    public com.sfs.contracts.evaluation.EvaluationService evaluationService(
            com.sfs.contracts.reconstruction.ReconstructionService reconstructionService,
            com.sfs.lifecycle.store.RawContentStore rawContentStore,
            com.sfs.engine.representation.dna.DnaRepository dnaRepository) {
        return new com.sfs.evaluation.FidelityEvaluationService(
                reconstructionService, rawContentStore, dnaRepository);
    }

    @Bean
    public AdapterRegistry adapterRegistry() {
        AdapterRegistry registry = new AdapterRegistry();
        registry.register(new TextAdapter());
        return registry;
    }

    @Bean
    public AdapterResolver adapterResolver(AdapterRegistry adapterRegistry) {
        return new AdapterResolver(adapterRegistry);
    }

    @Bean
    public AnalysisInputProvider analysisInputProvider(RawContentStore rawContentStore,
                                                       FileLifecycleManager fileLifecycleManager) {
        return objectId -> fileLifecycleManager.registeredFile(objectId)
                .flatMap(file -> rawContentStore.retrieve(objectId)
                        .map(bytes -> new AnalysisInput(
                                objectId,
                                file.metadata().fileName(),
                                file.metadata().contentType(),
                                bytes)));
    }

    @Bean
    public ImportAcceptancePolicy importAcceptancePolicy(AdapterResolver adapterResolver) {
        return (fileName, contentType) -> adapterResolver.find(fileName, contentType).isPresent()
                ? java.util.Optional.empty()
                : java.util.Optional.of(
                        new UnsupportedFileTypeException(fileName, contentType).getMessage());
    }

    @Bean
    public AnalysisCompletionListener lifecycleCompletionListener(FileLifecycleManager manager) {
        return new AnalysisCompletionListener() {

            @Override
            public void onAnalysisSuccess(String objectId, String dnaVersion, Long durationMs) {
                manager.completeAnalysisSuccess(objectId, dnaVersion, durationMs);
            }

            @Override
            public void onAnalysisReused(String objectId, String dnaVersion) {
                manager.completeAnalysisSuccess(objectId, dnaVersion);
            }

            @Override
            public void onAnalysisFailure(String objectId, String reason) {
                manager.completeAnalysisFailure(objectId, reason);
            }
        };
    }

    @Bean
    public com.sfs.app.automation.AutomationOrchestrator automationOrchestrator(
            FileLifecycleManager fileLifecycleManager,
            com.sfs.contracts.reconstruction.ReconstructionService reconstructionService,
            com.sfs.contracts.evaluation.EvaluationService evaluationService,
            com.sfs.engine.representation.dna.DnaRepository dnaRepository) {
        return new com.sfs.app.automation.AutomationOrchestrator(
                fileLifecycleManager, reconstructionService, evaluationService,
                dnaRepository);
    }

    @Bean
    public com.sfs.app.automation.SemanticFileService semanticFileService(
            FileLifecycleManager fileLifecycleManager,
            com.sfs.lifecycle.store.RawContentStore rawContentStore,
            com.sfs.engine.representation.dna.DnaRepository dnaRepository) {
        return new com.sfs.app.automation.SemanticFileService(
                fileLifecycleManager, rawContentStore, dnaRepository);
    }

    @Bean
    public AnalysisCompletionListener automationCompletionListener(
            AnalysisCompletionListener lifecycleCompletionListener,
            com.sfs.app.automation.AutomationOrchestrator automationOrchestrator) {
        return new AnalysisCompletionListener() {

            @Override
            public void onAnalysisSuccess(String objectId, String dnaVersion, Long durationMs) {
                lifecycleCompletionListener.onAnalysisSuccess(objectId, dnaVersion, durationMs);
                automationOrchestrator.onAnalysisSuccess(objectId, dnaVersion, durationMs);
            }

            @Override
            public void onAnalysisReused(String objectId, String dnaVersion) {
                lifecycleCompletionListener.onAnalysisReused(objectId, dnaVersion);
            }

            @Override
            public void onAnalysisFailure(String objectId, String reason) {
                lifecycleCompletionListener.onAnalysisFailure(objectId, reason);
                automationOrchestrator.onAnalysisFailure(objectId, reason);
            }
        };
    }

    @Bean(destroyMethod = "close")
    public SemanticEngine semanticEngine(AnalysisInputProvider analysisInputProvider,
                                         AdapterResolver adapterResolver,
                                         InMemorySemanticRecordStore semanticRecordStore,
                                         AnalysisCache analysisCache,
                                         AnalysisLevelPolicy analysisLevelPolicy,
                                         AnalysisCompletionListener automationCompletionListener,
                                         Clock sfsClock,
                                         com.sfs.contracts.security.SecretVault secretVault) {
        return new SemanticEngine(analysisInputProvider, adapterResolver,
                semanticRecordStore, analysisCache,
                analysisLevelPolicy, automationCompletionListener, sfsClock,
                secretVault);
    }

    @Bean
    public com.sfs.security.SecurityAuditLog securityAuditLog() {
        return new com.sfs.security.SecurityAuditLog();
    }

    @Bean
    public com.sfs.security.SecurityPolicyEngine securityPolicyEngine() {
        return com.sfs.security.SecurityPolicyEngine.v1();
    }

    @Bean
    public com.sfs.security.KeyManager keyManager(
            @org.springframework.beans.factory.annotation.Value(
                    "${sfs.security.keys-dir:${user.home}/.sfs/keys}") java.nio.file.Path keysDir) {
        return new com.sfs.security.FileKeyManager(keysDir);
    }

    @Bean
    public com.sfs.contracts.security.SecretVault secretVault(
            @org.springframework.beans.factory.annotation.Value(
                    "${sfs.security.secure-dir:${user.home}/.sfs/secure}") java.nio.file.Path secureDir,
            com.sfs.security.KeyManager keyManager) {
        return new com.sfs.security.FileEncryptedSecureStore(secureDir, keyManager);
    }

    @Bean
    public com.sfs.security.SecretResolutionService secretResolutionService(
            com.sfs.security.FileEncryptedSecureStore secureStore,
            com.sfs.contracts.security.AuthorizationService authorizationService,
            com.sfs.security.SecurityPolicyEngine securityPolicyEngine,
            com.sfs.security.SecurityAuditLog securityAuditLog) {
        return new com.sfs.security.SecretResolutionService(secureStore,
                authorizationService, securityPolicyEngine, securityAuditLog);
    }

    @Bean
    public com.sfs.contracts.security.AuthenticationService authenticationService(
            com.sfs.security.SecurityAuditLog securityAuditLog) {
        return new com.sfs.security.IdentityAuthenticationService(securityAuditLog);
    }

    @Bean
    public com.sfs.contracts.security.AuthorizationService authorizationService(
            com.sfs.security.SecurityAuditLog securityAuditLog) {
        return new com.sfs.security.PolicyAuthorizationService(securityAuditLog);
    }

    @Bean
    public com.sfs.contracts.security.SecuritySettingsService securitySettingsService(
            com.sfs.security.SecurityPolicyEngine securityPolicyEngine,
            com.sfs.security.SecurityAuditLog securityAuditLog) {
        return new com.sfs.security.PolicySecuritySettingsService(securityPolicyEngine,
                securityAuditLog,
                "AES-256-GCM master key held under the user profile (~/.sfs/keys), "
                        + "separate from the ciphertext stored under (~/.sfs/secure); "
                        + "the key never lives with the ciphertext it protects.");
    }

    @Bean
    public AnalysisDispatcher semanticEngineDispatcher(SemanticEngine semanticEngine,
                                                       FileLifecycleManager fileLifecycleManager) {
        AnalysisDispatcher dispatcher = objectId -> {
            AnalysisJob job = semanticEngine.submit(objectId);
            return job.status() == AnalysisJob.Status.REJECTED ? null : job.jobId();
        };
        fileLifecycleManager.bindAnalysisDispatcher(dispatcher);
        return dispatcher;
    }

    @Bean
    public AnalysisJobListener analysisJobBridge(SemanticEngine semanticEngine,
                                                 ReconstructionApplicationService reconstruction) {
        AnalysisJobListener listener = (previous, current) ->
                reconstruction.jobRegistry().register(toRecord(current));
        semanticEngine.addJobListener(listener);
        return listener;
    }

    private static JobRegistry.JobRecord toRecord(AnalysisJob job) {
        String status = switch (job.status()) {
            case QUEUED -> "QUEUED";
            case RUNNING -> "RUNNING";
            case COMPLETED, REUSED -> "COMPLETED";
            case FAILED -> "FAILED";
            case REJECTED -> "REJECTED";
        };
        String reason = switch (job.status()) {
            case REUSED -> "Analysis reused prior work for unchanged content.";
            case FAILED, REJECTED -> job.failureReason();
            default -> null;
        };
        return new JobRegistry.JobRecord(job.jobId(), job.objectId(),
                JobRegistry.TYPE_ANALYSIS, status, job.submittedAt(),
                job.isTerminal() ? job.completedAt() : null, reason);
    }
}
