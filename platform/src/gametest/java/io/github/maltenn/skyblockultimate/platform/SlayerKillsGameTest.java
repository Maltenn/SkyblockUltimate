package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Items;

/** The small card after a slayer boss, and the kills beside Maddox's menus. Also takes their pictures. */
record SlayerKillsGameTest(ClientGameTestContext context, TestSingleplayerContext world,
                           SkyblockUltimateClient mod, BiConsumer<String, Boolean> check) {
    void run() {
        var location = context.computeOnClient(c -> mod.session().location().orElseThrow());
        var profile = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE));
        var uuid = context.computeOnClient(c -> mod.session().values().get(SkyblockValues.PROFILE_ID));
        context.runOnClient(c -> {
            mod.session().accept(new Facts.Location("gametest", "SKYBLOCK", null, "hub", null));
            chat("You are playing on profile: Papaya");
            chat("Profile ID: 00000000-0000-0000-0000-000000000818");
            var alerts = mod.services().alerts();
            alerts.toast("REVENANT_FLESH", "Revenant V slain", "Quest 2m 14s · best 1m 58s\nBoss 41.2s · best 34.5s", false, 8);
            alerts.toast("REVENANT_FLESH", "New best! Revenant V", "Quest 1m 51s · was 1m 58s\nBoss 31.8s · was 34.5s", true, 8);
        });
        try {
            context.waitTicks(15);
            check.accept("a slayer kill shows a card while small notices are off", context.computeOnClient(c ->
                    mod.session().values().published().contains(Id.of("sbu.alert.toast_1"))));
            context.takeScreenshot("sbu-slayer-kill");
            context.runOnClient(c -> {
                var kills = mod.kernel().services().get(Trackers.class).tracker(Id.of("slayer_kills"));
                int[][] seen = {{3, 12, 41, 268, 1312}, {1, 5, 60, 122, 9}, {0, 2, 18, 77}, {4, 0, 9, 1204}, {0, 0, 0, 3, 11}};
                String[] lines = {"zombie", "spider", "enderman", "blaze", "vampire"};
                for (int i = 0; i < lines.length; i++) {
                    for (int n = 0; n < seen[i].length; n++) kills.replace(lines[i] + "_" + (n + 1), seen[i][n]);
                }
                var best = mod.kernel().services().get(Trackers.class).tracker(Id.of("slayer_best"));
                best.setLabel("boss_best_zombie_5", "31800;1767000000000");
                best.setLabel("best_quest_zombie_5", "111000;1767000000000");
                best.setLabel("boss_best_zombie_4", "12400;1767000000000");
                best.setLabel("best_quest_zombie_4", "64000;1767000000000");
                var profit = mod.kernel().services().get(Trackers.class).tracker(Id.of("slayer"));
                String[] tiers = {"bosses_revenant_4", "profit_revenant_4", "bosses_revenant_5", "profit_revenant_5"};
                double[] amounts = {268, -7_500_000, 1312, 34_000_000};
                for (int i = 0; i < tiers.length; i++) profit.replace(tiers[i], amounts[i]);
            });
            var maddox = new SimpleContainer(54);
            maddox.setItem(10, SbuClientGameTest.skyblockItem(Items.ROTTEN_FLESH, "SLAYER", "Revenant Horror", "Zombie Slayer: LVL 8"));
            SbuClientGameTest.open(context, world, maddox, 6, "Slayer");
            context.waitTicks(5);
            check.accept("Maddox's menu has the kills beside it", context.computeOnClient(c -> mod.menuExtras().panelBounds().isPresent()));
            context.takeScreenshot("sbu-slayer-menu");
            var boss = new SimpleContainer(54);
            boss.setItem(15, SbuClientGameTest.skyblockItem(Items.ROTTEN_FLESH, "SLAYER", "Revenant Horror V", "Reward: 1,500 Zombie Slayer XP"));
            SbuClientGameTest.open(context, world, boss, 6, "Revenant Horror");
            context.waitTicks(5);
            check.accept("a boss's menu has its tiers beside it", context.computeOnClient(c -> mod.menuExtras().panelBounds().isPresent()));
            context.takeScreenshot("sbu-slayer-boss-menu");
        } finally {
            context.runOnClient(c -> {
                c.player.closeContainer();
                mod.session().accept(location);
                profile.ifPresent(name -> chat("You are playing on profile: " + name));
                uuid.ifPresent(id -> chat("Profile ID: " + id));
            });
            context.waitTicks(100); // the cards are gone before the next section looks at the screen
        }
    }

    private void chat(String line) {
        mod.session().accept(new Facts.Chat(GameText.of(line), false));
    }
}
