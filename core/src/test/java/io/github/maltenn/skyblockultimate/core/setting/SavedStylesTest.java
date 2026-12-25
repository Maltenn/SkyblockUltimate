package io.github.maltenn.skyblockultimate.core.setting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SavedStylesTest {
    @TempDir
    Path folder;
    private final List<String> problems = new ArrayList<>();
    private SavedStyles styles;

    @BeforeEach
    void open() {
        styles = new SavedStyles(folder.resolve("styles.json"), Runnable::run, problems::add);
    }

    private List<String> names() {
        return styles.entries().stream().map(SavedStyles.Entry::name).toList();
    }

    @Test
    void namesStayApartAndSurviveARestart() {
        styles.add("Farm", "SBU1-a");
        styles.add("farm", "SBU1-b");
        styles.add("", "SBU1-c");
        styles.add("§cA name that is far too long", "SBU1-d");
        assertEquals(List.of("Farm", "farm 2", "My style", "cA name that is far"), names());
        var before = styles.entries();
        open();
        assertEquals(before, styles.entries());
        assertEquals(List.of(), problems);
    }

    @Test
    void renamesRemovesAndPutsBack() {
        var farm = styles.add("Farm", "SBU1-a").orElseThrow();
        styles.add("Mine", "SBU1-b");
        var renamed = styles.rename(farm, "Mine");
        assertEquals(List.of("Mine 2", "Mine"), names());
        assertEquals(renamed, styles.rename(renamed, "  "), "an empty name changes nothing");
        int at = styles.remove(renamed);
        assertEquals(List.of("Mine"), names());
        styles.restore(renamed, at);
        assertEquals(List.of("Mine 2", "Mine"), names());
    }

    @Test
    void keepsOneLastMixUntilItIsNamed() {
        styles.add("Farm", "SBU1-a");
        styles.keepLast("SBU1-a");
        assertEquals(List.of("Farm"), names(), "it is saved already");
        styles.keepLast("SBU1-b");
        styles.keepLast("SBU1-c");
        assertEquals(List.of("Last mix", "Farm"), names());
        assertEquals("SBU1-c", styles.entries().getFirst().code());
        styles.rename(styles.entries().getFirst(), "Better");
        styles.keepLast("SBU1-d");
        assertEquals(List.of("Last mix", "Better", "Farm"), names());
    }

    @Test
    void hasAnEnd() {
        for (int i = 0; i < SavedStyles.MOST + 4; i++) {
            styles.add("Style", "SBU1-" + i);
        }
        styles.keepLast("SBU1-x");
        assertEquals(SavedStyles.MOST, styles.entries().size());
        open();
        assertEquals(SavedStyles.MOST, styles.entries().size());
    }

    @Test
    void aBrokenFileFallsBackToTheOneBefore() throws IOException {
        styles.add("Farm", "SBU1-a");
        styles.add("Mine", "SBU1-b");
        Files.writeString(folder.resolve("styles.json"), "{\"version\": 1, \"sty");
        open();
        assertEquals(List.of("Farm"), names());
    }

    @Test
    void aRequestIsReadOnceAndAlwaysTakenAway() throws IOException {
        Path file = folder.resolve("style-request.json");
        assertEquals(Optional.empty(), StyleRequest.take(file, problems::add));
        assertTrue(problems.isEmpty());
        Files.writeString(file, "{\"version\": 1, \"id\": \"x1\", \"code\": \"SBU1-a\"}");
        assertEquals(Optional.of(new StyleRequest("x1", "SBU1-a")), StyleRequest.take(file, problems::add));
        assertFalse(Files.exists(file));
        for (String bad : List.of("", "[]", "{\"version\": 2, \"id\": \"a\", \"code\": \"b\"}", "{\"version\": 1}",
                "{\"version\": 1, \"id\": \"\", \"code\": \"b\"}", " ".repeat(9000))) {
            Files.writeString(file, bad);
            assertEquals(Optional.empty(), StyleRequest.take(file, problems::add));
            assertFalse(Files.exists(file));
        }
        assertEquals(6, problems.size());
    }

    @Test
    void aNamedLastMixCostsNoStyleOfAFullList() {
        for (int i = 0; i < SavedStyles.MOST; i++) {
            styles.add("Style", "SBU1-" + i);
        }
        styles.keepLast("SBU1-x");
        styles.rename(styles.entries().getFirst(), "Named");
        styles.keepLast("SBU1-y");
        var before = styles.entries();
        open();
        assertEquals(before, styles.entries(), "the newest style must not be gone after a restart");
    }

    @Test
    void aNameIsNeverCutInsideACharacter() {
        styles.add("a" + "\uD83C\uDF3B".repeat(15), "SBU1-a");
        styles.add("a" + "\uD83C\uDF3B".repeat(15), "SBU1-b");
        var before = styles.entries();
        for (String name : names()) {
            assertTrue(name.length() <= SavedStyles.NAME_LENGTH);
            assertTrue(name.codePoints().noneMatch(c -> Character.getType(c) == Character.SURROGATE), name);
        }
        open();
        assertEquals(before, styles.entries());
    }

    @Test
    void oddFilesAreAnEmptyListAndOneBrokenStyleCostsOnlyItself() throws IOException {
        Path file = folder.resolve("styles.json");
        for (String bad : List.of("", "null", "[]", "{}", "{\"version\": 2, \"styles\": []}", "{\"version\": 1, \"styles\": {}}")) {
            Files.writeString(file, bad);
            open();
            assertEquals(List.of(), names(), bad);
        }
        Files.writeString(file, """
                {"version": 1, "styles": [{"name": "A", "code": "1"}, {"name": "§\u0007", "code": "2"}, {"name": "B"}, 7,
                  {"name": "C", "code": "3", "last": true}]}""");
        open();
        assertEquals(List.of("A", "C"), names());
    }

    @Test
    void anotherLookKeepsNameAndPlace() {
        var farm = styles.add("Farm", "SBU1-a").orElseThrow();
        styles.add("Mine", "SBU1-b");
        var better = styles.replace(farm, "SBU1-c");
        assertEquals(List.of("Farm", "Mine"), names());
        assertEquals("SBU1-c", styles.entries().getFirst().code());
        assertEquals(farm, styles.replace(farm, "SBU1-d"), "it is not in the list any more");
        assertEquals(-1, styles.remove(farm));
        assertEquals(0, styles.remove(better));
    }

    @Test
    void stylesFromANewerVersionAreKept() throws IOException {
        Path file = folder.resolve("styles.json");
        Files.writeString(file, "{\"version\":2,\"styles\":\"new\"}");
        open();
        styles.add("Farm", "SBU1-a");
        styles.add("Mine", "SBU1-b");
        assertEquals("{\"version\":2,\"styles\":\"new\"}", Files.readString(folder.resolve("styles.json.broken")));
        open();
        assertEquals(List.of("Farm", "Mine"), names());
    }

    @Test
    void aFailedSaveIsWrittenWithTheNext() throws IOException {
        Path blocked = Files.createDirectory(folder.resolve("styles.json.tmp"));
        styles.add("Farm", "SBU1-a");
        assertEquals(1, problems.size());
        Files.delete(blocked);
        styles.add("Mine", "SBU1-b");
        open();
        assertEquals(List.of("Farm", "Mine"), names());
    }
}
