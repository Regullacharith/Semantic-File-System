package com.sfs.contracts.file;

import java.util.Objects;

public record FileOperationResult(
        boolean successful,
        String objectId,
        String message) {

    public FileOperationResult {
        Objects.requireNonNull(message, "message must not be null");

        if (message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
    }

    public static FileOperationResult success(String objectId, String message) {
        Objects.requireNonNull(objectId, "objectId must not be null for a successful result");
        return new FileOperationResult(true, objectId, message);
    }

    public static FileOperationResult failure(String message) {
        return new FileOperationResult(false, null, message);
    }
}
