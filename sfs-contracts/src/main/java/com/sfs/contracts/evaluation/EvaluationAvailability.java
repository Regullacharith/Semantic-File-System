package com.sfs.contracts.evaluation;

import java.util.Objects;
import java.util.Optional;

public record EvaluationAvailability(Status status, FidelityReportView report, String reason) {

    public EvaluationAvailability {
        Objects.requireNonNull(status, "status must not be null");

        if (status == Status.AVAILABLE) {
            Objects.requireNonNull(report, "an available evaluation must carry a report");
        } else {
            if (report != null) {
                throw new IllegalArgumentException(
                        "a report may only accompany an available evaluation");
            }
            Objects.requireNonNull(reason, "an unavailable evaluation must explain why");
            if (reason.isBlank()) {
                throw new IllegalArgumentException("reason must not be blank");
            }
        }
    }

    public static EvaluationAvailability available(FidelityReportView report) {
        return new EvaluationAvailability(Status.AVAILABLE, report, null);
    }

    public static EvaluationAvailability originalUnavailable() {
        return new EvaluationAvailability(Status.ORIGINAL_UNAVAILABLE, null,
                "The original file has been deleted, so there is nothing to compare the "
                        + "reconstruction against. Fidelity cannot be measured for this object, "
                        + "and no score is estimated.");
    }

    public static EvaluationAvailability noArtifact() {
        return new EvaluationAvailability(Status.NO_ARTIFACT, null,
                "This reconstruction produced no artifact, so there is nothing to evaluate.");
    }

    public static EvaluationAvailability notEvaluated() {
        return new EvaluationAvailability(Status.NOT_EVALUATED, null,
                "This reconstruction has not been evaluated yet.");
    }

    public boolean isAvailable() {
        return status == Status.AVAILABLE;
    }

    public Optional<FidelityReportView> reportIfAvailable() {
        return Optional.ofNullable(report);
    }

    public enum Status {

        AVAILABLE("Measured"),

        ORIGINAL_UNAVAILABLE("Not measurable"),

        NO_ARTIFACT("No artifact"),

        NOT_EVALUATED("Not evaluated");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
