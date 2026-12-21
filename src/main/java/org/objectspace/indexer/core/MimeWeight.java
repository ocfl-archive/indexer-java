package org.objectspace.indexer.core;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Represents a prioritized regular expression rule for evaluating and ranking candidate MIME types.
 * <p>
 * During format identification, multiple actions may produce competing MIME types (e.g., generic
 * {@code "text/xml"} vs specific {@code "application/mets+xml"}). {@code MimeWeight} rules assign
 * numeric priorities to regular expression patterns to determine the most authoritative primary MIME type.
 * </p>
 *
 * @param pattern compiled regular expression pattern to match MIME type strings
 * @param weight  priority weight integer (higher weight indicates higher precedence)
 */
public record MimeWeight(Pattern pattern, int weight) implements Comparable<MimeWeight> {

    /**
     * Compact constructor validating that the regular expression pattern is non-null.
     */
    public MimeWeight {
        Objects.requireNonNull(pattern, "pattern must not be null");
    }

    /**
     * Constructs a MimeWeight by compiling a regular expression string.
     *
     * @param regex  regular expression string; must not be null
     * @param weight priority weight integer
     */
    public MimeWeight(String regex, int weight) {
        this(Pattern.compile(Objects.requireNonNull(regex, "regex must not be null")), weight);
    }

    /**
     * Checks if the given MIME type matches this rule's regular expression pattern.
     *
     * @param mime candidate MIME type string
     * @return {@code true} if matching; {@code false} otherwise
     */
    public boolean matches(String mime) {
        if (mime == null || mime.isBlank()) {
            return false;
        }
        return pattern.matcher(mime).find();
    }

    /**
     * Compares this MimeWeight with another instance in descending order of weight.
     *
     * @param o other MimeWeight instance to compare against
     * @return negative integer if this weight is greater, positive if less, zero if equal
     */
    @Override
    public int compareTo(MimeWeight o) {
        // Higher weight comes first
        return Integer.compare(o.weight, this.weight);
    }
}
