package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Glint;
import io.github.maltenn.skyblockultimate.api.item.ItemLooks.Look;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemLookRegistryTest {
    private static final Look STICK = new Look(List.of(), Glint.ON, "stick");
    private static final Look COAL = new Look(List.of(), Glint.OFF, "coal");
    private final UUID account = UUID.randomUUID();
    private final List<String> problems = new ArrayList<>();
    @TempDir Path folder;

    private ItemLookRegistry open(UUID id) {
        var looks = new ItemLookRegistry(folder, Runnable::run, problems::add);
        looks.install(id, model -> true, prefix -> List.of());
        return looks;
    }

    @Test void eachAccountHasItsOwnLooks() {
        var looks = open(account);
        looks.show().set(Map.of("one", STICK));
        looks.install(UUID.randomUUID(), model -> true, prefix -> List.of());
        assertTrue(looks.saved().isEmpty());
        assertNull(looks.find("one"));
        looks.install(account, model -> true, prefix -> List.of());
        assertEquals(STICK, looks.find("one"));
        assertEquals(List.of(), problems);
    }

    @Test void aDamagedFileComesBackFromItsBackupOrIsReported() throws IOException {
        var looks = open(account).show();
        looks.set(Map.of("one", STICK));
        looks.set(Map.of("one", COAL));
        Path file = folder.resolve(account + ".json");
        String good = Files.readString(file);
        for (String bad : List.of("", "null", "{", "[]", "{\"version\":2}", good.replace("\"version\":2", "\"version\":3"),
                good.replace("OFF", "SPARKLE"), good.replace("\"one\"", "\" \""), good.replace("\"name\":[]", "\"name\":[null]"))) {
            Files.writeString(file, bad);
            assertEquals(Map.of("one", STICK), open(account).saved(), bad);
        }
        assertEquals(List.of(), problems);
        Files.writeString(folder.resolve(account + ".json.bak"), "{");
        assertTrue(open(account).saved().isEmpty());
        assertEquals(1, problems.size(), "looks that are gone are not gone quietly");
    }

    @Test void looksSeenLatelyAreLastAlsoAfterARestart() {
        var looks = open(account);
        var three = new LinkedHashMap<String, Look>();
        for (String id : List.of("a", "b", "c")) three.put(id, STICK);
        looks.show().set(three);
        assertEquals(STICK, looks.find("a"));
        assertNull(looks.find("unknown"));
        looks.flush();
        assertEquals(List.of("b", "c", "a"), List.copyOf(open(account).saved().keySet()));
    }

    @Test void anOldHandleNeitherWritesNorHidesTheNewOne() {
        var looks = open(account);
        var old = looks.show();
        var now = looks.show();
        now.set(Map.of("one", STICK));
        old.set(Map.of("one", COAL));
        old.close();
        assertEquals(STICK, looks.find("one"));
        now.close();
        assertNull(looks.find("one"), "off means the real look");
        assertEquals(1, looks.saved().size());
    }

    @Test void tooManyOrEmptyLooksAreRefusedAndTheSavedOnesStay() {
        var looks = open(account);
        var handle = looks.show();
        handle.set(Map.of("one", STICK));
        var many = new LinkedHashMap<String, Look>();
        for (int i = 0; i <= 200; i++) many.put("id" + i, STICK);
        for (Map<String, Look> bad : List.of(many, Map.of("x".repeat(65), STICK), Map.of("one", Look.ORIGINAL))) {
            assertThrows(IllegalArgumentException.class, () -> handle.set(bad));
        }
        assertEquals(Map.of("one", STICK), looks.saved());
    }

    @Test void nothingIsDrawnBeforeTheGameIsReady() {
        var looks = new ItemLookRegistry(folder, Runnable::run, problems::add);
        looks.show().set(Map.of("one", STICK));
        assertFalse(looks.available());
        assertFalse(looks.drawable("stick"));
        assertEquals(List.of(), looks.suggestModels("s"));
        assertTrue(looks.saved().isEmpty());
        looks.flush();
        assertEquals(List.of(), problems);
    }
}
