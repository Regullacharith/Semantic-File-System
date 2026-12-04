package com.sfs.reconstruction.model;

import java.util.List;

public interface ConstraintInterface {

    Result judge(ModelInput input, String candidateDraft);

    default Result judge(ModelInput input, String candidateDraft,
                         List<RealizationEntry> realizationTrace) {
        return judge(input, candidateDraft);
    }

    record Result(List<String> violations, List<String> warnings) {

        public Result {
            violations = List.copyOf(violations);
            warnings = List.copyOf(warnings);
        }

        public boolean satisfied() {
            return violations.isEmpty();
        }
    }
}
