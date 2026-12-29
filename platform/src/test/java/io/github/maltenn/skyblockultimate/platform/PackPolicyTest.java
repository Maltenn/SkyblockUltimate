package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.pack.FeaturedPack;
import io.github.maltenn.skyblockultimate.core.pack.PackPolicy;
import io.github.maltenn.skyblockultimate.core.setting.LookPreset;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** What a pack may carry, checked against every real setting of the mod ({@code /sbu pack}). */
class PackPolicyTest {
    private static final List<Setting<?>> ALL = new SettingsCatalog(SettingsWordsTest.modules(), (key, fallback) -> fallback).rows("").stream()
            .<Setting<?>>map(SettingsCatalog.Row::setting).filter(java.util.Objects::nonNull).toList();
    /** Words of ids that deserve a look: private, sent to others, online, or done once. */
    private static final Pattern LOOK_TWICE = Pattern.compile("(.*_)?(online|privacy|private|consent|account|streamer|channel|server|send|upload|"
            + "forget|reset|clear|record|import|learned|saved|here|once|token|address|guard|protect|confirm|warps)(_.*)?");
    /** Looked at, and fine to share: they change what this player sees and nothing else. */
    private static final Set<String> FINE = Set.of("everyday.chat_format.private", "everyday.profile_icons.private", "everyday.weather.alert_learned",
            "combat.ability_areas.confirm_ms", "combat.fire_freeze.confirm_ms", "fishing.lootshare.confirm_seconds",
            "world.diana_burrows.route_warps", "chat.copy.confirm", "chat.autocomplete.warps", "foraging.floor_drops.confirm",
            "combat.broodmother.forget_minutes", "combat.crimson_minibosses.forget_minutes", "combat.crimson_npcs.forget_hours",
            "combat.ragnarock.channel_seconds", "dungeons.term_sounds.keep_server", "fishing.barn_timer.forget_minutes",
            "fishing.fights.forget_minutes", "fishing.fights.record_alert", "fishing.golden_fish.keep_on_server",
            "fishing.lootshare.forget_minutes", "world.chat_coords.private", "world.diana_magic_find.record_line",
            "world.diana_times.record_alert", "performance.particles.protect_watched", "garden.desk_pests.here");

    private static boolean travels(String id) {
        return ALL.stream().filter(s -> s.id().value().equals(id)).findFirst().map(PackPolicy::travels)
                .orElseThrow(() -> new AssertionError("no setting " + id));
    }

    @Test
    void thePlayersOwnWordsStayHome() {
        assertEquals(List.of(), ALL.stream().filter(PackPolicy::travels).filter(s -> s.kind() == Setting.Kind.TEXT)
                .filter(s -> !s.defaultValue().toString().matches("|[0-9A-F]{6}|[0-9A-F]{8}")).map(s -> s.id().value()).toList());
        for (String id : List.of("combat.player_tags.entries", "everyday.todos.tasks", "everyday.text_replace.rules",
                "everyday.alias.custom", "everyday.radial.slices", "combat.mob_highlight.names")) {
            ALL.stream().filter(s -> s.id().value().equals(id)).forEach(s -> assertFalse(PackPolicy.travels(s), id));
        }
    }

    @Test
    void nothingOnlineIsSwitchedOn() {
        for (String id : List.of("online.account.enabled", "online.account.cosmetics", "social.discord.enabled", "social.discord.privacy", "social.discord.skycrypt",
                "everyday.streamer_mode.enabled", "combat.player_tags.enabled", "combat.carry.enabled", "combat.carry.lines", "dungeons.run_log.together", "items.protection.enabled", "items.protect_use.enabled",
                "items.slot_lock.enabled", "world.coord_share.key_at_once", "world.coord_share.key_channel", "items.dungeon_salvage.guard", "items.dungeon_salvage.enabled", "items.dungeon_salvage.keep_starred", "items.dungeon_salvage.safe_value", "combat.vanquisher.share_channel")) {
            assertFalse(travels(id), id);
        }
        // Whatever comes to these areas later.
        for (String area : List.of("online.", "social.", "sbu.")) {
            assertFalse(ALL.stream().filter(PackPolicy::travels).anyMatch(s -> s.id().value().startsWith(area)), area);
        }
    }

    /** Each of these stops a click that costs the player items or coins. */
    @Test
    void noGuardIsTakenOff() {
        for (String feature : List.of("items.order_guard.", "items.supercraft_loss.", "items.bulk_sell.", "items.ah_undercut.", "items.sack_guard.",
                "items.quick_craft.", "foraging.huntrap_guard.", "garden.visitor_guard.", "world.hoppity_fish.hold", "foraging.beacon.stop_done")) {
            assertTrue(ALL.stream().anyMatch(s -> s.id().value().startsWith(feature)), feature);
            assertEquals(List.of(), ALL.stream().filter(PackPolicy::travels).map(s -> s.id().value()).filter(id -> id.startsWith(feature)).toList());
        }
    }

    @Test
    void mostSettingsTravel() {
        for (String id : List.of("garden.pests.enabled", "performance.preset")) assertTrue(travels(id), id);
        long count = ALL.stream().filter(PackPolicy::travels).count();
        assertTrue(count > ALL.size() / 2, count + " of " + ALL.size());
    }

    /** A new setting with such a word fails here until somebody decided: leave it out in PackPolicy, or list it as fine. */
    @Test
    void newSettingsAreDecidedOn() {
        var open = new ArrayList<String>();
        for (var setting : ALL) {
            String id = setting.id().value();
            if (PackPolicy.travels(setting) && LOOK_TWICE.matcher(id.substring(id.lastIndexOf('.') + 1)).matches() && !FINE.contains(id)) open.add(id);
        }
        assertEquals(List.of(), open);
    }

    /** The samples of the Featured page change something here, and nothing in them is unknown or kept out. */
    @Test
    void theSamplesFitThisVersion() {
        assertFalse(FeaturedPack.samples().isEmpty());
        for (FeaturedPack pack : FeaturedPack.samples()) {
            assertEquals(List.of(), pack.content().leftOut(), pack.id());
            pack.content().pack().settings().forEach((id, value) -> {
                assertTrue(travels(id), id);
                Setting<?> setting = ALL.stream().filter(s -> s.id().value().equals(id)).findFirst().orElseThrow();
                Object to = LookPreset.decode(setting, value).orElseThrow(() -> new AssertionError(id + " is not " + value));
                assertFalse(setting.defaultValue().equals(to), id + " is " + value + " anyway");
            });
        }
    }
}
