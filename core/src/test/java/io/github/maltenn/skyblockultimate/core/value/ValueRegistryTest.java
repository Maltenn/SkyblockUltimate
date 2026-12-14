package io.github.maltenn.skyblockultimate.core.value;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ValueRegistryTest {
    private static final ValueKey<Long> PURSE = ValueKey.of("skyblock.purse", Long.class);

    private ValueRegistry values;

    @BeforeEach
    void setUp() {
        ClientThread thread = new ClientThread();
        thread.bindToCurrentThread();
        values = new ValueRegistry(thread);
    }

    @Test
    void observersSeeChangesOnlyAndAbsenceWhenWithdrawn() {
        List<Optional<Long>> seen = new ArrayList<>();
        Subscription observing = values.observe(PURSE, seen::add);
        ValuePublisher<Long> purse = values.publish(PURSE);

        purse.set(100L);
        purse.set(100L);
        purse.set(250L);
        assertEquals(Optional.of(250L), values.get(PURSE));
        assertEquals(Optional.of(250L), values.get(Id.of("skyblock.purse")));
        assertEquals(Set.of(PURSE.id()), values.published());

        purse.close();
        assertEquals(List.of(Optional.of(100L), Optional.of(250L), Optional.empty()), seen);
        assertTrue(values.get(PURSE).isEmpty());
        assertTrue(values.published().isEmpty());

        observing.close();
        values.publish(PURSE).set(1L);
        assertEquals(3, seen.size());
    }

    @Test
    void oneIdHasOnePublisherAndOneType() {
        ValuePublisher<Long> first = values.publish(PURSE);
        assertThrows(IllegalStateException.class, () -> values.publish(PURSE));
        assertThrows(IllegalArgumentException.class,
                () -> values.observe(ValueKey.of("skyblock.purse", String.class), v -> { }));
        first.close();
        assertThrows(IllegalStateException.class, () -> first.set(1L));
        values.publish(PURSE);
    }
}
