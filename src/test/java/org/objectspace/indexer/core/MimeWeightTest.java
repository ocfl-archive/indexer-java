package org.objectspace.indexer.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MimeWeightTest {

    @Test
    @DisplayName("Should sort MimeWeights in descending order of priority")
    void testSorting() {
        MimeWeight low = new MimeWeight("^application/octet-stream$", 1);
        MimeWeight mid = new MimeWeight("^text/plain$", 50);
        MimeWeight high = new MimeWeight("^application/pdf$", 100);

        List<MimeWeight> list = new ArrayList<>(List.of(low, high, mid));
        Collections.sort(list);

        assertThat(list).containsExactly(high, mid, low);
    }

    @Test
    @DisplayName("Should correctly match MIME regex patterns")
    void testMatching() {
        MimeWeight mw = new MimeWeight("^image/(jpeg|png)$", 80);
        assertThat(mw.matches("image/png")).isTrue();
        assertThat(mw.matches("image/jpeg")).isTrue();
        assertThat(mw.matches("image/gif")).isFalse();
        assertThat(mw.matches("application/json")).isFalse();
    }
}
