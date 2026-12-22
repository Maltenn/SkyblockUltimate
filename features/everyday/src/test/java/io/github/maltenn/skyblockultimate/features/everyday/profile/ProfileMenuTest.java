package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ProfileMenuTest {
    @Test void switchesTabsAndProfilesOnlyOnLeftAndReleasesOnce() {
        var book = new ProfileBook("", 12);
        book.update(ProfilePagesTest.sample("Banana"));
        book.update(ProfilePagesTest.sample("Apple"));
        int[] releases = {0};
        var menu = new ProfileMenu(book, "Apple", false, () -> 100, () -> {}, () -> releases[0]++);
        menu.click(1, 1);
        assertEquals(0, menu.version());
        menu.click(1, 0);
        assertEquals(1, menu.version());
        assertEquals("Apple · Skills", menu.title());
        assertTrue(menu.items().stream().anyMatch(i -> i.name().equals("Mining 45")));
        menu.click(7, 0);
        menu.click(10, 0);
        assertEquals("Banana · Overview", menu.title());
        menu.click(45, 0);
        assertEquals("Apple · Profiles", menu.title());
        menu.closed();
        menu.closed();
        assertEquals(1, releases[0]);
    }
}
