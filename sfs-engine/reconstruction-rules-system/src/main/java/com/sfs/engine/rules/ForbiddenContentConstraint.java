package com.sfs.engine.rules;

import java.util.List;
import java.util.Objects;

public record ForbiddenContentConstraint(
        boolean forbidNewNumericValues,
        boolean forbidNewDates,
        List<String> knownNumericValues,
        List<String> knownDates) implements Constraint {

    public ForbiddenContentConstraint {
        knownNumericValues = knownNumericValues == null
                ? List.of() : List.copyOf(knownNumericValues);
        knownDates = knownDates == null ? List.of() : List.copyOf(knownDates);
    }
}
