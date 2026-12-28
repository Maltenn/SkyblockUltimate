package io.github.maltenn.skyblockultimate.platform;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.platform.ui.Looks;
import io.github.maltenn.skyblockultimate.platform.ui.SettingsScreen;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;

/**
 * A new player's first hours (docs/settings-search.md): each stop as they would come by it, with the preset
 * a new player starts with (Everything) and nothing changed, in all three looks ({@code -PsbuFirst}, pictures {@code first-*}). Checks that few cards show,
 * that they do not cover each other, that nothing puts up a banner, and that no two of our keys clash.
 */
final class FirstHoursGameTest {
    private static final int MOST_CARDS = 3;

    private record Stop(String mode, String name, List<String> sidebar, List<String> tab, List<String> chat, String bar) {
    }

    private static List<String> board(String date, String area, String purse, String... more) {
        List<String> out = new ArrayList<>(List.of("§712/14/26 §8m13DV", "  ", date, " §710:20am §e☀",
                " §7\ue067 " + area, "   ", "§fPurse: §6" + purse));
        out.addAll(List.of(more));
        out.addAll(List.of("     ", "§ewww.hypixel.net"));
        return out;
    }

    private static final String HEALTH = "§c100/100❤     §b100/100✎ Mana";
    private static final List<Stop> STOPS = List.of(
            new Stop("hub", "Hub", board(" Early Spring 3rd", "§bVillage", "120", "    ", "§fObjective", "§eTalk to the Banker"),
                    List.of("Info", "Area: Hub", " Server: mini13DV", "Profile: Papaya", " SB Level: [3] 45/100 XP",
                            " Bank: 0", "Skills: Farming 4: 12%", "Stats:", " Speed: ❁100"),
                    List.of("§aWelcome to §aHypixel SkyBlock§a!", "§e[NPC] §bBanker§f: Hello there, want to open an account?",
                            "§aYou sold §fWheat §8x64 §afor §6384 Coins§a!", "§7[§a12§7] §7Someone§7: selling cheap minions",
                            "§b§lSKILL LEVEL UP §3Farming §8III➜§3IV"), HEALTH + "     §3+4 Farming (12.5%)"),
            new Stop("mining_1", "Gold Mine", board(" Early Spring 5th", "§6Gold Mine", "2,480"),
                    List.of("Info", "Area: Gold Mine", " Server: mini20A", "Profile: Papaya", " SB Level: [4] 10/100 XP",
                            "Skills: Mining 6: 40%"),
                    List.of("§aYour inventory is full!", "§9[Sacks] §f+12 items"), HEALTH + "     §3+6 Mining (40.2%)"),
            new Stop("combat_1", "Spider's Den", board(" Late Summer 21st", "§4Spider's Den", "18,200", "    ",
                    "§fSlayer Quest", "§5Tarantula Broodfather I", " §7(§e30§7/§c250§7) Combat XP"),
                    List.of("Info", "Area: Spider's Den", " Server: mini5C", "Profile: Papaya", " SB Level: [9] 60/100 XP",
                            " Rain: in 37m", "Skills: Combat 11: 4%"),
                    List.of("§6§lRARE DROP! §9Spider Catalyst §b(+12% ✯ Magic Find)",
                            "§cYou died and lost 1,204 coins!"), HEALTH + "     §3+12 Combat (4.1%)"),
            new Stop("dungeon_hub", "Dungeon Hub", board(" Autumn 2nd", "§cCatacombs Entrance", "250,000"),
                    List.of("Info", "Area: Dungeon Hub", " Server: mini9F", "Profile: Papaya", " SB Level: [31] 5/100 XP"),
                    List.of("§dParty Finder §f> §bNewFriend §ejoined the dungeon group! (§bMage Level 3§e)"), HEALTH),
            new Stop("garden", "Garden", SbuClientGameTest.SIDEBAR_GARDEN,
                    List.of("Info", "Area: Garden", " Server: mini74K", "Profile: Papaya", " SB Level: [22] 5/100 XP",
                            "Visitors: (2)", " Jacob", " Lumber Jack", "Pests:", " Alive: 0", "Skills: Farming 15: 40%"),
                    List.of("§aA visitor has arrived at your Garden!"), HEALTH + "     §3+18 Farming (40.2%)"));

    private static final List<String> SEARCHES = List.of("too many things on screen", "bigger text", "stop sounds",
            "bazaar flips card", "how do i hide other players");

    private final ClientGameTestContext context;
    private final TestSingleplayerContext world;
    private final SkyblockUltimateClient mod;
    private final BiConsumer<String, Boolean> check;
    private String look = "";
    private int number;

    FirstHoursGameTest(ClientGameTestContext context, TestSingleplayerContext world, SkyblockUltimateClient mod,
            BiConsumer<String, Boolean> check) {
        this.context = context;
        this.world = world;
        this.mod = mod;
        this.check = check;
    }

