package io.github.maltenn.skyblockultimate.platform;

import com.mojang.authlib.GameProfile;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.social.PlayerEntry;
import net.minecraft.client.gui.screens.social.SocialInteractionsPlayerList;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.report.ChatReport;

final class SocialPlayersGameTest {
    private static final Setting<Boolean> ENABLED = Setting.toggle("social.real_players.enabled", true);

    static void run(ClientGameTestContext context, SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
        context.runOnClient(client -> {
            var settings = mod.kernel().settings();
            var previous = mod.session().location().orElseThrow();
            var previousScreen = client.gui.screen();
            boolean overridden = settings.isOverridden(ENABLED);
            boolean enabled = settings.get(ENABLED);
            var connection = client.getConnection();
            Map<UUID, PlayerInfo> online = field(connection, "playerInfoMap");
            var real = UUID.randomUUID();
            var other = UUID.randomUUID();
            var tab = UUID.randomUUID();
            var npc = new UUID(0x2000L, UUID.randomUUID().getLeastSignificantBits());
            var muted = UUID.randomUUID();
            var duplicate = new UUID(0x1000L, UUID.randomUUID().getLeastSignificantBits());
            var social = client.getPlayerSocialManager();
            var reports = client.getReportingContext();
            var previousDraft = reports.getDraftReport();
            try {
                mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", "Hub"));
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                online.put(real, new PlayerInfo(new GameProfile(real, "Sbu_Real"), false));
                online.put(tab, new PlayerInfo(new GameProfile(tab, "!A-a"), false));
                online.put(muted, new PlayerInfo(new GameProfile(muted, "!A-b"), false));
                social.hidePlayer(muted);
                var screen = new SocialInteractionsScreen();
                client.gui.setScreen(screen);
                SocialInteractionsPlayerList list = field(screen, "socialInteractionsPlayerList");
                check.accept("Social filter keeps account and muted row", contains(list, real)
                        && contains(list, muted) && !contains(list, tab));
                int count = list.countAllPlayersExceptMe();
                var row = entry(list, real);
                online.put(other, new PlayerInfo(new GameProfile(other, "Sbu_Other"), false));
                screen.onAddPlayer(online.get(other));
                check.accept("Social join adds a row and keeps the others", contains(list, other)
                        && entry(list, real) == row && list.countAllPlayersExceptMe() == count + 1);
                online.remove(other);
                online.put(npc, new PlayerInfo(new GameProfile(npc, "Banker"), false));
                screen.onAddPlayer(online.get(npc));
                online.put(duplicate, new PlayerInfo(new GameProfile(duplicate, "sbu_real"), false));
                screen.onAddPlayer(online.get(duplicate));
                check.accept("Social live joins and All count", contains(list, real) && !contains(list, npc)
                        && !contains(list, duplicate) && count == list.countAllPlayersExceptMe());
                reports.setReportDraft(new ChatReport.Builder(npc, reports.sender().reportLimits()).report());
                screen.refreshLists();
                check.accept("Social preserves a pending report target", contains(list, npc)
                        && list.countAllPlayersExceptMe() == count + 1);
                reports.setReportDraft(previousDraft);
                settings.override(ENABLED, false);
                mod.kernel().features().refresh();
                check.accept("Social off restores vanilla in place", contains(list, tab) && contains(list, npc)
                        && contains(list, duplicate) && contains(list, real) && social.isHidden(muted));
                settings.override(ENABLED, true);
                mod.kernel().features().refresh();
                check.accept("Social on again leaves connection intact", !contains(list, tab)
                        && connection.getPlayerInfo(tab) != null && connection.getPlayerInfo(npc) != null);
                mod.session().accept(new Facts.Location("lobby", "LOBBY", null, null, null));
                mod.kernel().features().refresh();
                check.accept("Social vanilla outside SkyBlock", contains(list, tab) && contains(list, real)
                        && contains(list, npc) && contains(list, duplicate));
            } finally {
                reports.setReportDraft(previousDraft);
                client.gui.setScreen(null);
                social.showPlayer(muted);
                for (var id : List.of(real, other, tab, muted, npc, duplicate)) online.remove(id);
                if (overridden) settings.override(ENABLED, enabled);
                else settings.clearOverride(ENABLED);
                mod.session().accept(previous);
                mod.kernel().features().refresh();
                if (previousScreen != null) client.gui.setScreen(previousScreen);
            }
        });
    }

    private static boolean contains(SocialInteractionsPlayerList list, UUID id) {
        return entry(list, id) != null;
    }

    private static PlayerEntry entry(SocialInteractionsPlayerList list, UUID id) {
        List<PlayerEntry> entries = field(list, "players");
        return entries.stream().filter(entry -> entry.playerId().equals(id)).findFirst().orElse(null);
    }

    @SuppressWarnings("unchecked")
    private static <T> T field(Object target, String name) {
        try {
            var field = target.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(target);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(name, error);
        }
    }
}
