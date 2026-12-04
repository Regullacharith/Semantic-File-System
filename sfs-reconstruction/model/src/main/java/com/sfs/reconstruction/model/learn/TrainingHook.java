package com.sfs.reconstruction.model.learn;

import com.sfs.reconstruction.model.ConstraintInterface;
import com.sfs.reconstruction.model.ModelInput;
import com.sfs.reconstruction.model.ModelOutput;

public interface TrainingHook {

    String hookId();

    void onReconstruction(ModelInput input, ModelOutput output,
                          ConstraintInterface.Result result);
}
