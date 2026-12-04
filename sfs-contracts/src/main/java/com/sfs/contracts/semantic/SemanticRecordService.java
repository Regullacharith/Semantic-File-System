package com.sfs.contracts.semantic;

import java.util.Optional;

public interface SemanticRecordService {

    Optional<SemanticDnaView> findSemanticDna(String objectId);
}
