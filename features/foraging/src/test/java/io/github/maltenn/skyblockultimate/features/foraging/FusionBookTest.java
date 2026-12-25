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

    @Test void recipesKeepTheSmallestResult() {
        var book = new FusionBook();
        var bat = new Input(new Icon(1, "Bat", OptionalLong.of(9)), 5);
        var bolt = new Input(new Icon(2, "Bolt", OptionalLong.empty()), 2);
        assertTrue(book.learn(new Plan(List.of(bat, bolt), Optional.of(new Output("Condor", true)))));
        book.learn(new Plan(List.of(bolt, bat), Optional.of(new Output("Condor", false))));
        assertEquals(1, book.recipes().size());
        assertEquals(0, book.recipes().iterator().next().count());
        var none = new FusionPlan.Value(OptionalLong.empty(), OptionalLong.empty(), "");
        for (int count : new int[] {4, 2, 4}) book.log(List.of(bat, bolt), "Condor", count, none);
        assertEquals(1, book.recipes().size());
        var labels = new HashMap<>(book.encode());
        var saved = FusionBook.decode(k -> Optional.ofNullable(labels.get(k)));
        assertEquals(2, saved.recipe(List.of(bolt, bat), "Condor").orElseThrow().count());
        assertEquals(labels, saved.encode());
        labels.put("recipes", "x|Condor|5=Bat\n1|Condor|5\n1|Condor|0=Bat\n1||5=Bat\n|\n1|Condor|5=Bat");
        assertEquals(1, FusionBook.decode(k -> Optional.ofNullable(labels.get(k))).recipes().size());
        labels.remove("recipes");
        assertEquals(3, FusionBook.decode(k -> Optional.ofNullable(labels.get(k))).total().fusions);
    }

    @Test void oldestRecipeGoesFirst() {
        var book = new FusionBook();
        for (int i = 0; i < 301; i++) {
            book.learn(new Plan(List.of(new Input(new Icon(1, "Bat", OptionalLong.empty()), 5)),
                    Optional.of(new Output("Bolt" + i, false))));
        }
        assertEquals(300, book.recipes().size());
        assertEquals("Bolt1", book.recipes().iterator().next().output());
    }
}
