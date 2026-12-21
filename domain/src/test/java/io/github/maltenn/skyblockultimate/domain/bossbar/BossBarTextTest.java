package io.github.maltenn.skyblockultimate.domain.bossbar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.github.maltenn.skyblockultimate.domain.bossbar.BossBarText.Shown;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import org.junit.jupiter.api.Test;

class BossBarTextTest {
    private final PatternCatalog catalog = new PatternCatalog();

    BossBarTextTest() {
        BossBarText.register(catalog);
    }

    private Shown read(String name) {
        return BossBarText.read(catalog, name);
    }

    @Test
    void miningEventsGetShortWords() {
        assertEquals(new Shown("2x Powder", "6:34"), read("PASSIVE EVENT 2X POWDER RUNNING FOR 06:34"));
        assertEquals(new Shown("Gone with the Wind", "0:09"), read("PASSIVE EVENT GONE WITH THE WIND RUNNING FOR 00:09"));
        assertEquals(new Shown("Raffle, Divan's Gateway", "1:06"), read("EVENT RAFFLE ACTIVE IN DIVAN'S GATEWAY for 01:06"));
        assertEquals(new Shown("Better Together", "12:01"), read("PASSIVE EVENT BETTER TOGETHER RUNNING FOR 12:01"));
    }

    @Test
    void unknownNamesKeepHypixelsWords() {
        assertEquals(new Shown("The Watcher", ""), read("The Watcher"));
        assertEquals(new Shown("PASSIVE EVENT SOMETHING NEW", ""), read("PASSIVE EVENT SOMETHING NEW"));
    }
}
