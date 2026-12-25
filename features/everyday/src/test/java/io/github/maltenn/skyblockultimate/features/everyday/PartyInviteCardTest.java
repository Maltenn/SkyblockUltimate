package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.CommandOffers.Kind;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry;
import io.github.maltenn.skyblockultimate.core.command.CommandOfferRegistry.Press;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartyInviteCardTest {
    private static final String RULE = "-----------------------------------------------------";
    @TempDir Path folder;
    private Instant now = Instant.parse("2026-12-01T00:00:00Z");
    private ReplayHarness game;
    private CommandOfferRegistry offers;
    private final List<Map<String, Object>> received = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        offers = game.services().commandOffers();
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        game.services().triggers().listen(Id.of("party_invite.received"), received::add);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String line) {
        game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void invite(String who) {
        chat(RULE + "\n" + who + " has invited you to join their party!\nYou have 60 seconds to accept. Click here to join!\n" + RULE);
    }

    private void advance(int seconds) {
        now = now.plusSeconds(seconds);
        game.ticks(10);
    }

    private String from() {
        return game.session().values().get(PartyInviteCard.FROM).orElse("");
    }

    private List<PartyInviteCard.Row> rows() {
        return game.session().values().get(PartyInviteCard.VIEW).map(PartyInviteCard.View::rows).orElse(List.of());
    }

    @Test
    void countsDownAndEndsByItself() {
        invite("[MVP+] 1wolvesgaming");
        assertEquals("1wolvesgaming", from());
        assertEquals(60L, game.session().values().get(PartyInviteCard.SECONDS_LEFT).orElseThrow());
        assertEquals(List.of(), game.alerts());
        assertEquals(List.of(), game.said());
        advance(15);
        assertEquals(45, rows().getFirst().seconds());
        advance(45);
        assertEquals("", from());
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isEmpty());
        assertTrue(sent.isEmpty());
    }

    @Test
    void newestFirstAndEachWithItsOwnTime() {
        invite("[VIP] VrxyOwnsYou_");
        advance(20);
        invite("SkyLime1213");
        assertEquals(List.of("SkyLime1213", "VrxyOwnsYou_"), rows().stream().map(PartyInviteCard.Row::player).toList());
        assertEquals(List.of(60L, 40L), rows().stream().map(PartyInviteCard.Row::seconds).toList());
        assertEquals("SkyLime1213, VrxyOwnsYou_", game.session().values().get(PartyInviteCard.NAMES).orElseThrow());
        chat("The party invite from SkyLime1213 has expired.");
        assertEquals("VrxyOwnsYou_", from());
        chat(RULE + "\nThe party invite from [VIP] VrxyOwnsYou_ has expired.\n" + RULE);
        assertEquals("", from());
    }

    @Test
    void oneKeyPressAcceptsTheOneOnTop() {
        invite("Alex");
        invite("[MVP+] Steve");
        offers.seen(Kind.ACCEPT_INVITE, true);
        advance(1);
        assertEquals(Press.SENT, offers.press(Kind.ACCEPT_INVITE, sent::add));
        assertEquals(List.of("party accept Steve"), sent);
        assertEquals("Alex", from());
        chat("You have joined [MVP+] Steve's party!");
        assertEquals("", from());
    }

    @Test
    void acceptWithoutANameMeansTheNewest() {
        var aliases = game.services().commandAliases();
        assertTrue(aliases.replace("p", " accept").isEmpty());
        invite("Steve");
        advance(1);
        assertEquals("party accept Steve", aliases.replace("p", " accept").orElseThrow());
        assertEquals("party accept Steve", aliases.replace("party", " accept ").orElseThrow());
        assertTrue(aliases.replace("p", " accept Alex").isEmpty());
        assertTrue(aliases.replace("p", " list").isEmpty());
        // Someone else invites in the moment before Enter: nobody is joined unseen.
        invite("Mallory");
        assertTrue(aliases.replace("p", " accept").isEmpty());
        advance(1);
        assertEquals("party accept Mallory", aliases.replace("p", " accept").orElseThrow());
    }

    @Test
    void samePartyAgain() {
        chat("[VIP+] KoloiYolo has disbanded the party!");
        advance(5);
        invite("Steve");
        assertFalse(rows().getFirst().again());
        invite("[VIP+] KoloiYolo");
        assertTrue(rows().getFirst().again());
        assertEquals(Map.of("player", "KoloiYolo", "again", true), received.getLast());
        advance(60);
        invite("[VIP+] KoloiYolo");
        assertFalse(rows().getFirst().again());
    }

    @Test
    void survivesAWarp() {
        invite("Steve");
        now = now.plusSeconds(10);
        game.warp("mini2", "garden", "Apple", "id-1");
        assertEquals(50, rows().getFirst().seconds());
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isPresent());
        assertEquals(1, received.size());
    }

    @Test
    void playersCannotFakeIt() {
        chat("Party > Bob: Steve has invited you to join their party!");
        chat("[MVP+] Bob: The party invite from Steve has expired.");
        assertEquals("", from());
    }

    @Test
    void soundIsAChoice() {
        game.kernel().settings().set(PartyInviteCard.SOUND, true);
        invite("Steve");
        assertEquals(List.of("sound PING"), game.alerts());
        game.kernel().settings().set(Setting.toggle("everyday.party_invite.enabled", true), false);
        game.kernel().features().refresh();
        assertTrue(offers.offering(Kind.ACCEPT_INVITE).isEmpty());
    }

    private boolean boop() {
        return game.session().values().get(PartyInviteCard.VIEW).filter(PartyInviteCard.View::boop).isPresent();
    }

    @Test
    void aBoopOffersToInviteOnlyWhenAsked() {
        chat("From [MVP+] Eisengolem: Boop!");
        assertFalse(boop());
        game.kernel().settings().set(PartyInviteCard.BOOP, true);
        assertTrue(boop(), "still news");
        assertEquals("", from());
        offers.seen(Kind.INVITE, true);
        advance(1);
        assertEquals(Press.NOTHING, offers.press(Kind.ACCEPT_INVITE, sent::add));
        assertEquals(Press.SENT, offers.press(Kind.INVITE, sent::add));
        assertEquals(Press.NOTHING, offers.press(Kind.INVITE, sent::add));
        assertEquals(List.of("party invite Eisengolem"), sent);
        assertFalse(boop());
        chat("From nea89o: Boop! come");
        chat("To nea89o: Boop!");
        chat("Party > nea89o: Boop!");
        assertFalse(boop());
        chat("From nea89o: Boop!");
        advance(29);
        assertTrue(boop());
        advance(1);
        assertFalse(boop());
    }

    @Test
    void whoeverInvitesAfterABoopNeedsNoInvite() {
        game.kernel().settings().set(PartyInviteCard.BOOP, true);
        chat("From nea89o: Boop!");
        invite("[VIP] nea89o");
        offers.seen(Kind.ACCEPT_INVITE, true);
        advance(1);
        assertEquals(Press.SENT, offers.press(Kind.ACCEPT_INVITE, sent::add));
        assertFalse(boop(), "joining is the answer");
        assertTrue(offers.offering(Kind.INVITE).isEmpty());
        chat("You have joined [VIP] nea89o's party!");
        assertFalse(boop());
        assertEquals(List.of("party accept nea89o"), sent);
    }

    @Test
    void anInviteGoesBeforeABoop() {
        game.kernel().settings().set(PartyInviteCard.BOOP, true);
        chat("From nea89o: Boop!");
        offers.seen(Kind.INVITE, true);
        invite("Steve");
        assertEquals("Steve", from());
        assertFalse(boop());
        advance(1);
        assertEquals(Press.NOTHING, offers.press(Kind.INVITE, sent::add));
        chat("The party invite from Steve has expired.");
        assertTrue(boop());
        assertEquals(Press.LOOK, offers.press(Kind.INVITE, sent::add), "the press was about the invite");
        String apple = "00000000-0000-0000-0000-000000000001";
        game.warp("mini2", "dynamic", "Apple", apple);
        game.ticks(10);
        assertTrue(boop(), "a warp keeps it");
        game.warp("mini3", "hub", "Banana", "00000000-0000-0000-0000-000000000002");
        game.ticks(10);
        assertFalse(boop(), "another profile does not");
    }
}
