package com.gathin.tvhome;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** Plain JVM tests for which tiles count as newly installed on TileTV's home. */
public class TileNewTest {

    private static final List<String> NO_DOCK = Collections.emptyList();

    private static Map<String, Integer> ranks(String... keys) {
        return Order.ranks(new Order(Order.dockKey(NO_DOCK), Arrays.asList(keys)), NO_DOCK);
    }

    @Test
    public void nothingIsNewBeforeAnOrderIsSaved() {
        // The first time Home is built there is no saved order: every app would be "new".
        assertTrue(TileNew.arrived(Collections.emptyMap(), Arrays.asList("a/.A", "b/.B")).isEmpty());
    }

    @Test
    public void anAppTheSavedOrderHasNoPlaceForHasArrived() {
        assertEquals(Collections.singletonList("c/.C"),
                TileNew.arrived(ranks("b/.B", "a/.A"), Arrays.asList("b/.B", "a/.A", "c/.C")));
    }

    @Test
    public void arrivalsKeepTheOrderTheyAreGivenIn() {
        assertEquals(Arrays.asList("d/.D", "c/.C"),
                TileNew.arrived(ranks("a/.A"), Arrays.asList("a/.A", "d/.D", "c/.C")));
    }

    @Test
    public void anAppThatCameBackToItsPlaceIsNotNew() {
        // b was away (disabled, or its storage not mounted yet) and is back: the saved order still has its place.
        assertTrue(TileNew.arrived(ranks("a/.A", "b/.B", "c/.C"), Arrays.asList("a/.A", "b/.B", "c/.C")).isEmpty());
    }
}
