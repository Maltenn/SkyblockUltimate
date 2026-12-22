package io.github.maltenn.skyblockultimate.features.foraging;

import static io.github.maltenn.skyblockultimate.features.foraging.FusionRead.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class FusionBookTest {
    @Test void limits() {
        var book = new FusionBook();
        for (int i = 0; i < 505; i++) {
            book.learn(new Plan(List.of(new Input(new Icon(1, "Bat" + i, OptionalLong.empty()), 5)), Optional.empty()));
        }
        assertEquals(500, book.size());
        book.learn(new Plan(List.of(new Input(new Icon(1, "Bat0", OptionalLong.empty()), 2)), Optional.empty()));
        assertEquals(2, book.required("SHARD_BAT0"));
        assertEquals(0, FusionBook.decode(k -> Optional.of("garbage")).size());
        assertEquals(0, FusionBook.decode(k -> Optional.empty()).total().fusions);
    }

    @Test void totalsAndDeltaPersistUntilRead() {
        var book = new FusionBook();
        var inputs = List.of(new Input(new Icon(1, "Bat", OptionalLong.empty()), 5));
        book.learn(new Plan(inputs, Optional.empty()));
        book.log(inputs, "Bolt", 2, new FusionPlan.Value(OptionalLong.of(15), OptionalLong.of(50), ""));
        book.doubleDrop();
        book.reset();
        book.log(List.of(), "Bolt", 1, new FusionPlan.Value(OptionalLong.empty(), OptionalLong.of(25), ""));
        assertEquals(1, book.session().fusions);
        var labels = book.encode();
        var saved = FusionBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertEquals(labels, saved.encode());
        assertEquals(0, saved.session().shards);
        assertEquals(2, saved.total().fusions);
        assertEquals(1, saved.total().unpriced);
        assertEquals(1, saved.total().unknownInputs);
        assertEquals(1, saved.total().reptiles);
        assertEquals(35, saved.total().made - saved.total().used);
        assertEquals(-5, saved.delta("SHARD_BAT"));
        assertEquals(3, saved.delta("SHARD_BOLT"));
        saved.boxRead("SHARD_BAT"::equals);
        assertEquals(-5, saved.delta("SHARD_BAT"));
        assertEquals(0, saved.delta("SHARD_BOLT"));
        saved.boxRead(id -> false);
        assertEquals(0, saved.delta("SHARD_BAT"));
    }
}
