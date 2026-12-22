package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProfileBookTest {
    @Test
    void repeatedRowRefreshesRecallAndClearForgetsIt() {
        var book = new ProfileBook(() -> 1);
        var rows = List.of("[12] Alice ♲");
        book.update(rows, 0);
        book.update(rows, 55_000);
        book.update(List.of(), 56_000);
        assertEquals(ProfileMode.IRONMAN, book.mode("alice", 60_000));
        assertNull(book.mode("alice", 115_000));
        book.clear();
        book.update(rows, 120_000);
        assertEquals(1, book.count(ProfileMode.IRONMAN));
    }

    @Test
    void currentLobbyWinsAndReplacesStaleModes() {
        var book = new ProfileBook(() -> 1);
        book.update(List.of("[12] Alice ♲"), 0);
        assertEquals(ProfileMode.IRONMAN, book.mode("ALICE", 90_000));
        book.update(List.of(), 1000);
        assertEquals(0, book.count(ProfileMode.IRONMAN));
        assertEquals(ProfileMode.IRONMAN, book.mode("alice", 59_999));
        assertNull(book.mode("Alice", 60_000));
        book.update(List.of("[12] Alice Ⓑ"), 61_000);
        assertEquals(ProfileMode.BINGO, book.mode("alice", 61_000));
        book.update(List.of("[12] Alice"), 62_000);
        assertNull(book.mode("Alice", 62_000));
    }

    @Test
    void zeroDisablesRecallAndCapEvictsOldest() {
        var local = new ProfileBook(() -> 0);
        local.update(List.of("[12] Alice ☀"), 1);
        assertEquals(ProfileMode.STRANDED, local.mode("alice", 1));
        local.update(List.of(), 1);
        assertNull(local.mode("alice", 1));
        var book = new ProfileBook(() -> 60);
        var players = new ArrayList<String>();
        for (int i = 0; i <= 1000; i++) players.add("[12] Alice" + i + " ♲");
        book.update(players, 1);
        assertNotNull(book.mode("alice0", 1));
        book.update(List.of(), 2);
        assertNull(book.mode("alice0", 2));
        assertNotNull(book.mode("alice1", 2));
        book.clear();
        assertNull(book.mode("alice1", 2));
    }
}