    void run() {
        keys();
        context.runOnClient(client -> mod.kernel().presets().pick("everything")); // what a new player starts with
        List<String> heard = new ArrayList<>();
        context.runOnClient(client -> mod.services().alerts().log().listen(e -> {
            if (!e.kind().equals("sound")) {
                heard.add(e.kind() + " " + e.feature() + ": " + e.text());
            }
        }));
        world.getServer().runCommand("time set 4000");
        world.getServer().runCommand("weather clear");
        for (String each : Looks.LEVELS) {
            look = each;
            number = 0;
            context.runOnClient(client -> {
                SbuClientGameTest.resetLayout(mod);
                Looks.choose(mod.kernel().settings(), each);
                mod.session().accept(new Facts.HypixelHello("PRODUCTION"));
            });
            for (Stop stop : STOPS) {
                visit(stop, heard);
            }
            context.setScreen(() -> new InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(8);
            shot("inventory");
            context.setScreen(() -> new PauseScreen(true));
            context.waitTicks(20);
            shot("pause");
            for (String words : SEARCHES) {
                context.setScreen(() -> new SettingsScreen(mod.hud().kernel(), mod.hud(), words));
                context.waitTicks(12);
                shot("search-" + words.replace(' ', '-'));
            }
            context.setScreen(() -> new SettingsScreen(mod.hud().kernel(), mod.hud(), "everyday.chat_alerts"));
            context.waitTicks(12);
            shot("settings-more");
            context.setScreen(() -> null);
            context.waitTicks(3);
        }
        context.runOnClient(client -> {
            Looks.choose(mod.kernel().settings(), "overhaul");
            mod.kernel().presets().pick("balanced");
        });
    }

    private void visit(Stop stop, List<String> heard) {
        heard.clear();
        SbuClientGameTest.sidebar(world, stop.sidebar());
        context.runOnClient(client -> {
            mod.session().accept(new Facts.Location("mini" + stop.mode(), "SKYBLOCK", null, stop.mode(), stop.name()));
            mod.session().accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY,
                    stop.tab().stream().map(GameText::of).toList()));
        });
        for (String line : stop.chat()) {
            world.getServer().runCommand("tellraw @a \"" + line + "\"");
            context.waitTicks(10);
        }
        world.getServer().runCommand("title @a actionbar \"" + stop.bar() + "\"");
        context.waitTicks(20);
        SbuClientGameTest.clearToasts(context);
        look(stop, "arrive");
        for (int i = 0; i < 6; i++) {
            world.getServer().runCommand("title @a actionbar \"" + stop.bar() + "\"");
            context.waitTicks(40);
        }
        look(stop, "later");
        String loud = String.join(" | ", heard);
        check.accept(look + ": no banner at " + stop.name() + " (" + loud + ")",
                heard.stream().noneMatch(h -> h.startsWith("banner")));
    }

    private void look(Stop stop, String when) {
        Map<Id, Rect> cards = context.computeOnClient(client -> new HashMap<>(mod.hud().runtime().drawnRects()));
        String names = cards.keySet().stream().map(Id::value).sorted().toList().toString();
        String where = look + " " + stop.name() + ", " + when + ": ";
        check.accept(where + "at most " + MOST_CARDS + " cards " + names, cards.size() <= MOST_CARDS);
        List<Rect> all = List.copyOf(cards.values());
        boolean apart = true;
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                Rect a = all.get(i);
                Rect b = all.get(j);
                apart &= Math.min(a.right(), b.right()) - Math.max(a.x(), b.x()) < 1
                        || Math.min(a.bottom(), b.bottom()) - Math.max(a.y(), b.y()) < 1;
            }
        }
        check.accept(where + "no card covers another", apart);
        shot(stop.mode() + "-" + when);
    }

    /** Fresh key binds: none of ours sits on a key of the game or of another of ours. */
    private void keys() {
        List<String> clashes = context.computeOnClient(client -> {
            List<String> out = new ArrayList<>();
            for (KeyMapping mine : client.options.keyMappings) {
                if (!mine.getName().contains("skyblockultimate") || mine.isUnbound()) {
                    continue;
                }
                for (KeyMapping other : client.options.keyMappings) {
                    // The debug keys only count while F3 is held, the spectator's only while spectating.
                    if (other != mine && other.same(mine) && !other.getName().startsWith("key.debug.")
                            && !other.getName().startsWith("key.spectator")
                            && !other.getName().toLowerCase(java.util.Locale.ROOT).contains("shader")) {
                        out.add(mine.getName() + " = " + other.getName());
                    }
                }
            }
            return out;
        });
        check.accept("no key of ours clashes " + clashes, clashes.isEmpty());
    }

    private void shot(String name) {
        context.takeScreenshot(String.format(java.util.Locale.ROOT, "first-%s-%02d-%s", look, ++number, name));
    }
}
