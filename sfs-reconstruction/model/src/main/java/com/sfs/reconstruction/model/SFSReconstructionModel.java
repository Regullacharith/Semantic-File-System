package com.sfs.reconstruction.model;

public interface SFSReconstructionModel {

    String modelId();

    ModelOutput reconstruct(ModelInput input);

    default ModelOutput reconstruct(ModelInput input, RepairInstruction instruction) {
        return reconstruct(input);
    }
}
