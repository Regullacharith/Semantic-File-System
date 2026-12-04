package com.sfs.evaluation;

import java.util.List;
import java.util.Objects;

public record UnsupportedScore(int claimsTotal, int claimsUnsupported,
                               List<String> unsupportedClaims,
                               List<String> inventedValues) {

    public UnsupportedScore {
        if (claimsTotal < 0 || claimsUnsupported < 0) {
            throw new IllegalArgumentException("claim counts must not be negative");
        }
        if (claimsUnsupported > claimsTotal) {
            throw new IllegalArgumentException(
                    "unsupported claims cannot exceed extracted claims");
        }
        unsupportedClaims = unsupportedClaims == null
                ? List.of() : List.copyOf(unsupportedClaims);
        inventedValues = inventedValues == null
                ? List.of() : List.copyOf(inventedValues);
    }

    public double toDimensionScore() {
        if (claimsTotal == 0) {
            return inventedValues.isEmpty() ? 1.0 : 0.0;
        }
        return Math.round((1.0 - (double) claimsUnsupported / claimsTotal) * 10_000.0)
                / 10_000.0;
    }
}
