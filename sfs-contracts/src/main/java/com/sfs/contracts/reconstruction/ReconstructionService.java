package com.sfs.contracts.reconstruction;

import java.util.List;
import java.util.Optional;

public interface ReconstructionService {

    ReconstructionJobView requestReconstruction(String objectId);

    Optional<ReconstructionJobView> findJob(String jobId);

    List<ReconstructionJobView> listJobs();

    Optional<ReconstructionArtifact> findArtifact(String jobId);
}
