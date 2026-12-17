package io.github.maltenn.skyblockultimate.core.keys;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.ClientThread;
import io.github.maltenn.skyblockultimate.core.setting.SettingsStore;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class KeyBookTest {
    private final ClientThread thread = new ClientThread();
    private final SettingsStore store = new SettingsStore(thread);

    KeyBookTest() {
        thread.bindToCurrentThread();
    }

    @Test
    void legacySettingsRemainUntouched() {
        store.loadJson("{\"_version\":1,\"keybinds.key_3.command\":\"/warp garden\"}");
        String saved = store.toJson();
        KeyBook book = new KeyBook(store);
        for (int i = 1; i <= 10; i++) {
            assertEquals(i == 3 ? new KeyPlan(List.of(), "warp garden") : KeyPlan.EMPTY, book.plan(i));
        }
        assertEquals(saved, store.toJson());
    }

    @Test
    void recoversValidRowsAndInvalidatesCache() {
        KeyBook book = new KeyBook(store);
        store.set(KeyBook.commandSetting(1), "is");
        store.set(KeyBook.whenSetting(1), "[{");
        assertEquals("is", book.plan(1).otherwise());
        assertFalse(book.problems().isEmpty());
        store.set(KeyBook.whenSetting(1), """
                [null,{"if":"x ==","do":"pv"},{"if":"shift","do":"/warp hub"}]
                """);
        assertEquals("warp hub", book.plan(1).variants().getFirst().command());
        assertEquals(2, book.problems().size());
        book.put(2, book.plan(1));
        assertEquals("shift", book.plan(2).variants().getFirst().condition().source());
        assertEquals("is", book.plan(2).otherwise());
        store.set(KeyBook.commandSetting(2), "pv");
        assertEquals("pv", book.plan(2).otherwise());
        book.put(1, KeyPlan.EMPTY);
        assertEquals("", store.get(KeyBook.whenSetting(1)));
        assertTrue(book.problems().isEmpty());
    }

    @Test
    void settingsStayOutsidePresets() {
        var ids = new HashSet<String>();
        for (int i = 1; i <= 10; i++) {
            ids.add(KeyBook.commandSetting(i).id().toString());
            ids.add(KeyBook.whenSetting(i).id().toString());
        }
        ids.add(KeyBook.MIN_GAP.id().toString());
        ids.add(KeyBook.FEEDBACK.id().toString());
        assertEquals(22, ids.size());
        assertTrue(ids.stream().allMatch(id -> id.startsWith("keybinds.")));
    }
}
