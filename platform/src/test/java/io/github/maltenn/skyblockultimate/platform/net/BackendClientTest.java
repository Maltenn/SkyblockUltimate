package io.github.maltenn.skyblockultimate.platform.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.authlib.exceptions.AuthenticationException;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.core.Kernel;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchApplier;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchEntry;
import io.github.maltenn.skyblockultimate.core.data.RemoteDirectives;
import io.github.maltenn.skyblockultimate.core.data.VersionRange;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsInput;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsReport;
import io.github.maltenn.skyblockultimate.core.diagnostics.Scrubber;
import io.github.maltenn.skyblockultimate.core.setting.SettingsFeatureToggles;
import io.github.maltenn.skyblockultimate.core.value.ValueRegistry;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import net.minecraft.client.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The whole client over real HTTP against {@link FakeBackend}; no request ever leaves this PC. */
class BackendClientTest {
    private static final String LOOKUP = "POST /v1/cosmetics/lookup";
    private static final String START = "POST /v1/auth/start";
    private static final UUID OTHER = UUID.fromString("aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee");
    private static final UUID THIRD = UUID.fromString("aaaaaaaa-bbbb-4ccc-8ddd-ffffffffffff");

    @TempDir Path dir;
    private final FakeBackend.Clock clock = new FakeBackend.Clock();
    private final List<String> log = new ArrayList<>();
    private final List<String> said = new ArrayList<>();
    private final List<BackendClient.Listings> loaded = new ArrayList<>();
    private List<UUID> inView = List.of();
    private String accessToken = FakeBackend.ACCESS_TOKEN;
    private FakeBackend fake;
    private BackendClient client;
    private PrivacyDesk desk;
    private PartyLink parties;
    private Subscription on;

    @BeforeEach
    void start() throws IOException {
        fake = new FakeBackend(clock);
        client = client(Optional.of(fake.address()), Duration.ofSeconds(5));
        desk = new PrivacyDesk(client, dir, clock, said::add, client::agreed, () -> on.close());
        parties = new PartyLink(client, clock, () -> { });
    }

    @AfterEach
    void stop() {
        client.shutdown();
        fake.close();
    }

    private BackendClient client(Optional<URI> address, Duration timeout) {
        return new BackendClient(address, uri -> new BackendHttp(uri, "SkyblockUltimate/test", timeout),
                new SessionServiceJoin(() -> new User("Tester", FakeBackend.PLAYER, accessToken, Optional.empty(),
                        Optional.empty()), fake::join), clock, log::add);
    }

    private void switchOn() {
        on = client.start(loaded::add);
        client.lookups(true);
        client.place().ifPresent(client::agreed);
    }

