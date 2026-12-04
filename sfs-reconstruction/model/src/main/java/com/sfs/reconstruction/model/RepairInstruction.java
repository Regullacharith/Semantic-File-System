package com.sfs.reconstruction.model;

import java.util.List;
import java.util.Objects;

public record RepairInstruction(List<String> requiredInclusions,
                                List<String> violationsToAddress) {

    public RepairInstruction {
        requiredInclusions = requiredInclusions == null
                ? List.of() : List.copyOf(requiredInclusions);
        violationsToAddress = violationsToAddress == null
                ? List.of() : List.copyOf(violationsToAddress);
    }

    public boolean isEmpty() {
        return requiredInclusions.isEmpty() && violationsToAddress.isEmpty();
    }
}
