package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.text.Glossary;
import io.github.maltenn.skyblockultimate.core.text.Glossary.Place;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Every English phrase of our language files was seen in a live recording, and says how much of the menus they reach. */
class GlossaryProofTest {
    private static final List<String> LANGUAGES = List.of("de", "es", "fr");
    /** Read live by a reference mod instead (SkyHanni ChatFilter.kt, Skyblocker AbilityFilter.java; item rarities of NotEnoughUpdates-REPO). */
    private static final Set<String> ELSEWHERE = Set.of("You can't use this while in combat!",
            "You are sending commands too fast! Please slow down.", "Please wait a few seconds between refreshing!",
            "This ability is on cooldown for {n}.", "VERY SPECIAL", "MYTHIC");

    private static final Set<String> lore = new HashSet<>();
    private static final Set<String> names = new HashSet<>();
    private static final Set<String> chat = new HashSet<>();
    private static final List<List<String>> icons = new ArrayList<>();

    @BeforeAll static void read() {
        Set<Object> known = new HashSet<>();
        for (String name : List.of("2026-12-14-guide-1.jsonl", "2026-12-14-guide-2.jsonl", "2026-12-14-menus.jsonl.gz",
                "2026-12-29-f5-solo-mage.jsonl.gz")) {
            for (var timed : Recording.read(java.nio.file.Path.of("src/test/resources/recordings/live", name)).facts()) {
                if (timed.fact() instanceof Facts.Chat line && !line.actionBar()) chat.add(line.text().plain().strip());
                if (!(timed.fact() instanceof Facts.MenuContents menu)) continue;
                for (var item : menu.items()) {
                    var lines = item.lore().stream().map(line -> line.plain().strip()).toList();
                    names.add(item.name().plain().strip());
                    if (lines.isEmpty() || !known.add(List.of(item.name().plain(), lines))) continue;
                    lore.addAll(lines);
                    icons.add(lines);
                }
            }
        }
    }

    private static String file(String language) throws IOException {
        try (var in = Glossary.class.getResourceAsStream("/skyblockultimate/languages/" + language + ".txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Glossary glossary(String language) throws IOException {
        return Glossary.read(file(language), problem -> fail(language + ": " + problem));
    }

    /** English phrases by heading, in order. */
    private static Map<String, List<String>> english(Glossary glossary) {
        var found = new LinkedHashMap<String, List<String>>();
        glossary.headings().stream().sorted().forEach(heading -> found.put(heading, glossary.english(heading)));
        return found;
    }

    @Test void theLanguagesTranslateTheSamePhrases() throws IOException {
        var first = english(glossary(LANGUAGES.getFirst()));
        for (String language : LANGUAGES) {
            var phrases = english(glossary(language));
            assertEquals(first, phrases, language);
            phrases.forEach((heading, texts) -> assertEquals(texts.size(), Set.copyOf(texts).size(), language + " twice in " + heading));
        }
    }

    @Test void everyPhraseWasSeenInTheGame() throws IOException {
        var glossary = glossary("de");
        var lists = new StringBuilder();
        for (String heading : List.of("button", "action", "rarity", "type", "stat", "label", "value", "tier")) {
            lists.append('[').append(heading).append("]\n");
            glossary.english(heading).forEach(word -> lists.append(word).append(" = x\n"));
        }
        var unseen = new ArrayList<String>();
        for (String phrase : glossary.english("lines")) {
            var alone = Glossary.read(lists + "[lines]\n" + phrase + " = x", problem -> fail(problem));
            if (lore.stream().allMatch(line -> alone.line(Place.LINES, line).isEmpty())) unseen.add(phrase);
        }
        for (String phrase : glossary.english("names")) if (!names.contains(phrase)) unseen.add(phrase);
        for (String phrase : glossary.english("chat")) {
            var alone = Glossary.read("[chat]\n" + phrase + " = x", problem -> fail(problem));
            if (chat.stream().allMatch(line -> alone.line(Place.CHAT, line).isEmpty())) unseen.add(phrase);
        }
        for (String phrase : glossary.english("npc")) if (!chat.contains("[NPC] Mort: " + phrase)) unseen.add(phrase);
        for (String word : glossary.english("button")) words(unseen, word, "(?i)^" + Pattern.quote(word) + "\\b");
        for (String word : glossary.english("action")) words(unseen, word, "(?i)click (to|for) " + Pattern.quote(word) + "!?$");
        for (String word : glossary.english("rarity")) words(unseen, word, "^" + word + "\\b");
        for (String word : glossary.english("type")) words(unseen, word, "[A-Z] " + word + "( a)?$");
        for (String word : glossary.english("stat")) words(unseen, word, "(^|\\W)" + word + "(:|$)");
        for (String word : glossary.english("label")) words(unseen, word, "^\\W*" + word + ":");
        for (String word : glossary.english("value")) words(unseen, word, ": " + word + "$");
        unseen.removeAll(ELSEWHERE);
        assertEquals(List.of(), unseen);
    }

    private static void words(List<String> unseen, String word, String pattern) {
        var regex = Pattern.compile(pattern);
        if (lore.stream().noneMatch(line -> regex.matcher(line).find())) unseen.add(word);
    }

    /** The reach is written down in docs/languages.md. It may grow, not shrink. */
    @Test void reachesAGoodPartOfTheMenus() throws IOException {
        for (String language : LANGUAGES) {
            var glossary = glossary(language);
            int lines = 0, own = 0, touched = 0, clicks = 0, clicksOwn = 0;
            for (var icon : icons) {
                boolean any = false;
                for (String line : icon) {
                    if (line.isBlank()) continue;
                    boolean shown = !glossary.line(Place.LINES, line).isEmpty();
                    lines++;
                    any |= shown;
                    if (shown) own++;
                    if (line.toLowerCase(Locale.ROOT).matches(".*click (to|for) .*!")) {
                        clicks++;
                        if (shown) clicksOwn++;
                    }
                }
                if (any) touched++;
            }
            System.out.printf(Locale.ROOT, "%s: %d phrases, %d of %d lines (%d%%), %d%% of %d icons, %d%% of click hints%n", language,
                    glossary.size(), own, lines, 100 * own / lines, 100 * touched / icons.size(), icons.size(), 100 * clicksOwn / clicks);
            assertTrue(100 * own / lines >= 25, language);
            assertTrue(100 * clicksOwn / clicks >= 85, language);
        }
    }
}
