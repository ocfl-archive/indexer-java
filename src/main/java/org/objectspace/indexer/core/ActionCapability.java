package org.objectspace.indexer.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Defines execution capability and protocol flags for {@link Action} components.
 * <p>
 * Capabilities specify whether an action can process in-memory data streams, local disk files,
 * HTTP/HTTPS endpoints, or inspect early file header buffers.
 * </p>
 */
public enum ActionCapability {
    /** Action supports analyzing local file paths on disk. */
    ACTFILE(1),
    /** Action supports fetching and analyzing HTTP URL endpoints. */
    ACTHTTP(2),
    /** Action supports fetching and analyzing HTTPS URL endpoints. */
    ACTHTTPS(4),
    /** Action supports fast header / preamble inspection (e.g. initial byte magic matching). */
    ACTHEAD(8),
    /** Action supports streaming analysis via {@link java.io.InputStream}. */
    ACTSTREAM(16);

    private final int bitmask;

    ActionCapability(int bitmask) {
        this.bitmask = bitmask;
    }

    /**
     * Returns the integer bitmask associated with this capability flag.
     *
     * @return bitmask integer value
     */
    public int getBitmask() {
        return bitmask;
    }

    /**
     * Convenience set containing all network protocol capabilities (file, HTTP, and HTTPS).
     */
    public static final Set<ActionCapability> ACTALLPROTO = Collections.unmodifiableSet(
            EnumSet.of(ACTFILE, ACTHTTP, ACTHTTPS)
    );

    /**
     * Convenience set containing file and header analysis capabilities.
     */
    public static final Set<ActionCapability> ACTFILEHEAD = Collections.unmodifiableSet(
            EnumSet.of(ACTFILE, ACTHEAD)
    );

    /**
     * Parses a string representation of an ActionCapability into its enum constant.
     *
     * @param name capability name (e.g. "ACTFILE", "ACTSTREAM")
     * @return corresponding ActionCapability, or {@code null} if input is blank
     * @throws IllegalArgumentException if the name is unrecognized
     */
    public static ActionCapability fromString(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return switch (name.trim().toUpperCase()) {
            case "ACTFILE" -> ACTFILE;
            case "ACTHTTP" -> ACTHTTP;
            case "ACTHTTPS" -> ACTHTTPS;
            case "ACTHEAD" -> ACTHEAD;
            case "ACTSTREAM" -> ACTSTREAM;
            default -> throw new IllegalArgumentException("Unknown ActionCapability: " + name);
        };
    }

    /**
     * Converts an integer bitmask into a set of ActionCapability constants.
     *
     * @param mask bitmask containing combined capability flags
     * @return unmodifiable set containing matching ActionCapability enums
     */
    public static Set<ActionCapability> fromBitmask(int mask) {
        EnumSet<ActionCapability> set = EnumSet.noneOf(ActionCapability.class);
        for (ActionCapability cap : values()) {
            if ((mask & cap.bitmask) != 0) {
                set.add(cap);
            }
        }
        return Collections.unmodifiableSet(set);
    }

    /**
     * Converts a set of ActionCapability constants into a combined bitmask integer.
     *
     * @param caps set of ActionCapabilities (may be null or empty)
     * @return combined integer bitmask
     */
    public static int toBitmask(Set<ActionCapability> caps) {
        if (caps == null) {
            return 0;
        }
        int mask = 0;
        for (ActionCapability cap : caps) {
            mask |= cap.getBitmask();
        }
        return mask;
    }
}
