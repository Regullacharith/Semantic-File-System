package com.sfs.engine.pipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ClaimTripleExtractor {

    public record Claim(String subject, String predicate, String object) {

        public Claim {
            subject = subject == null ? "" : subject.strip();
            predicate = predicate == null ? "" : predicate.strip().toLowerCase(Locale.ROOT);
            object = object == null ? "" : object.strip();
        }

        public String display() {
            return subject + " --" + predicate + "--> " + object;
        }
    }

    private static final int MAX_OBJECT_WORDS = 6;
    private static final Pattern PATTERN = Pattern.compile(
            "([A-Z][\\w&.-]*(?:\\s+[A-Z][\\w&.-]*){0,3})\\s+"
                    + "(is|are|was|were|has|have|hosts?|supports?|includes?|contains?|uses?|"
                    + "provides?|precedes|causes?|caused|covers?|stores?|feeds?|replaces?)\\s+"
                    + "([^.;\\n]{2,120})");

    private ClaimTripleExtractor() {
    }

    public static List<Claim> extract(String text) {
        List<Claim> claims = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return claims;
        }
        for (String sentence : text.split("(?<=[.!?])\\s+|\\n+")) {
            Matcher matcher = PATTERN.matcher(sentence.strip());
            if (matcher.matches()) {
                String subject = matcher.group(1).strip();
                String predicate = matcher.group(2).strip();
                String object = objectOf(matcher.group(3));
                if (!subject.isEmpty() && !object.isEmpty()) {
                    claims.add(new Claim(subject, predicate, object));
                }
            }
        }
        return List.copyOf(claims);
    }

    private static String objectOf(String remainder) {
        String stripped = remainder.strip().replaceAll("[.!?]+$", "");
        String[] words = stripped.split("\\s+");
        StringBuilder object = new StringBuilder();
        for (int i = 0; i < Math.min(words.length, MAX_OBJECT_WORDS); i++) {
            if (!object.isEmpty()) {
                object.append(' ');
            }
            object.append(words[i]);
        }
        return object.toString().strip();
    }
}
