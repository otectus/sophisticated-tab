package dev.otectus.sophisticatedtab.client.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BackpackAliasDeduplicatorTest {
    private static final UUID CONTENTS_1 = new UUID(1, 10);
    private static final UUID ENDPOINT_1 = new UUID(2, 10);
    private static final UUID ENDPOINT_2 = new UUID(2, 20);

    @Test
    void collapsesSameStackInstanceAcrossAccessoriesAndCuriosPreferringAccessories() {
        Object sharedStack = new Object();
        var curios = new BackpackAliasDeduplicator.Observation<>(
                sharedStack, new BackpackTarget("curios", "back", 0),
                Optional.of(CONTENTS_1), Optional.empty(), 111, "curios");
        var accessories = new BackpackAliasDeduplicator.Observation<>(
                sharedStack, new BackpackTarget("accessories", "back", 0),
                Optional.of(CONTENTS_1), Optional.empty(), 111, "accessories");

        var result = BackpackAliasDeduplicator.deduplicate(List.of(curios, accessories), true);
        assertEquals(1, result.size());
        assertEquals(new BackpackTarget("accessories", "back", 0), result.get(0).primary().target());
        assertTrue(result.get(0).aliasedTargets().contains(new BackpackTarget("curios", "back", 0)));
        assertTrue(result.get(0).aliasedTargets().contains(new BackpackTarget("accessories", "back", 0)));
        assertEquals(0, result.get(0).discoveryIndex());
    }

    @Test
    void collapsesUninitializedSameInstanceWithoutMintingUuid() {
        Object sharedUninitialized = new Object();
        var accessories = new BackpackAliasDeduplicator.Observation<>(
                sharedUninitialized, new BackpackTarget("accessories", "back", 0),
                Optional.empty(), Optional.empty(), 222, "a");
        var curios = new BackpackAliasDeduplicator.Observation<>(
                sharedUninitialized, new BackpackTarget("curios", "back", 0),
                Optional.empty(), Optional.empty(), 222, "c");

        var result = BackpackAliasDeduplicator.deduplicate(List.of(accessories, curios), false);
        assertEquals(1, result.size());
        assertTrue(result.get(0).primary().contentsUuid().isEmpty());
        assertEquals(2, result.get(0).aliasedTargets().size());
    }

    @Test
    void keepsBridgedBackBagAndIdenticalMainInventoryBagDistinct() {
        Object backStack = new Object();
        Object mainStack = new Object();
        var acc = new BackpackAliasDeduplicator.Observation<>(
                backStack, new BackpackTarget("accessories", "back", 0),
                Optional.empty(), Optional.empty(), 333, "acc");
        var curio = new BackpackAliasDeduplicator.Observation<>(
                backStack, new BackpackTarget("curios", "back", 0),
                Optional.empty(), Optional.empty(), 333, "curio");
        var main = new BackpackAliasDeduplicator.Observation<>(
                mainStack, new BackpackTarget("main", "", 0),
                Optional.empty(), Optional.empty(), 333, "main");

        var result = BackpackAliasDeduplicator.deduplicate(List.of(acc, curio, main), true);
        assertEquals(2, result.size());
        assertEquals("accessories", result.get(0).primary().target().handlerName());
        assertEquals("main", result.get(1).primary().target().handlerName());
    }

    @Test
    void keepsTwoLinkedEndpointsWithSameContentsUuidDistinct() {
        var left = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("main", "", 0),
                Optional.of(CONTENTS_1), Optional.of(ENDPOINT_1), 444, "left");
        var right = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("main", "", 1),
                Optional.of(CONTENTS_1), Optional.of(ENDPOINT_2), 445, "right");

        var result = BackpackAliasDeduplicator.deduplicate(List.of(left, right), true);
        assertEquals(2, result.size());
    }

    @Test
    void bridgeFallbackCollapsesCopiedStackOnlyWhenBridgeActive() {
        var acc = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("accessories", "back", 0),
                Optional.empty(), Optional.empty(), 555, "acc");
        var curio = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("curios", "back", 0),
                Optional.empty(), Optional.empty(), 555, "curio");

        assertEquals(1, BackpackAliasDeduplicator.deduplicate(List.of(acc, curio), true).size());
        assertEquals(2, BackpackAliasDeduplicator.deduplicate(List.of(acc, curio), false).size());
    }

    @Test
    void bridgeFallbackCollapsesRenamedCuriosAccessoriesSlotAliases() {
        var accCape = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("accessories", "cape", 0),
                Optional.of(CONTENTS_1), Optional.empty(), 666, "acc-cape");
        var curioBody = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("curios", "body", 0),
                Optional.of(CONTENTS_1), Optional.empty(), 666, "curio-body");

        var merged = BackpackAliasDeduplicator.deduplicate(List.of(curioBody, accCape), true);
        assertEquals(1, merged.size());
        assertEquals(new BackpackTarget("accessories", "cape", 0), merged.get(0).primary().target());
        assertEquals(2, merged.get(0).aliasedTargets().size());
        assertEquals(2, BackpackAliasDeduplicator.deduplicate(List.of(curioBody, accCape), false).size());

        // Distinct non-alias slots must remain separate even when bridge is active.
        var curioBack = new BackpackAliasDeduplicator.Observation<>(
                new Object(), new BackpackTarget("curios", "back", 0),
                Optional.of(CONTENTS_1), Optional.empty(), 666, "curio-back");
        assertEquals(2, BackpackAliasDeduplicator.deduplicate(List.of(accCape, curioBack), true).size());
    }
}
