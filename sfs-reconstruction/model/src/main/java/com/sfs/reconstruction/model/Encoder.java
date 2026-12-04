package com.sfs.reconstruction.model;

public interface Encoder<I, O> {

    O encode(I source);
}
