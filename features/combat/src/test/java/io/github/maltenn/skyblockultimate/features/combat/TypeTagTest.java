package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.features.combat.TypeTag.Options;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class TypeTagTest {
    private static final Options LONG = new Options(false, false, Map.of());
    private static final String ZOMBIE = "[Lv1] \uE084 Graveyard Zombie 100/100❤";
    private final Set<Integer> unknown = new HashSet<>();

    private static Tag tag(String text) {
        return new Tag(1, text, List.of(new Span(text, 0xFFFFFF, false)));
    }

    private static String plain(List<Span> spans) {
        return spans.stream().map(Span::text).collect(Collectors.joining());
    }

    private String rewrite(String text, Options options) {
        return plain(TypeTag.rewrite(tag(text), options, unknown).orElseThrow().spans());
    }

    /** Both stacks are from the F5 run of 2026-12-29. */
    @Test
    void aLineAboveTheNameHidesNoTypes() {
        var types = java.util.List.of(MobType.HUMANOID, MobType.SUBTERRANEAN);
        assertEquals(types, TypeTag.types(java.util.List.of("MINIBOSS", "\uE07B\uE083 Angry Archaeologist 5.7M❤")));
        assertEquals(java.util.List.of(MobType.HUMANOID, MobType.ARCANE),
                TypeTag.types(java.util.List.of("This Orb you see, is Thorn, or what is left of him.", "BOSS", "\uE07B\uE073 Livid 7M❤")));
        assertEquals(java.util.List.of(), TypeTag.types(java.util.List.of()));
    }

    @Test
    void optionsAndMerging() {
        assertEquals("[Lv1] Undead Graveyard Zombie 100/100❤", rewrite(ZOMBIE, LONG));
        assertEquals("[Lv1] Und Graveyard Zombie 100/100❤", rewrite(ZOMBIE, new Options(true, false, Map.of())));
        assertEquals("[Lv1] \uE084Undead Graveyard Zombie 100/100❤",
                rewrite(ZOMBIE, new Options(false, true, Map.of())));
        var custom = new Options(false, false, Map.of(MobType.UNDEAD, 123));
        assertEquals(new Span("Undead", 123, false),
                TypeTag.rewrite(tag(ZOMBIE), custom, unknown).orElseThrow().spans().get(1));
    }

    @Test
    void minosPreservesStylesAndStat() {
        for (String name : List.of("Empyrean King Minos ", "Minos ")) {
            var spans = List.of(new Span("[", 0x555555, false), new Span("Lv1250", 0xAAAAAA, false),
                    new Span("] ", 0x555555, false), new Span("\uE07E", 0x00AA00, false),
                    new Span("\uE07B", 0xFFFF55, false), new Span("\uE077", 0xFF55FF, false),
                    new Span(" ", 0xFFFFFF, false), new Span(name, 0x00AA00, false),
                    new Span("100M", 0x55FF55, false), new Span("/", 0xFFFFFF, false),
                    new Span("100M", 0x55FF55, false), new Span("❤ ", 0xFF5555, false),
                    new Span("\uE01A", 0x55FFFF, false));
            var input = new Tag(1, plain(spans), spans);
            var out = TypeTag.rewrite(input, LONG, unknown).orElseThrow().spans();
            boolean shortNames = name.startsWith("Empyrean");
            assertEquals(spans.subList(0, 3), out.subList(0, 3));
            assertEquals(new Span(shortNames ? "Myth" : "Mythological", 0x00AA00, false), out.get(3));
            assertEquals(new Span(shortNames ? "Hum" : "Humanoid", 0xFFFF55, false), out.get(5));
            assertEquals(new Span(shortNames ? "Elus" : "Elusive", 0xFF55FF, false), out.get(7));
            assertEquals(spans.subList(6, spans.size()), out.subList(8, out.size()));
            assertEquals(List.of(MobType.MYTHOLOGICAL, MobType.HUMANOID, MobType.ELUSIVE),
                    TypeTag.types(input.plain()));
        }
        assertTrue(unknown.isEmpty());
    }

    @Test
    void unknownAndBrackets() {
        assertEquals("[Lv1] Shielded Timid Humanoid Throwpo's Green Jerry 3 Hits",
                rewrite("[Lv1] \uE080\uE088\uE07B Throwpo's Green Jerry 3 Hits", LONG));
        assertTrue(unknown.isEmpty());
        assertEquals("[Lv1] Shielded \uE08A Humanoid Jerry 3 Hits",
                rewrite("[Lv1] \uE080\uE08A\uE07B Jerry 3 Hits", LONG));
        assertEquals(Set.of(0xE08A), unknown);
        assertEquals("﴾ Humanoid Arcane Livid 7M❤ ﴿", rewrite("﴾ \uE07B\uE073 Livid 7M❤ ﴿", LONG));
        assertTrue(TypeTag.rewrite(tag("\uE089☃ Mystery"), LONG, unknown).isEmpty());
        assertEquals(Set.of(0xE08A, 0xE089, (int) '☃'), unknown);
    }

    @Test
    void openTypesAreMarkedAndGiveWayToTheName() {
        var open = new Options(false, false, Map.of(), Set.of(MobType.UNDEAD));
        assertEquals("[Lv1] Undead (new) Graveyard Zombie 100/100❤", rewrite(ZOMBIE, open));
        assertEquals("[Lv1] Undead (new) Skeletal Bones 1/1❤", rewrite("[Lv1] \uE084\uE081 Bones 1/1❤", open));
        String longName = "[Lv100] \uE084 " + "A".repeat(36) + " 100/100❤";
        assertTrue(rewrite(longName, open).contains(" Und (new) "));
        // No room for the mark even beside the short name: the tag stays as it is without the mark.
        String full = "[Lv100] \uE084 " + "A".repeat(44) + " 1/1\u2764";
        assertEquals(rewrite(full, new Options(false, false, Map.of())), rewrite(full, open));
        assertTrue(rewrite(full, open).contains(" Undead A"), rewrite(full, open));
    }

    @Test
    void budgetsNeverTruncate() {
        var keep = new Options(false, true, Map.of());
        assertEquals("Und " + "x".repeat(60), rewrite("\uE084 " + "x".repeat(60), keep));
        assertTrue(TypeTag.rewrite(tag("\uE084 " + "x".repeat(61)), keep, unknown).isEmpty());
        String text = "\uE084\uE078 " + "x".repeat(13);
        var spans = IntStream.range(0, text.length()).mapToObj(i ->
                new Span(text.substring(i, i + 1), i, false)).toList();
        assertTrue(TypeTag.rewrite(new Tag(1, text, spans), keep, unknown).isEmpty());
    }

    @Test
    void untouched() {
        for (String text : List.of("[Lv10] ⚓♃ aCorrupted Sea Guardiana 4,250/5,000",
                "[Lv90] Zombie 2,000/2,000❤", "☠ Voidgloom Seraph 15M❤", "1,234,567")) {
            assertTrue(TypeTag.rewrite(tag(text), LONG, unknown).isEmpty());
        }
    }
}
