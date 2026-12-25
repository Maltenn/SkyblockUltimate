package io.github.maltenn.skyblockultimate.platform.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.minecraft.client.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The backend being busy, half broken or strange, and the player changing things meanwhile. */
class BackendFaultsTest {
    private static final String LOOKUP = "POST /v1/cosmetics/lookup";
    private static final String START = "POST /v1/auth/start";
    private static final String DELETE = "POST /v1/privacy/delete";
    private static final String EXPORT = "POST /v1/privacy/export";
    private static final UUID OTHER = UUID.fromString("aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee");

    @TempDir Path dir;
    private final FakeBackend.Clock clock = new FakeBackend.Clock();
    private final List<String> said = new ArrayList<>();
    private final List<PartyFinder.Listings> loaded = new ArrayList<>();
    private UUID player = FakeBackend.PLAYER;
    private FakeBackend fake;
    private BackendClient client;
    private PrivacyDesk desk;
    private Subscription on;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeBackend(clock);
        client = new BackendClient(Optional.of(fake.address()),
                uri -> new BackendHttp(uri, "SkyblockUltimate/test", Duration.ofSeconds(5)),
                new SessionServiceJoin(() -> new User("Tester", player, FakeBackend.ACCESS_TOKEN, Optional.empty(),
                        Optional.empty()), fake::join), clock, line -> { });
        desk = new PrivacyDesk(client, dir, clock, said::add, client::agreed, () -> on.close());
        switchOn();
        client.watch();
    }

    private void switchOn() {
        on = client.start(loaded::add);
        client.lookups(true);
        client.agreed(client.place().orElseThrow());
    }

    @AfterEach
    void stop() {
        client.shutdown();
        fake.close();
    }

    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, () -> "waited too long; said " + said + ", requests " + fake.lines());
            client.tick(false, List::of);
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    private String say(Runnable command) {
        int before = said.size();
        command.run();
        until(() -> said.size() > before);
        return said.getLast();
    }

    private void lookAround() {
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < BackendClient.SCAN_TICKS; i++) client.tick(true, () -> List.of(OTHER));
            clock.pass(CosmeticsCache.DEBOUNCE);
        }
        for (int i = 0; i < BackendClient.SCAN_TICKS; i++) client.tick(true, () -> List.of(OTHER));
    }

    /** Whether a lookup nobody typed goes out within a moment. */
    private boolean looksUp() {
        int before = fake.requests.size();
        lookAround();
        try {
            Thread.sleep(150);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        client.tick(false, List::of);
        return fake.requests.size() > before;
    }

    @Test
    void aTooLargeRetryAfterStillCounts() {
        fake.answer(EXPORT, 429, "{\"error\":\"too_many_requests\"}", "99999999999");
        assertEquals(Kind.BUSY.text, say(desk::export));
        int sent = fake.requests.size();
        assertEquals(Kind.BUSY.text, say(desk::export));
        clock.pass(Duration.ofMinutes(59));
        assertEquals(Kind.BUSY.text, say(desk::export));
        assertEquals(sent, fake.requests.size());
        clock.pass(Duration.ofMinutes(1));
        fake.answer(EXPORT, 200, "{}");
        assertTrue(say(desk::export).startsWith("Saved"), "an hour at most");
    }

    @Test
    void aRetryAfterCanBeADateOrNonsense() {
        fake.answer(EXPORT, 429, "{}", java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.format(
                java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC).plusMinutes(10)));
        say(desk::export);
        int sent = fake.requests.size();
        say(desk::export);
        assertEquals(sent, fake.requests.size(), "ten minutes by the server's own clock");
        clock.pass(Duration.ofMinutes(11));
        for (String nonsense : List.of("-600", "soon")) {
            fake.answer(EXPORT, 429, "{}", nonsense);
            say(desk::export);
            sent += 2; // the nonce and the export
            assertEquals(sent, fake.requests.size(), nonsense + " is no wait for somebody who asks again");
        }
    }

    @Test
    void commandsAlreadyInTheQueueHeedTheRequestToWait() {
        fake.answer(START, 429, "{\"error\":\"too_many_requests\"}", 60);
        fake.stallMillis = 100;
        for (int i = 0; i < 5; i++) desk.export();
        until(() -> said.size() == 5);
        assertEquals(List.of(START), fake.lines());
        assertEquals(List.of(Kind.BUSY.text), said.stream().distinct().toList());
        fake.stallMillis = 0;
        fake.forget(START);
        clock.pass(Duration.ofMinutes(1));
        fake.answer(EXPORT, 200, "{}");
        assertTrue(say(desk::export).startsWith("Saved"));
    }

    @Test
    void aClockSetBackDoesNotStretchTheWait() {
        clock.pass(Duration.ofDays(30));
        fake.answer(EXPORT, 429, "{}", 60);
        say(desk::export);
        clock.pass(Duration.ofDays(-30));
        fake.answer(EXPORT, 200, "{}");
        assertTrue(say(desk::export).startsWith("Saved"));
    }

    @Test
    void afterAnUnclearDeleteNothingMakesANewAccount() {
        fake.answer(LOOKUP, 200, "{\"players\":{}}");
        fake.answer(DELETE, 500, "{\"error\":\"internal\"}");
        desk.delete();
        assertTrue(say(desk::confirmDelete).startsWith("Not confirmed as deleted."), said::toString);
        fake.session = ""; // the account was gone all the same
        int sent = fake.requests.size();
        for (int i = 0; i < 3; i++) {
            clock.pass(Duration.ofHours(1));
            assertFalse(looksUp(), () -> "a lookup would sign in and make a new account: " + fake.lines());
            assertFalse(client.load("diana"));
        }
        assertEquals(sent, fake.requests.size());
        assertTrue(client.status().contains("delete"), client.status());
        fake.forget(DELETE);
        desk.delete();
        assertTrue(say(desk::confirmDelete).startsWith("Your online account is deleted"), said::toString);
        assertEquals("off", client.status());
        switchOn();
        assertTrue(looksUp(), "switching on again is the player's choice");
    }

    @Test
    void aLookupWaitsWhileADeleteIsUnderWay() {
        fake.stallMillis = 100;
        fake.answer(DELETE, 500, "{}");
        desk.delete();
        desk.confirmDelete();
        lookAround();
        until(() -> said.getLast().startsWith("Not confirmed"));
        assertFalse(looksUp());
        assertEquals(0, fake.count(LOOKUP));
    }

    @Test
    void aBannedAccountDoesNotSilenceTheNextOne() {
        fake.answer("POST /v1/auth/finish", 403, "{\"error\":\"banned\"}");
        assertEquals(Kind.BANNED.text, say(() -> desk.leaderboard(Optional.empty())));
        clock.pass(Duration.ofHours(1));
        assertFalse(looksUp());
        fake.forget("POST /v1/auth/finish");
        player = OTHER; // an account switcher in the running game
        assertTrue(looksUp());
    }

    @Test
    void aBannedPlayerCanStillExportAndDelete() {
        fake.answer("POST /v1/auth/finish", 403, "{\"error\":\"banned\"}");
        say(() -> desk.leaderboard(Optional.empty()));
        assertTrue(say(desk::export).startsWith("Saved"), said::toString);
        clock.pass(Duration.ofHours(1));
        assertFalse(looksUp(), "an export does not mean that the ban is over");
        fake.answer(DELETE, 200, "{\"kept\":[\"clientPurchases\",\"ban\"],\"note\":\"\"}");
        desk.delete();
        said.clear();
        say(desk::confirmDelete);
        assertEquals(List.of("Your online account is deleted. Online features are off now.",
                "The block stays: the service keeps your account id for it.",
                "Your purchase of the client stays on record, so you keep it."), said);
        assertEquals("off", client.status());
    }

    @Test
    void deletingMakesNoAccountFirst() {
        desk.delete();
        say(desk::confirmDelete);
        assertEquals(List.of(START, DELETE), fake.lines());
    }

    @Test
    void oddNumbersCostOnlyTheirOwnListing() {
        String good = "{\"id\":\"0a\",\"leaderUuid\":\"" + BackendJson.plain(OTHER) + "\",\"leaderName\":\"Leader_1\","
                + "\"tier\":\"T4\",\"slots\":{\"max\":5,\"filled\":2},\"requirements\":{\"a\":1e999,\"b\":4},"
                + "\"created\":1000,\"expires\":2000}";
        var listings = BackendJson.listings(JsonParser.parseString("{\"listings\":[" + good.replace(":5,", ":1e99999,") + ","
                + good.replace(":5,", ":-4,") + "," + good.replace(":5,", ":4294967301,") + "," + good + "]}").getAsJsonObject());
        assertEquals(1, listings.size());
        assertEquals(5, listings.getFirst().slotsMax());
        assertEquals(java.util.Map.of("b", 4.0), listings.getFirst().requirements());
    }

    @Test
    void aHugeOrBottomlessAnswerIsJustNoAnswer() {
        fake.answer(EXPORT, 200, "[".repeat(200_000));
        assertTrue(say(desk::export).startsWith("The online service"), said::toString);
        fake.answer(EXPORT, 200, "{\"a\":\"" + "x".repeat(5 * 1024 * 1024) + "\"}");
        assertEquals(Kind.AWAY.text, say(desk::export));
        fake.answer(DELETE, 200, "<html>Welcome to the hotel network</html>");
        desk.delete();
        assertTrue(say(desk::confirmDelete).startsWith("Not confirmed as deleted."), "somebody else's page is no yes");
    }

    @Test
    void afterShutdownNothingStartsAgain() throws InterruptedException {
        fake.stallMillis = 300;
        desk.export();
        until(() -> !fake.requests.isEmpty());
        client.shutdown();
        long end = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals("Skyblock Ultimate online"))) {
            assertTrue(System.nanoTime() < end, "the thread is still there");
            Thread.sleep(5);
        }
        switchOn();
        assertEquals(Kind.STOPPED.text, say(desk::export));
        assertEquals(List.of(START), fake.lines());
    }
}
