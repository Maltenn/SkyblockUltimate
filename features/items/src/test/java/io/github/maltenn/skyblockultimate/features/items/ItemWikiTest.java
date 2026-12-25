package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.link.Links.Link;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ItemWikiTest {
    private ReplayHarness replay;
    private Instant now = Instant.EPOCH;
    private final ItemKeyPressed sword = WikiTitlesTest.hover("Hyperion", Map.of("id", "HYPERION"));

    @BeforeEach
    void start(@TempDir Path folder) {
        replay = ReplayHarness.withServices(folder, () -> now,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        replay.accept(new Facts.HypixelHello("PRODUCTION"));
        replay.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "hub", null));
    }

    private void post(ItemKeyPressed event) {
        replay.kernel().events().post(event);
        assertTrue(replay.errors().isEmpty(), replay.errors()::toString);
    }

    private void command(String name) {
        post(new ItemKeyPressed("wiki", Optional.empty(), name, List.of(), Optional.empty()));
    }

    @Test
    void menuKeyOpensAtOnceByDefault() {
        post(sword);
        assertEquals(1, replay.links().confirmations().size());
        assertTrue(replay.links().offers().isEmpty());
        command("Golden Dragon");
        assertEquals(1, replay.links().offers().size()); // the command still offers links in chat
    }

    @Test
    void chatAndDebounce() {
        replay.kernel().settings().set(ItemWiki.OPEN, "chat");
        post(sword);
        now = now.plusMillis(999);
        post(sword);
        assertEquals(1, replay.links().offers().size());
        var line = replay.links().offers().getFirst();
        assertEquals("Wiki: Hyperion", line.text());
        assertEquals(List.of("Page", "Search"), line.links().stream().map(Link::label).toList());
        now = now.plusMillis(1);
        post(sword);
        assertEquals(2, replay.links().offers().size());
        assertTrue(replay.links().confirmations().isEmpty());
    }

    @Test
    void confirmHeldItem() {
        replay.kernel().settings().set(ItemWiki.OPEN, "confirm");
        post(new ItemKeyPressed("wiki", sword.item(), sword.name(), sword.lore(), Optional.empty()));
        assertEquals(1, replay.links().confirmations().size());
        assertEquals("Page", replay.links().confirmations().getFirst().label());
        assertTrue(replay.links().offers().isEmpty());
    }

    @Test
    void iconsAndCommands() {
        post(WikiTitlesTest.hover("Close", Map.of()));
        post(WikiTitlesTest.hover(" ", Map.of()));
        replay.kernel().settings().set(ItemWiki.MENUS, false);
        post(WikiTitlesTest.hover("Bonus Zoo", Map.of()));
        assertTrue(replay.links().offers().isEmpty());
        assertTrue(replay.alerts().isEmpty());
        command("✪");
        assertEquals(List.of("chat [SBU] Hold an item or type a name: /sbu wiki hyperion"), replay.alerts());
        command("Golden Dragon");
        assertEquals("Wiki: Golden Dragon", replay.links().offers().getFirst().text());
    }

    @Test
    void invalidCustomWarnsOnce() {
        replay.kernel().settings().set(ItemWiki.DESTINATION, "custom");
        replay.kernel().settings().set(ItemWiki.OPEN, "chat");
        post(sword);
        command("Wheat");
        assertEquals(2, replay.links().offers().size());
        assertEquals(List.of("chat [SBU] Your own wiki address does not work, so Fandom opens. "
                + "Both must start with https://, with {title} in the page and {query} in the search"), replay.alerts());
    }

    @Test
    void disabled() {
        replay.kernel().settings().set(Setting.toggle("items.wiki.enabled", true), false);
        replay.kernel().features().refresh();
        post(sword);
        assertTrue(replay.links().offers().isEmpty());
        assertTrue(replay.links().confirmations().isEmpty());
    }
}
