package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.KloonColor.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import org.junit.jupiter.api.Test;

class KloonBookTest {
    @Test
    void separateProfilesRoundTrip() {
        var book = new KloonBook("junk|=RED,INVALID|a=BLUE|a=RED|b=PINK|c=RED=BLUE", "");
        assertFalse(book.finish("a", BLUE));
        assertTrue(book.finish("b", GREEN));
        assertEquals("=RED|a=RED,BLUE|b=GREEN,PINK", book.encodeDone());
        var saved = new KloonBook(book.encodeDone(), "");
        assertEquals(Set.of(RED), saved.done(""));
        assertEquals(Set.of(RED, BLUE), saved.done("a"));
        assertEquals(Set.of(GREEN, PINK), saved.done("b"));
        assertTrue(saved.done("c").isEmpty());
    }

    @Test
    void capturesOnlyOnceAndFileWins() {
        var book = new KloonBook("", "bad;RED@1,2;BLUE@NaN,70,0", Map.of());
        var feet = new Vec3(-.14, 70.18, .01);
        assertFalse(book.learn(RED, feet, "Wyld Woods"));
        assertTrue(book.learn(RED, feet, "West Village"));
        assertFalse(book.learn(RED, new Vec3(10, 70, 0), ""));
        assertEquals("RED@-0.1,70.2,0.0", book.encodeLearned());
        var file = KloonBook.csv(List.of("# ignored", "", "RED,bad,2,3,WIKI,note", "RED,0,70,0,RECORDED,",
                "BLUE,20,70,0,WIKI,example", "AQUA,2,3,4,OTHER,", "GREEN,NaN,5,4,WIKI,note"));
        assertEquals(2, file.size());
        var loaded = new KloonBook("", book.encodeLearned(), file);
        assertEquals(new Vec3(0, 70, 0), loaded.position(RED));
        assertFalse(loaded.learn(BLUE, feet, ""));
        assertEquals(RED, loaded.nearest(new Vec3(8, 70, 0), Set.of(), 8));
        assertNull(loaded.nearest(new Vec3(8.1, 70, 0), Set.of(), 8));
        assertEquals(BLUE, loaded.nearest(feet, Set.of(RED), 100));
    }
}
