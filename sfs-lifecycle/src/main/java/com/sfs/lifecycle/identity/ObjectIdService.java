package com.sfs.lifecycle.identity;

import com.sfs.core.identity.ObjectId;

import java.security.SecureRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

public final class ObjectIdService {

    private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz";
    private static final int SUFFIX_LENGTH = 26;

    private final RandomGenerator random;

    public ObjectIdService() {
        this(new SecureRandom());
    }

    public ObjectIdService(RandomGenerator random) {
        this.random = random;
    }

    public ObjectId next() {
        return nextUnique(ignored -> false);
    }

    public ObjectId nextUnique(Predicate<String> taken) {
        String candidate;
        do {
            StringBuilder suffix = new StringBuilder(SUFFIX_LENGTH);
            for (int i = 0; i < SUFFIX_LENGTH; i++) {
                suffix.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
            }
            candidate = "sfs-obj-" + suffix;
        } while (taken.test(candidate));
        return ObjectId.of(candidate);
    }
}
