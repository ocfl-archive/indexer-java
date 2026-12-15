package org.objectspace.indexer.core;

import java.util.Objects;
import java.util.regex.Pattern;

public record MimeWeight(Pattern pattern, int weight) implements Comparable<MimeWeight> {
    public MimeWeight {
        Objects.requireNonNull(pattern, "pattern must not be null");
    }

    public MimeWeight(String regex, int weight) {
        this(Pattern.compile(Objects.requireNonNull(regex, "regex must not be null")), weight);
    }

    public boolean matches(String mime) {
        if (mime == null || mime.isBlank()) {
            return false;
        }
        return pattern.matcher(mime).find();
    }

    @Override
    public int compareTo(MimeWeight o) {
        // Higher weight comes first
        return Integer.compare(o.weight, this.weight);
    }
}
