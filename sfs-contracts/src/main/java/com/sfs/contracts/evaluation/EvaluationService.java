package com.sfs.contracts.evaluation;

import java.util.List;

public interface EvaluationService {

    EvaluationAvailability findEvaluation(String jobId);

    List<EvaluationAvailability> listEvaluations();
}
