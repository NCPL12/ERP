package com.ncpl.sales.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class OpenedStateTest {

    private static Map<String, String> order(String... idAndQty) {
        Map<String, String> rows = new LinkedHashMap<>();
        rows.put("", OpenedState.row("PO-1", 100.0));
        for (int i = 0; i < idAndQty.length; i += 2) {
            rows.put(idAndQty[i], OpenedState.row("item", idAndQty[i + 1], null));
        }
        return rows;
    }

    @Test void refusesOnlyWhenSomeoneElseChangedTheOrder() {
        String opened = OpenedState.encode(order("A", "1", "B", "2"));
        List<String> both = Arrays.asList("A", "B", "", null);

        assertThat(OpenedState.changed(opened, order("A", "1", "B", "2"), both)).isFalse();
        // someone added items (the "same 10 items" case) or altered one
        assertThat(OpenedState.changed(opened, order("A", "1", "B", "2", "C", "3"), both)).isTrue();
        assertThat(OpenedState.changed(opened, order("A", "1", "B", "5"), both)).isTrue();
        // deleted on this screen: gone and not submitted
        assertThat(OpenedState.changed(opened, order("A", "1"), Arrays.asList("A"))).isFalse();
        // deleted by someone else: this update would bring it back
        assertThat(OpenedState.changed(opened, order("A", "1"), both)).isTrue();
        // new orders carry no state
        assertThat(OpenedState.changed("", order("A", "1"), Collections.emptyList())).isFalse();
    }
}
