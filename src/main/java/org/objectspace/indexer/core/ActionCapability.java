package org.objectspace.indexer.core;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

public enum ActionCapability {
    ACTFILE(1),
    ACTHTTP(2),
    ACTHTTPS(4),
    ACTHEAD(8),
    ACTSTREAM(16);

    private final int bitmask;

    ActionCapability(int bitmask) {
        this.bitmask = bitmask;
    }

    public int getBitmask() {
        return bitmask;
    }

    public static final Set<ActionCapability> ACTALLPROTO = Collections.unmodifiableSet(
            EnumSet.of(ACTFILE, ACTHTTP, ACTHTTPS)
    );

    public static final Set<ActionCapability> ACTFILEHEAD = Collections.unmodifiableSet(
            EnumSet.of(ACTFILE, ACTHEAD)
    );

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

    public static Set<ActionCapability> fromBitmask(int mask) {
        EnumSet<ActionCapability> set = EnumSet.noneOf(ActionCapability.class);
        for (ActionCapability cap : values()) {
            if ((mask & cap.bitmask) != 0) {
                set.add(cap);
            }
        }
        return Collections.unmodifiableSet(set);
    }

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
