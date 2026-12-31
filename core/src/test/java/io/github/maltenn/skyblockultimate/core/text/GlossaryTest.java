package io.github.maltenn.skyblockultimate.core.text;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GlossaryTest {
    @TempDir Path folder;
    private final List<String> problems = new ArrayList<>();

    private GlossaryStore store(String language) {
        var store = new GlossaryStore(folder, Runnable::run, problems::add);
        store.language(language);
        store.activate();
        return store;
    }

    private static void shows(GlossaryStore store, String english, String own) {
        assertEquals(own, store.plain(Place.LINES, english));
    }

    @Test void wholeLinesInGerman() {
        var store = store("de_at");
        shows(store, "Click to view details!", "Klick: Details ansehen");
        shows(store, "  Shift Right-click to move all! ", "  Shift-Rechtsklick: alle verschieben ");
        shows(store, "a LEGENDARY DUNGEON SWORD a", "a LEGENDÄR · SCHWERT · DUNGEON a");
        shows(store, "EPIC", "EPISCH");
        shows(store, "Health: +100", "Leben: +100");
        shows(store, "+5\uE012 Health", "+5\uE012 Leben");
        shows(store, "Rarity: EPIC", "Seltenheit: EPISCH");
        shows(store, "Buy price: 1,234.5 coins", "Kaufpreis: 1,234.5 Coins");
        shows(store, "7d Avg. price: 12.3k coins", "Schnitt 7 Tage: 12.3k Coins");
        shows(store, "Requires Copper Ingot Collection VII!", "Benötigt Sammlung Copper Ingot VII!");
        assertEquals("Zurück", store.plain(Place.NAMES, "Go Back"));
        assertEquals("[NPC] Mort: Viel Glück.", store.plain(Place.CHAT, "[NPC] Mort: Good luck."));
        assertEquals(List.of(), problems);
    }

    @Test void sentencesNamesAndPeopleStayAsTheyAre() {
        var store = store("de_de");
        for (String line : new String[] {"Increases your Health by 5", "Hold Click to view details!", "+5 more Health", "Epic",
                "Click to view the abyss!", "Requires Copper Ingot Collection soon!", "Enchanted Diamond", "", "  "}) {
            shows(store, line, line);
        }
        // Menu buttons are only names, and what a player writes is never a phrase.
        shows(store, "Go Back", "Go Back");
        assertEquals("[MVP+] Ash: Good luck.", store.plain(Place.CHAT, "[MVP+] Ash: Good luck."));
        assertEquals("Click to view!", store.plain(Place.CHAT, "Click to view!"));
        var none = store("en_us");
        assertFalse(none.enabled());
        shows(none, "Click to view details!", "Click to view details!");
    }

    @Test void theOwnFileComesFirstAndOtherLanguagesWork() throws Exception {
        Files.writeString(folder.resolve("de.txt"), "\uFEFF# mine\n[button]\nclick = Klick mal\n[lines]\nMana = Mana!\nno equals\n");
        var store = store("de_de");
        shows(store, "Click to open!", "Klick mal: öffnen");
        shows(store, "Mana", "Mana!");
        assertEquals(List.of("de.txt: Line 6 is not \"English = your words\""), problems);

        store.add("Go Back", "Heim");
        store.add("Go Back", "Nach Hause");
        assertEquals("Nach Hause", store.plain(Place.NAMES, "Go Back"));
        shows(store, "Click to open!", "Klick mal: öffnen");
        String file = Files.readString(folder.resolve("de.txt"));
        assertTrue(file.contains("no equals") && !file.contains("Heim"), "keeps what the player wrote: " + file);
        assertTrue(store.remove("Go Back"));
        assertFalse(store.remove("Go Back"));
        assertEquals("Zurück", store.plain(Place.NAMES, "Go Back"));

        store.language("pl_pl");
        assertEquals(0, store.status().bundled());
        store.add("Level {n} of {text}", "Poziom {n}: {text}");
        shows(store, "Level 5 of Mining", "Poziom 5: Mining");
        assertEquals(1, store.status().own());
        for (String[] bad : new String[][] {{"a {n} b {n}", "x"}, {"a", "{n}"}, {"", "b"}, {"a", "§cb"}, {"a", "x".repeat(201)}}) {
            assertThrows(IllegalArgumentException.class, () -> store.add(bad[0], bad[1]), bad[0]);
        }
        assertEquals(1, store.status().own());
    }

    @Test void oldEncodingsAndOddLanguageNamesDoNoHarm() throws Exception {
        Files.write(folder.resolve("fr.txt"), "[lines]\nCost = Co\u00fbt!".getBytes(StandardCharsets.ISO_8859_1));
        assertTrue(store("fr_fr").plain(Place.LINES, "Cost").startsWith("Co"));
        assertFalse(store("../evil").enabled());
    }

    @Test void changesAreToldAndTurningOffEndsIt() {
        var store = new GlossaryStore(folder, Runnable::run, problems::add);
        int[] told = {0};
        store.onRefresh(() -> told[0]++);
        store.language("es_mx");
        assertEquals(0, told[0]);
        var on = store.activate();
        shows(store, "Click to open!", "Clic: abrir");
        store.language("es_es");
        assertEquals(1, told[0], "the same words");
        store.language("fr_ca");
        shows(store, "Click to open!", "Clic : ouvrir");
        on.close();
        assertEquals(3, told[0]);
        shows(store, "Click to open!", "Click to open!");
    }
}
