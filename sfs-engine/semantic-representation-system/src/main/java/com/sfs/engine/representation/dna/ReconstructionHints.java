package com.sfs.engine.representation.dna;

import java.util.List;

public record ReconstructionHints(
        List<List<Integer>> sectionGroups,
        List<Integer> priorityOrder) {

    public ReconstructionHints {
        sectionGroups = sectionGroups == null
                ? List.of()
                : sectionGroups.stream().map(List::copyOf).toList();
        priorityOrder = priorityOrder == null ? List.of() : List.copyOf(priorityOrder);
    }

    public static ReconstructionHints empty() {
        return new ReconstructionHints(List.of(), List.of());
    }
}
