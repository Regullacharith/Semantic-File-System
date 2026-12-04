package com.sfs.reconstruction.model;

import com.sfs.reconstruction.model.encode.UnifiedRepresentation;

public interface Decoder {

    String decoderId();

    String decode(UnifiedRepresentation representation);
}
