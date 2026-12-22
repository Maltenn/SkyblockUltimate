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
            ids.add(KeyBook.comboSetting(i).id().toString());
        }
        ids.add(KeyBook.MIN_GAP.id().toString());
        ids.add(KeyBook.FEEDBACK.id().toString());
        ids.add(KeyBook.SEQUENCE_MS.id().toString());
        assertEquals(33, ids.size());
        assertTrue(ids.stream().allMatch(id -> id.startsWith("keybinds.")));
    }

    @Test
    void combinationsNeedACommandAndTellWhichComesFirst() {
        KeyBook book = new KeyBook(store);
        int[] changes = {0};
        book.onChange(() -> changes[0]++);
        book.combo(2, KeyCombo.parse("ctrl+g h"));
        assertTrue(changes[0] > 0);
        assertTrue(book.combos().isEmpty(), "a key without a command takes no presses");
        book.put(2, new KeyPlan(List.of(), "warp hub"));
        assertEquals("ctrl+g h", book.combos().get(2).text());
        assertEquals(0, book.blocker(2));
        book.put(5, new KeyPlan(List.of(), "warp garden"));
        book.combo(5, KeyCombo.parse("ctrl+g"));
        assertEquals(5, book.blocker(2));
        assertEquals(0, book.blocker(5));
        book.combo(5, KeyCombo.parse("ctrl+g h"));
        assertEquals(0, book.blocker(2));
        assertEquals(2, book.blocker(5), "of two equal ones the lower key wins");
        store.set(KeyBook.comboSetting(5), "nonsense+");
        assertTrue(book.combo(5).isEmpty());
        book.combo(2, null);
        assertEquals("", store.get(KeyBook.comboSetting(2)));
    }
}
