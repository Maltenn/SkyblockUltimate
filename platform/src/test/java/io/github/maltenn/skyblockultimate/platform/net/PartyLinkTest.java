package io.github.maltenn.skyblockultimate.platform.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Board;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Change;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Draft;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Link;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Outcome;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The party finder over real HTTP and a real WebSocket, all on this PC. */
class PartyLinkTest {
    private static final UUID OTHER = UUID.fromString("aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee");
    private static final String THEIRS = listing("0a", "diana", OTHER, "Leader_1", 2, "{\"enabled\":true}");
    private static final String OWN = listing("0b", "fishing", FakeBackend.PLAYER, "Tester", 1,
            "{\"channelId\":\"1\",\"invite\":\"https://discord.gg/own\"}");
    private static final String REQUESTS = "GET /v1/party/fishing/listings/mine/requests";

    private final FakeBackend.Clock clock = new FakeBackend.Clock();
    private final List<Board> boards = new ArrayList<>();
    private final List<Outcome> outcomes = new ArrayList<>();
    private FakeBackend fake;
    private FakeSocketServer sockets;
    private BackendClient client;
    private PartyLink link;
    private Subscription on;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeBackend(clock);
        fake.hangsUp = true;
        sockets = new FakeSocketServer(fake.address());
        client = new BackendClient(Optional.of(sockets.address()),
                uri -> new BackendHttp(uri, "SkyblockUltimate/test", Duration.ofSeconds(5)),
                new SessionServiceJoin(() -> new User("Tester", FakeBackend.PLAYER, FakeBackend.ACCESS_TOKEN,
                        Optional.empty(), Optional.empty()), fake::join), clock, line -> { });
        link = new PartyLink(client, clock, () -> client.agreed(client.place().orElseThrow()));
        on = client.start(link::listed);
        link.start(boards::add);
        client.agreed(client.place().orElseThrow());
        sockets.greeting = snapshot(THEIRS);
        fake.answer(REQUESTS, 200, "{\"requests\":[]}");
    }

    @AfterEach
    void stop() throws IOException {
        client.shutdown();
        sockets.close();
        fake.close();
    }

    private static String listing(String id, String activity, UUID leader, String name, int filled, String voice) {
        return "{\"id\":\"" + id + "\",\"activity\":\"" + activity + "\",\"leaderUuid\":\"" + BackendJson.plain(leader)
                + "\",\"leaderName\":\"" + name + "\",\"tier\":\"Any\",\"slots\":{\"max\":5,\"filled\":" + filled
                + "},\"tags\":[],\"requirements\":{},\"note\":\"\",\"voice\":" + voice + ",\"created\":1,\"expires\":2}";
    }

    private static String snapshot(String... listings) {
        return "{\"type\":\"snapshot\",\"listings\":[" + String.join(",", listings) + "]}";
    }

    private void tick() {
        client.tick(true, List::of);
        link.tick();
    }

    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, () -> "waited too long: " + link.link() + ", " + board() + ", " + fake.lines());
            tick();
            Thread.onSpinWait();
        }
    }

    private Board board() {
        return boards.getLast();
    }

    private Outcome told(Consumer<Consumer<Outcome>> action) {
        int before = outcomes.size();
        action.accept(outcomes::add);
        until(() -> outcomes.size() > before);
        tick();
        return outcomes.getLast();
    }

    private void live() {
        link.open();
        until(() -> link.link() == Link.LIVE);
        until(() -> sockets.clients.size() == 1);
    }

    @Test
    void nobodyLooksSoNothingIsSent() {
        for (int i = 0; i < 50; i++) {
            tick();
        }
        assertEquals(Link.IDLE, board().link());
        assertEquals(List.of(), fake.lines());
        assertEquals(List.of(), sockets.asked);
    }

    @Test
    void withoutAgreeingItOnlySaysWhatItWouldSend() {
        client.agreed("");
        link.open();
        for (int i = 0; i < 50; i++) {
            tick();
        }
        assertEquals(Link.ASK, board().link());
        assertTrue(link.terms().stream().anyMatch(line -> line.contains("other players see your Minecraft name")));
        assertEquals(List.of(), fake.lines());
        assertEquals(List.of(), sockets.asked);
        link.agree();
        until(() -> link.link() == Link.LIVE);
    }

    @Test
    void changesArriveByThemselves() throws IOException {
        live();
        assertTrue(sockets.asked.getFirst().startsWith("GET /v1/party/all/ws "));
        assertTrue(sockets.asked.getFirst().contains("Bearer session.1"));
        assertEquals("diana", board().listings().getFirst().activity());
        assertTrue(board().listings().getFirst().voice());
        var server = sockets.clients.getFirst();
        server.send("{\"type\":\"listing.upsert\",\"listing\":" + listing("0c", "rift", OTHER, "Leader_2", 3, "null") + "}");
        until(() -> board().listings().size() == 2);
        server.send("nonsense");
        server.send("{\"type\":\"listing.remove\",\"id\":\"0a\"}");
        until(() -> board().listings().size() == 1);
        assertEquals("rift", board().listings().getFirst().activity());
        clock.pass(PartyLink.PING);
        until(() -> server.heard.contains("{\"type\":\"ping\"}"));
    }

    @Test
    void lookingAwayHangsUpAfterAMoment() {
        var look = link.open();
        until(() -> link.link() == Link.LIVE);
        look.close();
        look.close();
        tick();
        assertEquals(Link.LIVE, link.link());
        clock.pass(PartyLink.LINGER);
        tick();
        assertEquals(Link.IDLE, board().link());
        assertEquals(List.of(), board().listings());
        until(() -> !sockets.clients.isEmpty() && sockets.clients.getFirst().gone);
    }

    @Test
    void askingAndBeingInvited() throws IOException {
        live();
        var theirs = board().listings().getFirst();
        fake.answer("POST /v1/party/diana/listings/0a/join", 202, "{\"requested\":\"0a\"}");
        assertTrue(told(then -> link.ask(theirs, then)).ok());
        assertEquals(java.util.Set.of("0a"), board().asked());
        sockets.clients.getFirst().send("{\"type\":\"join.accepted\",\"listingId\":\"0a\",\"voice\":{\"channelId\":\"1\",\"invite\":\"https://discord.gg/abc\"}}");
        until(() -> board().accepted().contains("0a"));
        assertEquals(java.util.Set.of(), board().asked());
        assertEquals(Optional.of("https://discord.gg/abc"), board().listings().getFirst().voiceInvite());
        sockets.clients.getFirst().send("{\"type\":\"listing.upsert\",\"listing\":" + THEIRS.replace("\"filled\":2", "\"filled\":3") + "}");
        until(() -> board().listings().getFirst().slotsFilled() == 3);
        assertEquals(Optional.of("https://discord.gg/abc"), board().listings().getFirst().voiceInvite(), "kept over a change");
    }

    @Test
    void aYesDuringABreakIsNotLost() throws IOException {
        live();
        fake.answer("POST /v1/party/diana/listings/0a/join", 202, "{}");
        told(then -> link.ask(board().listings().getFirst(), then));
        String voice = "GET /v1/party/diana/listings/0a/voice";
        fake.answer(voice, 403, "{\"error\":\"not_accepted\"}");
        sockets.clients.getFirst().close(4001);
        until(() -> fake.count(voice) == 1);
        assertEquals(java.util.Set.of("0a"), board().asked());
        fake.answer(voice, 200, "{\"voice\":{\"channelId\":\"1\",\"invite\":\"https://discord.gg/late\"}}");
        until(() -> sockets.clients.size() == 2);
        sockets.clients.get(1).close(4001);
        until(() -> link.link() != Link.LIVE);
        clock.pass(Duration.ofMinutes(1));
        until(() -> board().accepted().contains("0a"));
        assertEquals(Optional.of("https://discord.gg/late"), board().listings().getFirst().voiceInvite());
    }

    @Test
    void anActivityOfANewerServiceKeepsItsName() {
        sockets.greeting = snapshot(THEIRS.replace("diana", "racing"));
        live();
        assertEquals("racing", board().listings().getFirst().activity());
    }

    @Test
    void aRequestNobodyAnswersRunsOut() {
        live();
        fake.answer("POST /v1/party/diana/listings/0a/join", 202, "{}");
        told(then -> link.ask(board().listings().getFirst(), then));
        clock.pass(PartyLink.REQUEST);
        tick();
        assertEquals(java.util.Set.of(), board().asked());
    }

    @Test
    void theOwnListingFromOpeningToFull() throws IOException {
        live();
        fake.answer("POST /v1/party/fishing/listings", 201, "{\"listing\":" + OWN + "}");
        assertTrue(told(then -> link.post(new Draft("fishing", "Any", 5, 1, List.of("chill"),
                Map.of("skyblock.level", 100.0), "hi", true), then)).ok());
        assertTrue(fake.requests.getLast().body().contains("\"requirements\":{\"skyblock.level\":100.0}"), fake.requests.getLast()::body);
        assertEquals("0b", board().mine().orElseThrow().listing().id());
        sockets.clients.getFirst().send("{\"type\":\"join.request\",\"listingId\":\"0b\",\"uuid\":\""
                + BackendJson.plain(OTHER) + "\",\"name\":\"Asker\",\"at\":1}");
        until(() -> !board().mine().orElseThrow().requests().isEmpty());
        fake.answer("POST /v1/party/fishing/listings/mine/requests/" + BackendJson.plain(OTHER) + "/accept", 200, "{}");
        assertTrue(told(then -> link.invited(OTHER, then)).ok());
        assertTrue(board().mine().orElseThrow().requests().getFirst().invited());
        sockets.clients.getFirst().send("{\"type\":\"join.withdrawn\",\"listingId\":\"0b\",\"uuid\":\""
                + BackendJson.plain(OTHER) + "\",\"name\":\"Asker\"}");
        until(() -> board().mine().orElseThrow().requests().isEmpty());
        fake.answer("PATCH /v1/party/fishing/listings/mine", 200, "{\"removed\":\"0b\"}");
        assertTrue(told(then -> link.change(Change.filled(5), then)).ok());
        assertTrue(board().mine().isEmpty());
        assertTrue(told(link::close).ok(), "nothing open is as good as closed");
        assertFalse(told(then -> link.change(Change.NONE, then)).ok());
    }

    @Test
    void anOwnListingKeepsTheConnectionAndBringsItsRequests() {
        sockets.greeting = snapshot(THEIRS, OWN);
        fake.answer(REQUESTS, 200, "{\"requests\":[{\"uuid\":\"" + BackendJson.plain(OTHER)
                + "\",\"name\":\"Asker\",\"at\":1,\"accepted\":true},{\"uuid\":\"x\",\"name\":\"a b\"}]}");
        var look = link.open();
        until(() -> board().mine().isPresent() && !board().mine().get().requests().isEmpty());
        assertEquals(1, board().mine().orElseThrow().requests().size());
        assertTrue(board().mine().orElseThrow().requests().getFirst().invited());
        look.close();
        clock.pass(PartyLink.LINGER);
        tick();
        assertEquals(Link.LIVE, link.link());
    }

    @Test
    void aRefusalIsASentenceAndNoReasonToStayAway() {
        live();
        var theirs = board().listings().getFirst();
        fake.answer("POST /v1/party/diana/listings/0a/join", 429, "{\"error\":\"too_many_requests\"}");
        assertEquals(PartyLink.refusal("too_many_requests"), told(then -> link.ask(theirs, then)).problem());
        assertEquals(java.util.Set.of(), board().asked());
        assertEquals("on", client.status());
        assertEquals(Link.LIVE, link.link());
    }

    @Test
    void aBrokenConnectionComesBack() throws IOException {
        live();
        sockets.greeting = snapshot(OWN);
        sockets.clients.getFirst().close(4001);
        until(() -> board().mine().isPresent());
        assertEquals(2, sockets.asked.size());
        sockets.clients.get(1).close(4000);
        until(() -> link.link() == Link.CONNECTING);
        assertFalse(board().listings().isEmpty(), "what is known stays on the screen");
        clock.pass(Duration.ofSeconds(59));
        tick();
        assertEquals(2, sockets.asked.size(), "another game of this player took over");
        clock.pass(Duration.ofSeconds(1));
        until(() -> link.link() == Link.LIVE);
    }

    @Test
    void withoutSocketsTheListIsFetched() {
        sockets.status = 400;
        fake.answer("GET /v1/party/all/listings", 200, "{\"listings\":[" + THEIRS + "]}");
        link.open();
        until(() -> link.link() == Link.SLOW);
        assertEquals(1, board().listings().size());
        long before = fake.count("GET /v1/party/all/listings");
        clock.pass(PartyLink.FETCH);
        until(() -> fake.count("GET /v1/party/all/listings") > before);
        sockets.status = 101;
        clock.pass(Duration.ofMinutes(1));
        // The refusal of a try before that minute may arrive only now, and its wait begins then.
        until(() -> {
            clock.pass(Duration.ofMillis(1));
            return link.link() == Link.LIVE;
        });
    }

    @Test
    void aServerThatDiesIsNoNetworkWithoutSockets() throws IOException {
        live();
        sockets.status = 502;
        fake.answer("GET /v1/me", 502, "{}");
        sockets.clients.getFirst().close(1011);
        until(() -> link.link() == Link.CONNECTING);
        clock.pass(Duration.ofSeconds(10));
        until(() -> link.link() == Link.AWAY);
        assertEquals("on, last problem: away", client.status());
        assertEquals(0, fake.count("GET /v1/party/all/listings"), "no list is asked of a dead server");
        fake.answer("GET /v1/me", 200, "{}");
        fake.answer("GET /v1/party/all/listings", 200, "{\"listings\":[]}");
        clock.pass(Duration.ofMinutes(1));
        until(() -> link.link() == Link.SLOW);
    }

    @Test
    void aConnectionThatSaysNothingMoreIsReplaced() throws IOException {
        live();
        clock.pass(PartyLink.PING);
        until(() -> !sockets.clients.getFirst().heard.isEmpty());
        // Sent after the pong, so the pong has arrived when this has.
        sockets.clients.getFirst().send("{\"type\":\"listing.remove\",\"id\":\"0a\"}");
        until(() -> board().listings().isEmpty());
        sockets.mute = true;
        clock.pass(PartyLink.PING);
        until(() -> sockets.clients.getFirst().heard.size() == 2);
        clock.pass(PartyLink.PING);
        until(() -> link.link() == Link.CONNECTING);
        clock.pass(Duration.ofMinutes(1));
        until(() -> link.link() == Link.LIVE && sockets.clients.size() == 2);
    }

    @Test
    void aBlockedAccountIsTold() {
        fake.answer("POST /v1/auth/finish", 403, "{\"error\":\"banned\"}");
        link.open();
        until(() -> link.link() == Link.BLOCKED);
        assertEquals(List.of(), sockets.asked);
    }

    @Test
    void aServiceThatDoesNotAnswerIsLeftAloneForAWhile() {
        fake.answer("POST /v1/auth/start", 500, "{}");
        link.open();
        until(() -> link.link() == Link.AWAY);
        int asked = fake.requests.size();
        for (int i = 0; i < 50; i++) {
            tick();
        }
        assertEquals(asked, fake.requests.size(), "it waits before the next try");
        on.close();
        tick();
        assertEquals(Link.OFF, board().link());
    }
}
