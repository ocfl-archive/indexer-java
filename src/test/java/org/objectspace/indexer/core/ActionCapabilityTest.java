package org.objectspace.indexer.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActionCapabilityTest {

    @Test
    @DisplayName("Should convert bitmasks and string tokens properly")
    void testBitmasksAndTokens() {
        assertThat(ActionCapability.fromString("ACTFILE")).isEqualTo(ActionCapability.ACTFILE);
        assertThat(ActionCapability.fromString("ACTSTREAM")).isEqualTo(ActionCapability.ACTSTREAM);
        assertThat(ActionCapability.fromString("acthead")).isEqualTo(ActionCapability.ACTHEAD);

        assertThatThrownBy(() -> ActionCapability.fromString("INVALID"))
                .isInstanceOf(IllegalArgumentException.class);

        Set<ActionCapability> caps = ActionCapability.fromBitmask(1 | 16); // ACTFILE | ACTSTREAM
        assertThat(caps).containsExactlyInAnyOrder(ActionCapability.ACTFILE, ActionCapability.ACTSTREAM);

        int mask = ActionCapability.toBitmask(caps);
        assertThat(mask).isEqualTo(17);
    }
}