    /** Ticks as the game would, at a stopped clock, until it is so. */
    private void until(BooleanSupplier done) {
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!done.getAsBoolean()) {
            assertTrue(System.nanoTime() < end, () -> "waited too long; said " + said + ", requests " + fake.lines());
            client.tick(true, () -> inView);
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    private void scan() {
        for (int i = 0; i < BackendClient.SCAN_TICKS; i++) {
            client.tick(true, () -> inView);
        }
    }

    /** Looks around twice, the debounce apart, so a lookup that is due goes out. */
    private void lookAround() {
        scan();
        clock.pass(CosmeticsCache.DEBOUNCE);
        scan();
    }

    private String say(Runnable command) {
        int before = said.size();
        command.run();
        until(() -> said.size() > before);
        return said.getLast();
    }

    private static String wears(UUID player, String slot, String id) {
        return "{\"players\":{\"" + BackendJson.plain(player) + "\":{\"" + slot + "\":\"" + id + "\"}}}";
    }

    private void everythingAtOnce() {
        inView = List.of(OTHER);
        client.watch();
        lookAround();
        client.load("diana");
        desk.export();
        desk.leaderboard(Optional.of(true));
        desk.delete();
        desk.confirmDelete();
        scan();
    }

    @Test
    void offMakesNoRequest() {
        everythingAtOnce();
        assertEquals("off", client.status());
        assertTrue(said.contains(Kind.OFF.text), said::toString);
        assertEquals(List.of(), fake.lines());
        assertEquals(0, fake.joins.get());
    }

    @Test
    void switchedOnWithoutAgreeingItSaysWhatWouldBeSentAndSendsNothing() {
        on = client.start(loaded::add);
        client.lookups(true);
        client.agreed("https://another.example/");
        everythingAtOnce();
        assertTrue(said.contains(Kind.NOT_AGREED.text), said::toString);
        assertEquals("on, not agreed yet", client.status());
        said.clear();
        desk.remind();
        desk.remind();
        assertEquals(4, said.size(), "once: " + said);
        assertTrue(said.getFirst().contains(fake.address().toString()) && said.getFirst().contains("account id"),
                said::toString);
        assertEquals(List.of(), fake.lines());
        assertEquals(0, fake.joins.get());
        desk.agree();
        assertEquals("on", client.status());
        lookAround();
        until(() -> fake.lines().contains(LOOKUP));
    }

    @Test
    void withoutAnAddressNothingIsEverConnected() {
        var touched = new CopyOnWriteArrayList<String>();
        client = new BackendClient(Optional.empty(), uri -> {
            touched.add("connected to " + uri);
            throw new AssertionError();
        }, new SessionServiceJoin(() -> {
            touched.add("account read");
            throw new AssertionError();
        }, (id, token, server) -> touched.add("joined")), clock, log::add);
        desk = new PrivacyDesk(client, dir, clock, said::add, client::agreed, () -> { });
        switchOn();
        everythingAtOnce();
        assertEquals("no address", client.status());
        assertTrue(said.contains(Kind.NO_ADDRESS.text), said::toString);
        client.shutdown();
        assertEquals(List.of(), touched);
        assertEquals(List.of(), log);
    }

    @Test
    void switchedOnItStillWaitsForSomethingToAsk() {
        switchOn();
        inView = List.of(OTHER);
        lookAround();
        assertEquals(List.of(), fake.lines(), "nobody watches cosmetics");
        client.lookups(false);
        client.watch();
        lookAround();
        assertEquals(List.of(), fake.lines(), "the player does not want others looked up");
        client.lookups(true);
        for (int i = 0; i < 100; i++) {
            client.tick(false, () -> inView);
        }
        assertEquals(List.of(), fake.lines(), "not on SkyBlock");
    }

    @Test
    void theKillSwitchAndTheSettingTurnItOff() {
        var kernel = new Kernel(List.of(OnlineFeatures.module(() -> client, () -> parties)), (owner, during, error) -> {
            throw new AssertionError(during, error);
        });
        var values = new ValueRegistry(kernel.clientThread());
        kernel.services().register(Values.class, values);
        kernel.features().setContext(GameContext.skyblock("hub"));
        kernel.features().refresh();
        assertEquals("off", client.status(), "off by default");

        kernel.settings().set(OnlineFeatures.SWITCH, true);
        kernel.features().refresh();
        assertEquals("on, not agreed yet", client.status());
        assertFalse(client.load("diana"));
        kernel.settings().set(OnlineFeatures.AGREED, fake.address().toString());
        assertEquals("on", client.status());
        parties.tick();
        assertEquals(PartyFinder.Link.IDLE, values.get(PartyFinder.BOARD).orElseThrow().link());

        var kill = new RemoteDirectives(List.of(new KillSwitchEntry(Id.of("online"), KillSwitchEntry.Kind.FEATURE,
                "online.account", VersionRange.ALL, "test", LocalDate.EPOCH)), List.of(), Map.of(), List.of());
        var all = kernel.modules().getFirst().features();
        KillSwitchApplier.apply(kill, all, new SettingsFeatureToggles(kernel.settings()));
        kernel.features().refresh();
        assertEquals("off", client.status());
        assertTrue(values.get(PartyFinder.BOARD).isEmpty());
        int before = fake.requests.size();
        clock.pass(Duration.ofMinutes(1));
        everythingAtOnce();
        assertFalse(client.load("diana"));
        assertEquals(before, fake.requests.size());

        KillSwitchApplier.apply(RemoteDirectives.NONE, all, new SettingsFeatureToggles(kernel.settings()));
        kernel.features().refresh();
        assertEquals("on", client.status(), "the player's choice comes back");
        kernel.features().shutdown();
        assertEquals("off", client.status());
    }

    @Test
    void switchedOffInTheMiddleOfSigningInStopsThere() {
        switchOn();
        fake.stallMillis = 200;
        desk.export();
        until(() -> !fake.requests.isEmpty());
        on.close();
        until(() -> !said.isEmpty());
        assertEquals(Kind.STOPPED.text, said.getLast());
        assertEquals(List.of(START), fake.lines());
        assertEquals(0, fake.joins.get());
    }

    @Test
    void signsInOnceAndRenewsBeforeTheEnd() {
        switchOn();
        fake.answer("GET /v1/me", 200, "{\"leaderboardOptIn\":false}");
        Runnable ask = () -> desk.leaderboard(Optional.empty());
        assertEquals("Your name stays off leaderboards.", say(ask));
        assertEquals(List.of(START, "POST /v1/auth/finish", "GET /v1/me"), fake.lines());
        say(ask);
        assertEquals(1, fake.count(START), "one session for all requests");
        clock.pass(Duration.ofHours(12).minusMinutes(4));
        say(ask);
        assertEquals(2, fake.count(START), "renewed before it ran out");

        fake.session = "ended elsewhere";
        assertEquals("Your name stays off leaderboards.", say(ask), "a session the server ended is renewed too");
        assertEquals(3, fake.count(START));

        // The server's clock is a day behind ours: its sessions look long over.
        fake.sessionMillis = -24 * 3600_000L;
        clock.pass(Duration.ofHours(12));
        say(ask);
        say(ask);
        assertEquals(4, fake.count(START), "a wrong clock is no sign-in per request");
    }

    @Test
    void aSessionTheServerNeverAcceptsIsNoLoop() {
        switchOn();
        Runnable ask = () -> desk.leaderboard(Optional.empty());
        fake.answer("POST /v1/auth/finish", 200, "{\"token\":\"other\",\"uuid\":\"" + BackendJson.plain(FakeBackend.PLAYER)
                + "\",\"expires\":0}");
        assertEquals(Kind.SIGN_IN.text, say(ask));
        assertEquals(1, fake.count(START));
        fake.answer("POST /v1/auth/finish", 200, "{\"token\":\"other\",\"uuid\":\"" + BackendJson.plain(OTHER) + "\"}");
        assertEquals(Kind.SIGN_IN.text, say(ask), "another player's session");
        assertEquals(1, fake.count("GET /v1/me"));
    }

    @Test
    void theAccessTokenGoesToMojangOnly() throws IOException {
        switchOn();
        fake.answer("POST /v1/privacy/export", 200, "{\"account\":{\"name\":\"Tester\"}}");
        String saved = say(desk::export);
        assertEquals(1, fake.joins.get(), "it did reach Mojang");
        say(() -> desk.leaderboard(Optional.empty()));
        String session = fake.session;

        // Mojang refuses and quotes the token, as a careless library could.
        accessToken = FakeBackend.ACCESS_TOKEN + "-expired";
        fake.session = "";
        assertEquals(Kind.SIGN_IN.text, say(desk::export));
        BackendException thrown = null;
        try {
            new SessionServiceJoin(() -> new User("Tester", FakeBackend.PLAYER, accessToken, Optional.empty(),
                    Optional.empty()), (id, token, server) -> {
                        throw new AuthenticationException("refused " + token, new IOException(token));
                    }).join(new MojangJoin.Account("Tester", FakeBackend.PLAYER), "0".repeat(40));
        } catch (BackendException e) {
            thrown = e;
        }
        assertEquals(Kind.SIGN_IN.text, thrown.getMessage());
        assertNull(thrown.getCause());
        assertEquals(0, thrown.getSuppressed().length);

        var everything = new StringBuilder();
        fake.requests.forEach(r -> everything.append(r.text()));
        assertFalse(everything.toString().contains(FakeBackend.ACCESS_TOKEN), "sent to our server");
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                everything.append(file).append(Files.readString(file));
            }
        }
        assertTrue(everything.toString().contains(session), "our own session goes to our server");
        assertTrue(saved.contains("online-data-2026-12-23"), saved);
        String shown = log + " " + said + " " + diagnostics();
        assertTrue(shown.contains("on, last problem: sign_in"), shown);
        for (String secret : List.of(FakeBackend.ACCESS_TOKEN, session)) {
            assertFalse(shown.contains(secret), shown);
        }
        try (var files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertFalse(Files.readString(file).contains(FakeBackend.ACCESS_TOKEN));
                assertFalse(Files.readString(file).contains(session));
            }
        }
    }

    private String diagnostics() {
        var input = new DiagnosticsInput(new DiagnosticsInput.Versions("1", "26.4", "1", "1", "25", "v", "os", "x", false),
                List.of(), List.of(new DiagnosticsInput.HookLine("Online features", "WORKING", client.status())),
                new DiagnosticsInput.DataLine(1, "bundled", true, "ok", Map.of(), List.of(), List.of(), List.of()),
                List.of(), List.of(), new DiagnosticsInput.Location(GameContext.NOWHERE, "", "", "", ""),
                new DiagnosticsInput.Patterns(List.of(), List.of(), Map.of()),
                new DiagnosticsInput.Session(0, 0, false, false, 0, 0), List.of(), List.of(), 0);
        return new DiagnosticsReport(input, new Scrubber("Nobody", OTHER.toString(), "C:/none", "none", null)).fullText();
    }

    @Test
    void looksUpPlayersInViewInOneRequestAndRemembers() {
        switchOn();
        fake.answer(LOOKUP, 200, wears(OTHER, "hat", "hat.party_hat"));
        client.watch();
        inView = List.of(OTHER, THIRD);
        scan();
        assertEquals(List.of(), fake.lines(), "waits for more players first");
        lookAround();
        until(() -> !client.equipped(OTHER).isEmpty());
        assertEquals(Map.of("hat", "hat.party_hat"), client.equipped(OTHER));
        assertEquals(Map.of(), client.equipped(THIRD));
        var sent = JsonParser.parseString(fake.requests.getLast().body()).getAsJsonObject().getAsJsonArray("uuids");
        assertEquals(List.of(BackendJson.plain(OTHER), BackendJson.plain(THIRD)),
                sent.asList().stream().map(e -> e.getAsString()).toList());

        lookAround();
        assertEquals(1, fake.count(LOOKUP), "known players are not asked about again");
        clock.pass(CosmeticsCache.WEARS);
        lookAround();
        until(() -> fake.count(LOOKUP) == 2);
        assertFalse(fake.requests.getLast().body().contains(BackendJson.plain(THIRD)), "who wears nothing keeps longer");

        on.close();
        assertEquals(Map.of(), client.equipped(OTHER), "off forgets everybody");
    }

    @Test
    void aCrowdIsAskedAboutAHundredAtATime() {
        var cache = new CosmeticsCache();
        var crowd = IntStream.range(0, 230).mapToObj(i -> new UUID(0x4000, i)).toList();
        cache.due(crowd, clock.now);
        var sizes = new ArrayList<Integer>();
        for (int i = 0; i < 4; i++) {
            clock.pass(CosmeticsCache.DEBOUNCE);
            cache.due(crowd, clock.now);
            clock.pass(CosmeticsCache.DEBOUNCE);
            var due = cache.due(crowd, clock.now);
            sizes.add(due.size());
            cache.answer(due, Map.of(), clock.now);
        }
        assertEquals(List.of(100, 100, 30, 0), sizes);
    }

    @Test
    void backsOffWhenTheServerIsAwayAndTheGameNeverWaits() {
        client.shutdown();
        client = client(Optional.of(fake.address()), Duration.ofMillis(300));
        desk = new PrivacyDesk(client, dir, clock, said::add, client::agreed, () -> on.close());
        parties = new PartyLink(client, clock, () -> { });
        switchOn();
        client.watch();
        inView = List.of(OTHER);
        fake.stallMillis = 3000;
        long before = System.nanoTime();
        lookAround();
        assertTrue(System.nanoTime() - before < Duration.ofMillis(250).toNanos(), "the game thread waited");
        until(() -> client.status().endsWith("away"));
        assertEquals(1, fake.requests.size());
        lookAround();
        assertEquals(1, fake.requests.size(), "quiet for a while");
        clock.pass(BackendClient.FIRST_WAIT);
        lookAround();
        until(() -> fake.requests.size() == 2);
        assertEquals(1, log.size(), "one line, not one per try: " + log);
        assertEquals(Kind.AWAY.text, say(desk::export), "a command is still tried");
    }

    @Test
    void waitsAsLongAsTheServerAsks() {
        switchOn();
        fake.answer(START, 503, "{\"error\":\"disabled\"}", 600);
        assertEquals(Kind.CLOSED.text, say(desk::export));
        assertEquals(Kind.BUSY.text, say(desk::export));
        on.close();
        switchOn();
        assertEquals(Kind.BUSY.text, say(desk::export), "switching off and on is no way around it");
        assertEquals(1, fake.requests.size());
        clock.pass(Duration.ofMinutes(10));
        say(desk::export);
        assertEquals(2, fake.requests.size());
    }

    @Test
    void deletingAsksOnceMoreAndDoesNotSignInAgain() {
        switchOn();
        client.watch();
        inView = List.of(OTHER);
        desk.confirmDelete();
        assertTrue(said.getLast().startsWith("Nothing deleted"), said::toString);
        desk.delete();
        clock.pass(PrivacyDesk.CONFIRM_WITHIN);
        desk.confirmDelete();
        assertTrue(said.getLast().startsWith("Nothing deleted"), said::toString);
        desk.delete();
        assertEquals(List.of(), fake.lines(), "nothing is sent before the second command");
        assertTrue(say(desk::confirmDelete).startsWith("Your online account is deleted"), said::toString);
        assertEquals("POST /v1/privacy/delete", fake.lines().getLast());
        assertEquals("off", client.status());
        int requests = fake.requests.size();
        lookAround();
        desk.confirmDelete();
        assertEquals(requests, fake.requests.size(), "no new account by itself, and one confirmation is one delete");
    }

    @Test
    void aFailedDeleteIsNotReportedAsDone() {
        switchOn();
        fake.answer("POST /v1/privacy/delete", 500, "{\"error\":\"internal\"}");
        desk.delete();
        assertEquals("Not confirmed as deleted. " + Kind.AWAY.text, say(desk::confirmDelete));
        assertTrue(client.status().startsWith("on"));
    }

    @Test
    void exportAndLeaderboard() throws IOException {
        switchOn();
        fake.answer("POST /v1/privacy/export", 200, "{\"account\":{\"name\":\"Tester\"}}");
        String saved = say(desk::export);
        Path file = Path.of(saved.substring(saved.indexOf(": ") + 2));
        assertEquals("Tester", JsonParser.parseString(Files.readString(file)).getAsJsonObject()
                .getAsJsonObject("account").get("name").getAsString());
        fake.answer("PUT /v1/privacy/leaderboard", 200, "{\"leaderboardOptIn\":true}");
        assertEquals("Your name may appear on leaderboards.", say(() -> desk.leaderboard(Optional.of(true))));
        assertEquals("{\"optIn\":true}", fake.requests.getLast().body());
    }

    @Test
    void listingsAreReadAndCheckedOneByOne() {
        switchOn();
        String good = "{\"id\":\"0a1b2c3d4e5f6071\",\"leaderUuid\":\"" + BackendJson.plain(OTHER)
                + "\",\"leaderName\":\"Leader_1\",\"tier\":\"T4\",\"slots\":{\"max\":5,\"filled\":2},\"tags\":[\"chill\",7],"
                + "\"requirements\":{\"skill.combat\":40},\"note\":\"hi\",\"voice\":{\"invite\":\"https://discord.gg/abc\"},"
                + "\"created\":1000,\"expires\":2000}";
        String badName = good.replace("Leader_1", "a b\\nc");
        String badLink = good.replace("discord.gg", "evil.example");
        fake.answer("GET /v1/party/slayer/listings", 200, "{\"listings\":[" + good + "," + badName + ",5," + badLink + "]}");
        assertFalse(client.load("../me"));
        assertTrue(client.load("slayer"));
        assertFalse(client.load("slayer"), "one at a time");
        until(() -> !loaded.isEmpty());
        var listings = loaded.getFirst().listings();
        assertEquals(2, listings.size());
        assertEquals("Leader_1", listings.getFirst().leaderName());
        assertEquals(OTHER, listings.getFirst().leader());
        assertEquals(List.of("chill"), listings.getFirst().tags());
        assertEquals(Map.of("skill.combat", 40.0), listings.getFirst().requirements());
        assertEquals(Optional.of("https://discord.gg/abc"), listings.getFirst().voiceInvite());
        assertEquals(Optional.empty(), listings.get(1).voiceInvite());
    }

    @Test
    void onlySafeAddressesCount() {
        assertEquals("https", BackendAddress.current().orElseThrow().getScheme(), "the built-in address is a good one");
        assertEquals(Optional.empty(), BackendAddress.parse(""));
        for (String bad : List.of("http://example.com", "https://me:pw@example.com", "https://example.com/v1", "ftp://x",
                "https://example.com?x=1", "mailto:a@b", "http://localhost.example.com", "not an address")) {
            assertEquals(Optional.empty(), BackendAddress.parse(bad), bad);
        }
        assertEquals(URI.create("https://example.com/"), BackendAddress.parse("https://example.com").orElseThrow());
        assertEquals(URI.create("http://localhost:8787/"), BackendAddress.parse("http://localhost:8787/").orElseThrow());
    }

    @Test
    void theHoldAfterADeleteOutlastsAPauseARestartAndTheKillSwitch() {
        var kernel = online();
        var settings = kernel.settings();
        settings.set(OnlineFeatures.SWITCH, true);
        settings.set(OnlineFeatures.AGREED, fake.address().toString());
        kernel.features().refresh();
        fake.answer("POST /v1/privacy/delete", 500, "{}");
        boolean[] answered = {false};
        client.delete(result -> answered[0] = true);
        until(() -> answered[0]);
        assertEquals("on, delete not confirmed yet", client.status());

        settings.set(io.github.maltenn.skyblockultimate.core.PauseGate.SWITCH, true);
        assertEquals("off", client.status());
        settings.set(io.github.maltenn.skyblockultimate.core.PauseGate.SWITCH, false);
        assertEquals("on, delete not confirmed yet", client.status(), "a pause that ran out is no decision");
        clock.pass(Duration.ofHours(1));
        assertFalse(client.load("diana"));

        settings.override(OnlineFeatures.SWITCH, false); // the kill switch
        kernel.features().refresh();
        settings.clearOverride(OnlineFeatures.SWITCH);
        kernel.features().refresh();
        assertEquals("on, delete not confirmed yet", client.status());

        String saved = settings.toJson();
        kernel.features().shutdown();
        var next = online();
        next.settings().loadJson(saved);
        next.features().refresh();
        assertEquals("on, delete not confirmed yet", client.status(), "nor is a restart of the game");

        next.settings().set(OnlineFeatures.SWITCH, false);
        next.features().refresh();
        next.settings().set(OnlineFeatures.SWITCH, true);
        next.features().refresh();
        assertEquals("on", client.status(), "off and on again is");
        next.features().shutdown();
    }

    private Kernel online() {
        var kernel = new Kernel(List.of(OnlineFeatures.module(() -> client, () -> parties)), (owner, during, error) -> {
            throw new AssertionError(during, error);
        });
        kernel.services().register(Values.class, new ValueRegistry(kernel.clientThread()));
        kernel.features().setContext(GameContext.skyblock("hub"));
        OnlineFeatures.endHoldWhenOff(kernel.settings());
        return kernel;
    }
}
