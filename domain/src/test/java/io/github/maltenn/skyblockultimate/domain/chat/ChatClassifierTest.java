package io.github.maltenn.skyblockultimate.domain.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.chat.ChatClassifier.Classified;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ChatClassifierTest {
    @Test
    void groupedKillCombos() {
        var pattern = ChatPatterns.ABILITY.compiled();
        assertTrue(pattern.matcher("+1.000 Kill Combo").matches());
        assertTrue(pattern.matcher("Your Kill Combo has expired! You reached a 1.187 Kill Combo!").matches());
        for (String count : List.of(",", "1,", "1.23", "1,000.123")) {
            assertFalse(pattern.matcher("+" + count + " Kill Combo").matches());
            assertFalse(pattern.matcher("Your Kill Combo has expired! You reached a " + count + " Kill Combo!").matches());
        }
    }

    private final PatternCatalog catalog = new PatternCatalog();
    private final ChatClassifier classifier = new ChatClassifier(catalog);

    ChatClassifierTest() {
        ChatPatterns.register(catalog);
    }

    @Test
    void namesTheSender() {
        var senders = Map.of("Party > [MVP+] Bob: hi", "Bob", "Guild > [VIP] Alice [Officer]: hi", "Alice",
                "Co-op > Carl: hi", "Carl", "From [MVP+] Dora: hi", "Dora", "[266] [MVP+] lrg89: hi", "lrg89",
                "[NPC] Bazaar Agent: hi", "Bazaar Agent");
        senders.forEach((line, sender) -> assertEquals(Optional.of(sender), classifier.sender(line), line));
        for (String line : List.of("To [MVP+] Dora: hi", "You sold a Carrot", "")) {
            assertEquals(Optional.empty(), classifier.sender(line), line);
        }
    }

    @Test
    void badgesAroundThePlayerNameKeepTheChannel() {
        // Faction after the name: Odin ChatCommands.kt and TemporaryWaypoints.kt. Emblems: live tab list 2026-12-17.
        assertEquals(ChatChannel.PARTY, channel("Party > [MVP+] Player1 \u127e: hi"));
        assertEquals(ChatChannel.PARTY, channel("Co-op > Player1 \u2692: hi"));
        assertEquals(ChatChannel.PUBLIC, channel("[271] Player1 \u127e: hi"));
        assertEquals(ChatChannel.PUBLIC, channel("[480] \u30c4 [MVP+] Player1: hi"));
        assertEquals(ChatChannel.PUBLIC, channel("[480] \ud83d\udd25 [MVP+] Player1: hi"));
        assertEquals(ChatChannel.PUBLIC, channel("[480] \ue07f [MVP+] Player1: hi"));
    }

    private ChatChannel channel(String line) {
        return classifier.classify(CleanText.clean(line).strip()).channel();
    }

    @Test
    void stashIsNotAPrivateSender() {
        assertFalse(ChatPatterns.PRIVATE_FROM.compiled().matcher("From stash: 5 items").matches());
        assertTrue(ChatPatterns.PRIVATE_FROM.compiled().matcher("From [MVP+] stash: hi").matches());
    }

    @Test
    void groupedKillComboAndLotteryToggleFold() {
        // SkyHanni GhostTracker.kt and Skyblocker LotteryFilterTest.java.
        assertTrue(ChatPatterns.ABILITY.compiled()
                .matcher("Your Kill Combo has expired! You reached a 1,187 Kill Combo!").matches());
        assertTrue(ChatPatterns.SKY_MALL.compiled()
                .matcher("You can disable this messaging by toggling Lottery in your /hotf!").matches());
    }

    @Test
    void registersEveryKey() {
        assertEquals(Set.of("chat.format.prefix", "chat.channel.party", "chat.channel.coop", "chat.channel.guild", "chat.channel.officer",
                "chat.piggy.damage", "chat.minion.picked_up", "chat.loadout.equipped", "chat.loadout.renamed",
                "chat.fishing.dye_drop", "chat.drop.dye_lootshared",
                "chat.drop.helmet_doubled", "chat.drop.helmet_deleted", "chat.drop.helmet_dye",
                "chat.world.rift_race_start", "chat.world.rift_race_finish", "chat.world.rift_race_cancel",
                "chat.channel.private_from", "chat.channel.private_to", "chat.channel.public", "chat.channel.npc", "chat.phone.ring", "chat.channel.speaker",
                "chat.keep.party_invite", "chat.keep.trade_request", "chat.keep.friend_request",
                "chat.keep.guild_invite", "chat.keep.rare_drop", "chat.keep.warning",
                "chat.fold.separators", "chat.fold.lobby", "chat.fold.ability", "chat.fold.ads", "chat.fold.sky_mall",
                "chat.fold.sacks", "chat.fold.travel", "chat.fold.presence", "chat.fishing.loot",
                "chat.fishing.chum_returned", "chat.fishing.chumcap_returned", "chat.fishing.moby_consumed",
                "chat.tia.relay_1", "chat.tia.relay_2", "chat.tia.relay_3", "chat.tia.relay_4",
                "chat.tia.relay_5", "chat.tia.relay_6", "chat.tia.relay_7", "chat.tia.relay_8",
                "chat.tia.relay_9", "chat.tia.finished",
                "chat.npc.sold", "chat.npc.buyback",
                "chat.stash.count", "chat.stash.types", "chat.stash.pickup", "chat.stash.added", "chat.stash.from",
                "chat.combat.sacrifice", "chat.combat.sacrifice_bonus",
                "chat.dungeon.weirdos.npc", "chat.dungeon.weirdos.solved", "chat.dungeon.weirdos.failed",
                "chat.dungeon.weirdos.clause.self_holds", "chat.dungeon.weirdos.clause.self_not",
                "chat.dungeon.weirdos.clause.other_holds", "chat.dungeon.weirdos.clause.other_not",
                "chat.dungeon.weirdos.clause.none_hold", "chat.dungeon.weirdos.clause.other_truthful",
                "chat.dungeon.weirdos.clause.other_lying", "chat.dungeon.weirdos.clause.both_truthful",
                "chat.dungeon.weirdos.clause.all_truthful", "chat.dungeon.weirdos.clause.some_liar",
                "chat.dungeon.weirdos.clause.one_truthful", "chat.dungeon.weirdos.clause.self_truthful",
                "chat.auction.outbid", "chat.auction.bid_placed", "chat.auction.sold", "chat.auction.collected"),
                catalog.entries().stream().map(entry -> entry.declared().key().value()).collect(Collectors.toSet()));
    }

    @Test
    void channelsAndNamedGroups() {
        channels(ChatChannel.PARTY, ChatPatterns.PARTY, ChatPatterns.COOP);
        channels(ChatChannel.GUILD, ChatPatterns.GUILD, ChatPatterns.OFFICER);
        channels(ChatChannel.PRIVATE, ChatPatterns.PRIVATE_FROM, ChatPatterns.PRIVATE_TO);
        channels(ChatChannel.PUBLIC, ChatPatterns.PUBLIC);
        check("§9Party > §b[MVP§c+§b] Name§f: hi", ChatChannel.PARTY, null, false);
        check("A: hello", ChatChannel.PUBLIC, null, false);
        check("Player_123456789: hello", ChatChannel.PUBLIC, null, false);
    }

    private void channels(ChatChannel channel, TextPattern... patterns) {
        for (TextPattern pattern : patterns) {
            for (String line : pattern.examples()) {
                check(line, channel, null, channel == ChatChannel.PRIVATE);
                var match = catalog.compiled(pattern).matcher(line);
                assertTrue(match.matches());
                assertEquals("Name", match.group("sender"));
                assertEquals(line.substring(line.indexOf(": ") + 2), match.group("message"));
            }
        }
    }

    /** Skyblocker Constants.LEVEL_EMBLEMS: a quarter of them are letters, digits or punctuation. */
    @Test
    void everyLevelEmblemIsPlayerChat() {
        for (String emblem : List.of("⚡", "α", "Σ", "ф", "ツ", "⸕", "〣", "৫", "ዞ", "፠", "\uD83D\uDC38", "\uE010")) {
            check("[300] " + emblem + " [MVP+] Name: hi", ChatChannel.PUBLIC, null, false);
            check("Guild > " + emblem + " Name [Em]: hi", ChatChannel.GUILD, null, false);
        }
    }

    @Test
    void bossesAndTalkingCropsAreTheServer() {
        for (String line : ChatPatterns.SPEAKER.examples()) check(line, ChatChannel.SYSTEM, null, false);
        assertFalse(classifier.classify("[BOSS] Sadan: ENOUGH!").people());
        check("[BOSS] Storm: NOOOOOOOOOOOO!", ChatChannel.SYSTEM, null, false);
        check("[12] Name: [BOSS] Sadan: ENOUGH!", ChatChannel.PUBLIC, null, false);
    }

    @Test
    void ownMessageIsNeverAnAd() {
        var own = new ChatClassifier(catalog, () -> "name");
        assertTrue(own.classify("[12] ⚡ [MVP+] Name: selling a hat").fold().isEmpty());
        assertEquals(Optional.of(ChatFold.ADS), own.classify("[12] Other: selling a hat").fold());
    }

    @Test
    void npcLinesAreTheirOwnKind() {
        for (String example : ChatPatterns.NPC.examples()) {
            check(example, ChatChannel.NPC, null, false);
        }
        check("§e[NPC] §bJacob§f: Welcome to the Garden!", ChatChannel.NPC, null, false);
        assertEquals(Optional.of(new ChatClassifier.NpcLine("Bazaar Agent", "Hello!")),
                classifier.npc("§e[NPC] §6Bazaar Agent§f: Hello!"));
        assertEquals(Optional.empty(), classifier.npc("[MVP+] Name: hi"));
        check("[MVP+] Name: [NPC] Jacob: hi", ChatChannel.PUBLIC, null, false);
    }

    @Test
    void theAbiphoneRings() {
        for (String line : List.of("§a✆ RING... §r §r§2§l[PICK UP]", "§a✆ RING... RING... §r §r§2§l[PICK UP]", "§a✆ RING... RING... RING...")) {
            assertTrue(classifier.rings(line), line);
        }
        assertFalse(classifier.rings("§e[NPC] §bHoppity§f: ✆ What's up?"));
        assertFalse(classifier.rings("[12] Name: ✆ RING..."));
        assertEquals("✆ What's up?", classifier.npc("§e[NPC] §bHoppity§f: ✆ What's up?").orElseThrow().text());
    }

    @Test
    void systemFolds() {
        for (ChatFold fold : ChatFold.values()) {
            if (fold == ChatFold.ADS) {
                continue;
            }
            TextPattern pattern = catalog.entries().stream().map(PatternCatalog.Entry::declared)
                    .filter(p -> p.key().value().equals("chat.fold." + fold.key())).findFirst().orElseThrow();
            for (String example : pattern.examples()) {
                check(example, ChatChannel.SYSTEM, fold, false);
            }
        }
        check(" >>> [MVP++] Name joined the lobby! <<<", ChatChannel.SYSTEM, ChatFold.LOBBY, false);
        check("§9§m--------\n\n  ─━⎯▃ ▬=_- ", ChatChannel.SYSTEM, ChatFold.SEPARATORS, false);
        assertTrue(ChatClassifier.isSeparator("  ─━⎯▃ ▬=_- "));
        assertFalse(ChatClassifier.isSeparator("-------  "));
        assertFalse(ChatClassifier.isSeparator("-------- text"));
    }

    @Test
    void unrelatedOutputIsKept() {
        for (String line : List.of("Bits: 500", "Purse: 1,000", "Player_1234567890: hello", "Bad-Name: hello",
                "Your profile is a Co-op!", "Sending you to the lobby!", "Used Implosion! (2 enemies)", "RNG METER")) {
            check(line, ChatChannel.SYSTEM, null, false);
        }
    }

    @Test
    void adsOnlyInPublicMessageBody() {
        for (String ad : ChatPatterns.ADS.examples()) {
            check("[123] Name: " + ad, ChatChannel.PUBLIC, ChatFold.ADS, false);
            check("Party > Name: " + ad, ChatChannel.PARTY, null, false);
            check("From Name: " + ad, ChatChannel.PRIVATE, null, true);
        }
        check("Selling: are you reselling?", ChatChannel.PUBLIC, null, false);
        check("Name: Please /VISIT me!", ChatChannel.PUBLIC, ChatFold.ADS, false);
    }

    @Test
    void protectedMessagesNeverFold() {
        for (TextPattern pattern : List.of(ChatPatterns.PARTY_INVITE, ChatPatterns.TRADE_REQUEST,
                ChatPatterns.FRIEND_REQUEST, ChatPatterns.GUILD_INVITE, ChatPatterns.RARE_DROP, ChatPatterns.WARNING)) {
            for (String example : pattern.examples()) {
                check(example, ChatChannel.SYSTEM, null, true);
            }
        }
        String separator = "-".repeat(53);
        check(separator + "\n[MVP+] Name has invited you to join their party!\n"
                + "You have 60 seconds to accept. Click here to join!\n" + separator, ChatChannel.SYSTEM, null, true);
        check("--------\nName: buying\nFrom Name: hello", ChatChannel.PUBLIC, null, true);
        check("Warping...\nYour INVENTORY IS FULL!", ChatChannel.SYSTEM, null, true);
        check("Warping...\nSomething else", ChatChannel.SYSTEM, null, false);
        check("--------\nWarping...\n--------", ChatChannel.SYSTEM, ChatFold.LOBBY, false);
    }

    /** A Mage's badge is a letter, a Barbarian's a symbol; Ironman co-ops carry theirs in front. */
    @Test
    void badgesKeepAChannelLineInItsChannel() {
        for (String badge : List.of("ቾ", "⚒")) {
            check("Party > [MVP+] Name " + badge + ": RARE DROP! lol", ChatChannel.PARTY, null, false);
            check("Co-op > Name " + badge + ": hi", ChatChannel.PARTY, null, false);
            check("[264] [MVP+] Name " + badge + ": hi", ChatChannel.PUBLIC, null, false);
        }
        check("Co-op > ♲ [MVP+] Name: !since chim", ChatChannel.PARTY, null, false);
    }

    @Test
    void playerChatWinsOverServerWarnings() {
        check("[12] Name: warning, my inventory is full", ChatChannel.PUBLIC, null, false);
        check("Party > Name: RARE DROP! lol", ChatChannel.PARTY, null, false);
        check("RARE DROP! Summoning Eye", ChatChannel.SYSTEM, null, true);
        check("WARNING: Your inventory is full!", ChatChannel.SYSTEM, null, true);
        check("Lumen: my inventory is full", ChatChannel.PUBLIC, null, false);
    }

    @Test
    void remoteReplacementAndCacheReset() {
        String line = "Team > Name: hi";
        check(line, ChatChannel.SYSTEM, null, false);
        PatternOverride replacement = new PatternOverride("Team > (?<sender>\\w+): (?<message>.+)", List.of(line));
        assertTrue(catalog.setRemote(Map.of(ChatPatterns.PARTY.key(), replacement), key -> false).isEmpty());
        classifier.clearCache();
        check(line, ChatChannel.PARTY, null, false);
        check("Party > Name: hi", ChatChannel.SYSTEM, null, false);
    }

    @Test
    void realNoiseFromLiveRecordingsFolds() {
        check("You are playing on profile: Blueberry (Co-op)", ChatChannel.SYSTEM, ChatFold.LOBBY, false);
        check("§e[Sacks] §6+1 item§e. (Last 20s.)", ChatChannel.SYSTEM, ChatFold.SACKS, false);
        check("This menu has been throttled! Please slow down...", ChatChannel.SYSTEM, ChatFold.TRAVEL, false);
        check("You earned 12 GEXP + 6 Event EXP from playing SkyBlock!", ChatChannel.SYSTEM, ChatFold.PRESENCE, false);
        check("New day! Your Lottery buff changed!", ChatChannel.SYSTEM, ChatFold.SKY_MALL, false);
        check("Guild > Name: left.", ChatChannel.GUILD, null, false);
    }

    @Test
    void peopleLinesForTheChatTab() {
        for (String line : List.of("Party > Name: hi", "Guild > Name [Em]: hi", "From Name: hi", "[12] Name: hello",
                "[MVP+] Name has invited you to join their party!", "Friend request from [VIP] Name")) {
            assertTrue(classifier.classify(line).people(), line);
        }
        for (String line : List.of("RARE DROP! Summoning Eye", "WARNING: Your inventory is full!", "[NPC] Jacob: hi",
                "You sold Enchanted Bread for 5 coins!", "[Sacks] +1 item. (Last 20s.)")) {
            assertFalse(classifier.classify(line).people(), line);
        }
    }

    private void check(String text, ChatChannel channel, ChatFold fold, boolean protect) {
        Classified kind = classifier.classify(text);
        assertEquals(new Classified(channel, Optional.ofNullable(fold), protect, kind.people()), kind, text);
    }
}
