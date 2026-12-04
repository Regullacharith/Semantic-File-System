package com.sfs.contracts.file;

import java.util.Objects;

public record FileImportRequest(
        String fileName,
        String content,
        String contentType) {

    public static final int MAX_FILE_NAME_LENGTH = 255;

    public FileImportRequest {
        Objects.requireNonNull(fileName, "fileName must not be null");
        Objects.requireNonNull(content, "content must not be null");

        if (fileName.isBlank()) {
            throw new IllegalArgumentException("fileName must not be blank");
        }
        if (fileName.length() > MAX_FILE_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "fileName must not exceed " + MAX_FILE_NAME_LENGTH + " characters");
        }

        if (fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) {
            throw new IllegalArgumentException(
                    "fileName must not contain a path separator or parent reference");
        }
    }

    public int contentLength() {
        return content.length();
    }
}
