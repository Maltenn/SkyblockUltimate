package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatChannelTracker.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChatChannelTest {
    private static final String APPLE = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b16";
    private static final String PEAR = "Profile ID: 691d6a3b-23ea-4541-80b5-771facc73b17";
    private static final String OPEN = "Opened a chat conversation with [MVP+] Alex for the next 5 minutes. Use /chat a to leave";
    private final List<Map<String, Object>> changes = new ArrayList<>();
    private final List<Map<String, Object>> expiring = new ArrayList<>();
    private final HudWidget card = ChatChannelTracker.widget();
    @TempDir Path folder;
    private Instant now = Instant.EPOCH;
    private ReplayHarness game;
    private Values values;

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("chat_channel.changed"), changes::add);
        game.services().triggers().listen(Id.of("chat_channel.private_expiring"), expiring::add);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void chat(String text) {
        game.accept(new Facts.Chat(GameText.of(text), false));
    }

    private void select(String name) {
        chat("You are now in the " + name + " channel");
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(20);
    }

    private <T> T get(ValueKey<T> key) {
        return values.get(key).orElseThrow();
    }

    @Test
    void switchesAndForcedMovesOnlyFireOnChange() {
        select("ALL");
        select("party");
        select("PARTY");
        assertEquals(2, changes.size());
        assertEquals(Map.of("channel", "party", "previous", "all", "reason", "switched"), changes.getLast());
        chat("You are not in a party and were moved to the ALL channel.");
        assertEquals("all", get(CURRENT));
        assertEquals("moved_all", changes.getLast().get("reason"));
        select("GUILD");
        assertEquals("guild", get(CURRENT));
        select("OFFICER");
        assertEquals("officer", get(CURRENT));
        assertTrue(get(RISKY));
        game.kernel().settings().set(WARN, false);
        assertFalse(get(RISKY));
        select("SKYBLOCK CO-OP");
        assertEquals("coop", get(CURRENT));
        assertEquals("Co-op", get(LABEL));
        select("New Channel");
        assertEquals("unknown", get(CURRENT));
        assertEquals("New Channel", get(LABEL));
        assertTrue(get(RISKY));
        assertEquals(Element.EMPTY, card.content().apply(values));
        game.kernel().settings().set(SHOW, "always");
        assertEquals(Ui.card(Ui.hint("Chat channel unknown")), card.content().apply(values));
    }

    @Test
    void dmRefreshesBothWaysAndWaitsForServerAfterLocalExpiry() {
        chat(OPEN);
        assertEquals("private", get(CURRENT));
        assertEquals("private", changes.getLast().get("reason"));
        assertEquals("Alex", get(PARTNER));
        assertEquals(300L, get(SECONDS));
        advance(60);
        chat("From Bob: hi");
        chat("To Bob: hi");
        assertEquals(240L, get(SECONDS));
        chat("From [VIP] alex: hi");
        assertEquals(300L, get(SECONDS));
        advance(60);
        chat("To Alex: hi");
        assertEquals(300L, get(SECONDS));
        advance(269);
        assertFalse(get(RISKY));
        advance(1);
        assertTrue(get(RISKY));
        assertEquals(List.of(Map.of("player", "Alex", "seconds", 30L)), expiring);
        advance(1);
        chat("To [MVP+] Alex: still here");
        assertFalse(get(RISKY));
        advance(270);
        advance(30);
        assertEquals(1, expiring.size());
        assertEquals(0L, get(SECONDS));
        assertTrue(get(RISKY));
        assertEquals(Ui.card(Ui.row("Chat", "DM Alex · expired", Tone.WARNING),
                Ui.hint("/chat a to leave")), card.content().apply(values));
        chat("The conversation you were in expired and you have been moved back to the ALL channel.");
        assertEquals("expired", changes.getLast().get("reason"));
        assertEquals("all", get(CURRENT));
        assertEquals("", get(PARTNER));
        assertTrue(values.get(SECONDS).isEmpty());
        assertFalse(get(RISKY));
        chat(OPEN.replace("[MVP+] ", ""));
        advance(270);
        assertEquals(2, expiring.size());
    }

    private void tab(String header) {
        game.accept(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of(GameText.of("Info"), GameText.of(header))));
    }

    @Test
    void partyWarningsFollowMembershipAndTabCount() {
        select("GUILD");
        chat("You left the party.");
        assertFalse(get(RISKY));
        select("PARTY");
        assertFalse(get(RISKY));
        game.kernel().settings().set(TITLE, true);
        for (String line : ChatChannelPatterns.GONE.examples()) {
            chat(line);
            assertTrue(get(RISKY));
            chat("You have joined [VIP] Alex's party!");
            assertFalse(get(RISKY));
        }
        chat("You left the party.");
        chat("[MVP++] Alex joined the party.");
        assertFalse(get(RISKY));
        tab("Party (3)");
        assertEquals(3L, get(SIZE));
        assertEquals(Ui.card(Ui.row("Chat", "Party", Tone.NEUTRAL), Ui.hint("Party of 3")), card.content().apply(values));
        tab("Party (0)");
        assertTrue(get(RISKY));
        tab("Skills");
        assertTrue(values.get(SIZE).isEmpty());
        assertFalse(get(RISKY));
    }

    @Test
    void titlesAreOptionalAndLatchPerEpisode() {
        select("OFFICER");
        assertTrue(game.alerts().isEmpty());
        game.kernel().settings().set(TITLE, true);
        select("PARTY");
        chat("You left the party.");
        game.ticks(60);
        chat("You are not currently in a party.");
        assertEquals(1, game.alerts().size());
        chat("Alex joined the party.");
        chat("You left the party.");
        assertEquals(2, game.alerts().size());
    }

    @Test
    void aWarpIsNoNews() {
        game.warp("mini1A", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        game.kernel().settings().set(TITLE, true);
        select("OFFICER");
        assertEquals(1, game.alerts().size());
        game.warp("mini2B", "hub", "Apple", "11111111-1111-1111-1111-111111111111");
        game.ticks(40);
        assertEquals("officer", get(CURRENT));
        assertEquals(1, game.alerts().size(), game.alerts().toString());
    }

    @Test
    void profilesRestoreOnlyPublicDestinationsUntilConfirmed() {
        chat(APPLE);
        select("GUILD");
        chat(PEAR);
        select("PARTY");
        chat(APPLE);
        assertEquals("guild", get(CURRENT));
        assertEquals("remembered", changes.getLast().get("reason"));
        assertFalse(get(CONFIRMED));
        assertTrue(get(RISKY));
        assertEquals(Ui.card(Ui.row("Chat", "Guild?", Tone.NEUTRAL), Ui.hint("/chat a to leave")),
                card.content().apply(values));
        chat("You're already in this channel!");
        assertTrue(get(CONFIRMED));
        assertFalse(get(RISKY));
        chat(OPEN);
        assertEquals(Optional.of("private"), game.services().trackers().tracker(Id.of("chat_channel")).label("last"));
        chat(PEAR);
        assertEquals("party", get(CURRENT));
        game.services().trackers().tracker(Id.of("chat_channel")).setLabel("last", "bad data");
        chat(APPLE);
        assertEquals("unknown", get(CURRENT));
        assertEquals("", get(PARTNER));
        chat(PEAR);
        assertEquals("unknown", get(CURRENT));
        assertFalse(get(CONFIRMED));
    }

    @Test
    void restartAndDeactivation() {
        select("PARTY");
        game.services().flush();
        healthy();
        start();
        assertEquals("party", get(CURRENT));
        assertFalse(get(CONFIRMED));
        chat(OPEN);
        tab("Party (3)");
        game.kernel().features().shutdown();
        for (var key : List.of(CURRENT, LABEL, CONFIRMED, PARTNER, SECONDS, SIZE, RISKY)) {
            assertTrue(values.get(key).isEmpty());
        }
        assertFalse(game.hud().widgets().contains(card.id()));
    }

    @Test
    void modesUseChatSignalAndLeaveCountdownOutOfActivity() {
        assertFalse(card.activity().contains(SECONDS.id()));
        assertNotEquals(Element.EMPTY, card.content().apply(card.previewReader()));
        for (String mode : SHOW.choices()) {
            game.kernel().settings().set(SHOW, mode);
            for (boolean open : List.of(false, true)) {
                ValueReader reader = new ValueReader() {
                    @Override
                    public <T> Optional<T> get(ValueKey<T> key) {
                        return key.equals(HudWidget.CHAT_OPEN) ? Optional.of(key.type().cast(open)) : values.get(key);
                    }
                };
                select("ALL");
                assertEquals(open || mode.equals("always"), card.happening().test(reader));
                assertEquals(Ui.card(Ui.row("Chat", "All", Tone.NEUTRAL)), card.content().apply(reader));
                select("PARTY");
                assertEquals(open || !mode.equals("typing"), card.happening().test(reader));
                assertNotEquals(Element.EMPTY, card.content().apply(reader));
            }
        }
    }

    @Test
    void everyWarningNamesTheChannel() {
        game.kernel().settings().set(TITLE, true);
        select("OFFICER");
        assertTrue(game.alerts().getLast().contains("You are typing in Officer"), game.alerts().toString());
        select("New Channel");
        assertTrue(game.alerts().getLast().contains("Chat channel unknown"), game.alerts().toString());
        chat(OPEN);
        advance(270);
        assertTrue(game.alerts().getLast().contains("DM Alex expires in 30s"), game.alerts().toString());
        select("PARTY");
        chat("You left the party.");
        assertTrue(game.alerts().getLast().contains("Party is gone: you are typing in Party"), game.alerts().toString());
        assertEquals(Ui.card(Ui.row("Chat", "Party · no party", Tone.WARNING), Ui.hint("/chat a to leave")),
                card.content().apply(values));
        assertEquals(4, game.alerts().size());
        select("ALL");
        assertEquals(4, game.alerts().size());
    }
}
