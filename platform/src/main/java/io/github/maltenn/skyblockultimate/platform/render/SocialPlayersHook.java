package io.github.maltenn.skyblockultimate.platform.render;

import io.github.maltenn.skyblockultimate.core.render.SocialPlayerRegistry;
import io.github.maltenn.skyblockultimate.core.render.SocialProfiles;
import java.util.Collection;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.PlayerInfo;

/** Filter only the screen's snapshots. The online map, seen players and chat log remain vanilla. */
public final class SocialPlayersHook {
    public interface Applied {}

    private static SocialPlayerRegistry registry;
    private static BooleanSupplier skyblock;

    private SocialPlayersHook() {}

    public static void install(SocialPlayerRegistry service, BooleanSupplier onSkyblock) {
        registry = service;
        skyblock = onSkyblock;
        try {
            service.install(Applied.class.isAssignableFrom(SocialInteractionsPlayerList.class), SocialPlayersHook::refresh);
        } catch (LinkageError | RuntimeException missing) {
            service.report(false);
        }
    }

    public static boolean applied() {
        return registry != null && registry.available();
    }

    private static boolean enabled() {
        return registry != null && registry.active() && skyblock.getAsBoolean();
    }

    private static void refresh() {
        try {
            var client = Minecraft.getInstance();
            if (client.player != null && client.gui.screen() instanceof SocialInteractionsScreen screen) {
                // 26.4 refreshLists omits the All badge. The local id has no row in vanilla,
                // so this screen-only notification updates the badge without changing any player.
                screen.onRemovePlayer(client.player.getUUID());
                screen.refreshLists();
            }
        } catch (RuntimeException | LinkageError failure) {
            registry.report(false);
        }
    }

    public static Collection<PlayerEntry> rows(Collection<PlayerEntry> rows) {
        try {
            if (!enabled() || rows.isEmpty()) return rows;
            var hidden = excluded(rows.stream().map(PlayerEntry::playerId).toList());
            if (!hidden.isEmpty()) return rows.stream().filter(row -> !hidden.contains(row.playerId())).toList();
        } catch (RuntimeException | LinkageError failure) {
            registry.report(false);
        }
        return rows;
    }

    public static int hiddenCount(Set<UUID> ids) {
        try {
            if (enabled()) return excluded(ids).size();
        } catch (RuntimeException | LinkageError failure) {
            registry.report(false);
        }
        return 0;
    }

    /** True when the game must not add a row itself. An ordinary join keeps the list and its scroll position. */
    public static boolean join(PlayerInfo info, Collection<PlayerEntry> rows) {
        try {
            if (!enabled()) return false;
            var profiles = profiles();
            var shown = rows.stream().map(PlayerEntry::playerId).toList();
            var result = profiles == null ? SocialProfiles.Join.ADD : SocialProfiles.join(shown,
                    info.getProfile().id(), profiles.names(), profiles.protectedId());
            if (result == SocialProfiles.Join.ADD) return false;
            if (result == SocialProfiles.Join.REBUILD) {
                if (!(Minecraft.getInstance().gui.screen() instanceof SocialInteractionsScreen screen)) return false;
                screen.refreshLists();
            }
            return true;
        } catch (RuntimeException | LinkageError failure) {
            registry.report(false);
            return false;
        }
    }

    private static Set<UUID> excluded(Collection<UUID> ids) {
        var profiles = profiles();
        return profiles == null ? Set.of() : SocialProfiles.excluded(ids, profiles.names(), profiles.protectedId());
    }

    private record Profiles(Function<UUID, String> names, Predicate<UUID> protectedId) {}

    /** Null without a server. */
    private static Profiles profiles() {
        var client = Minecraft.getInstance();
        var connection = client.getConnection();
        if (connection == null) return null;
        var reports = client.getReportingContext();
        var signed = SocialInteractionsPlayerList.collectProfilesFromChatLog(reports.chatLog());
        var seen = connection.getSeenPlayers();
        return new Profiles(id -> {
            var info = connection.getPlayerInfo(id);
            if (info == null) info = seen.get(id);
            return info == null ? null : info.getProfile().name();
        }, id -> {
            if (client.isLocalPlayer(id) || reports.hasDraftReportFor(id) || signed.containsKey(id)
                    || client.getPlayerSocialManager().shouldHideMessageFrom(id)) return true;
            var info = connection.getPlayerInfo(id);
            if (info == null) info = seen.get(id);
            return info != null && info.hasVerifiableChat();
        });
    }
}
