package io.github.maltenn.skyblockultimate.platform.net;

import com.mojang.authlib.GameProfile;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;

/**
 * The backend client in the running game, against a small server on this PC and nothing else: what players near wear,
 * party listings, the sign-in and every way the server can fail. "Mojang" is part of the test.
 */
public final class CosmeticsCacheGameTest {
    private static final String LOOKUP = "POST /v1/cosmetics/lookup";
    private static final String ACTIVITY = PartyFinder.ACTIVITIES.stream().sorted().findFirst().orElseThrow();
    private static final String LISTINGS = "GET /v1/party/" + ACTIVITY + "/listings";
    private static final String EXPORT = "POST /v1/privacy/export";
    /** Something only a session gets; an export is proven by the join alone. */
    private static final String ME = "GET /v1/me";
    private static final String FINISH = "POST /v1/auth/finish";
    private static final String START = "POST /v1/auth/start";
    private static final String NONCE = "0123456789abcdef0123456789abcdef01234567";
    private static final UUID NEAR = UUID.fromString("aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee");
    private static final UUID NPC = UUID.fromString("aaaaaaaa-bbbb-2ccc-8ddd-eeeeeeeeeeee");

    private record Answer(int status, String body, String retryAfter) {
    }

    private final ClientGameTestContext context;
    private final BiConsumer<String, Boolean> check;
    private final Map<String, Answer> answers = new ConcurrentHashMap<>();
    private final List<String> requests = new CopyOnWriteArrayList<>();
    private final List<String> hosts = new CopyOnWriteArrayList<>();
    private final List<String> joined = new CopyOnWriteArrayList<>();
    private final List<String> logged = new ArrayList<>();
    private final List<BackendClient.Listings> loaded = new ArrayList<>();
    private volatile Instant now = Instant.parse("2026-12-25T12:00:00Z");
    private volatile long stallMillis;
    private volatile boolean mojangRefuses;
    private BackendClient backend;

    public CosmeticsCacheGameTest(ClientGameTestContext context, BiConsumer<String, Boolean> check) {
        this.context = context;
        this.check = check;
    }

    public void run() {
        ExecutorService threads = Executors.newCachedThreadPool(Thread.ofPlatform().daemon().name("sbu-test-server").factory());
        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        server.setExecutor(threads);
        server.createContext("/", this::handle);
        server.start();
        try {
            var address = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
            cache();
            lookups(address);
            listings(address);
            failures(address);
            signIn(address);
            timeouts(address);
            check.accept("every request went to this PC " + hosts.stream().distinct().toList(),
                    !hosts.isEmpty() && hosts.stream().allMatch(address.getAuthority()::equals));
        } finally {
            context.runOnClient(c -> {
                if (backend != null) backend.shutdown();
            });
            server.stop(0);
            threads.shutdownNow();
        }
    }

    private void cache() {
        var cache = new CosmeticsCache();
        var cape = Map.of("cape", "ember");
        check.accept("a player who just came is not asked about yet", cache.due(List.of(NEAR), now).isEmpty());
        check.accept("after a moment he is", cache.due(List.of(NEAR), now.plus(CosmeticsCache.DEBOUNCE)).equals(List.of(NEAR)));
        check.accept("who left meanwhile is forgotten", cache.due(List.of(), now).isEmpty()
                && cache.due(List.of(NEAR), now.plus(CosmeticsCache.DEBOUNCE)).isEmpty());
        var crowd = java.util.stream.IntStream.range(0, 250).mapToObj(i -> new UUID(0x4000, i)).toList();
        var first = cache.due(crowd, now.plusSeconds(10));
        check.accept("a crowd goes a hundred at a time", first.equals(crowd.subList(0, CosmeticsCache.BATCH)));
        cache.answer(first, Map.of(crowd.getFirst(), cape), now);
        check.accept("then the next hundred", cache.due(crowd, now).isEmpty()
                && cache.due(crowd, now.plusSeconds(2)).equals(crowd.subList(100, 200)));
        var wears = List.of(crowd.get(0), crowd.get(1));
        cache.due(wears, now);
        check.accept("who wears something is asked about again sooner",
                cache.due(wears, now.plus(CosmeticsCache.WEARS)).isEmpty()
                        && cache.due(wears, now.plus(CosmeticsCache.WEARS).plusSeconds(2)).equals(List.of(crowd.get(0))));
        check.accept("and keeps his cape until then", cache.equipped(crowd.getFirst()).equals(cape));
        cache.clear();
        check.accept("cleared is empty", cache.equipped(crowd.getFirst()).isEmpty());
    }

    /** With real entities in the world: only accounts in view are sent, an NPC never. */
    private void lookups(URI address) {
        start(address, Duration.ofSeconds(10));
        answer(LOOKUP, 200, "{\"players\":{\"" + BackendJson.plain(NEAR)
                + "\":{\"cape\":\"ember\",\"HAT\":\"no\",\"wings\":7,\"aura\":\"<b>\",\"pet\":{}},\"junk\":{\"cape\":\"x\"},"
                + "\"" + BackendJson.plain(NPC) + "\":5}}");
        context.runOnClient(c -> {
            for (var id : List.of(NEAR, NPC)) {
                var player = new RemotePlayer(c.level, new GameProfile(id, id == NEAR ? "Near" : "Shop"));
                player.setId(id == NEAR ? 1_200_001 : 1_200_002);
                player.snapTo(c.player.getX() + 3, c.player.getY(), c.player.getZ() + 3, 0, 0);
                c.level.addEntity(player);
            }
        });
        try {
            var watch = context.computeOnClient(c -> backend.watch());
            check.accept("what a near player wears is known", scan(() -> !backend.equipped(NEAR).isEmpty()));
            String sent = requests.stream().filter(r -> r.startsWith(LOOKUP)).findFirst().orElse("");
            check.accept("asked with the account in view and without the NPC", sent.contains(BackendJson.plain(NEAR))
                    && !sent.contains(BackendJson.plain(NPC)));
            check.accept("odd parts of the answer are left out " + backend.equipped(NEAR),
                    backend.equipped(NEAR).equals(Map.of("cape", "ember", "wings", "7")) && backend.equipped(NPC).isEmpty());
            check.accept("signed in once, through Mojang with a hash", joined.equals(List.of(SessionServiceJoin.serverId(NONCE)))
                    && count(START) == 1 && count(FINISH) == 1);
            answer(LOOKUP, 500, "{}");
            now = now.plus(CosmeticsCache.WEARS);
            check.accept("a failed lookup is heard", scan(() -> backend.status().contains("away")));
            check.accept("and the last answer stays", backend.equipped(NEAR).get("cape").equals("ember"));
            long asked = count(LOOKUP);
            settle(30);
            check.accept("nobody asks again at once", count(LOOKUP) == asked);
            answer(LOOKUP, 200, "{\"players\":{}}");
            now = now.plus(BackendClient.FIRST_WAIT);
            check.accept("after the wait it asks and learns that nothing is worn", scan(() -> backend.equipped(NEAR).isEmpty()));
            context.runOnClient(c -> {
                watch.close();
                watch.close();
            });
            asked = count(LOOKUP);
            now = now.plus(Duration.ofHours(1));
            settle(60);
            check.accept("without anybody watching nothing is asked", count(LOOKUP) == asked);
        } finally {
            context.runOnClient(c -> List.of(1_200_001, 1_200_002)
                    .forEach(id -> c.level.removeEntity(id, Entity.RemovalReason.DISCARDED)));
        }
    }

    private void listings(URI address) {
        start(address, Duration.ofSeconds(10));
        String good = "{\"id\":\"ab12\",\"leaderUuid\":\"" + BackendJson.plain(NEAR) + "\",\"leaderName\":\"Near\",\"tier\":\"F7\","
                + "\"slots\":{\"max\":5,\"filled\":2},\"tags\":[\"chill\",3,\"BAD TAG\",{}],\"requirements\":{\"cata\":30,\"x\":\"y\",\"n\":1e999},"
                + "\"note\":\"no \u00a7c please\",\"voice\":{\"invite\":\"https://evil.example/x\"},\"created\":1000,\"expires\":2000}";
        String voice = good.replace("https://evil.example/x", "https://discord.gg/abc-1").replace("no \u00a7c please", "hi");
        answer(LISTINGS, 200, "{\"listings\":[" + good + "," + voice + ",7,null,{},"
                + good.replace("\"Near\"", "\"Near; /pay me\"") + "," + good.replace("\"filled\":2", "\"filled\":9") + ","
                + good.replace("\"max\":5", "\"max\":1e300") + "]}");
        check.accept("no such activity is not asked for", !load("../../admin") && !load(""));
        check.accept("listings can be loaded", load(ACTIVITY));
        check.accept("not twice at once", !load(ACTIVITY));
        check.accept("they arrive", until(() -> loaded.size() == 1));
        var got = loaded.isEmpty() ? List.<PartyFinder.Listing>of() : loaded.getFirst().listings();
        check.accept("only the two whole ones " + got, got.size() == 2 && got.stream().allMatch(l -> l.leaderName().equals("Near")
                && l.slotsMax() == 5 && l.slotsFilled() == 2 && l.tier().equals("F7") && l.tags().equals(List.of("chill"))
                && l.requirements().equals(Map.of("cata", 30.0))));
        check.accept("a colour code in a note and a strange invite are left out", got.size() == 2 && got.get(0).note().isEmpty()
                && got.get(0).voiceInvite().isEmpty() && got.get(1).note().equals("hi")
                && got.get(1).voiceInvite().equals(Optional.of("https://discord.gg/abc-1")));
        now = now.plusSeconds(6);
        answer(LISTINGS, 200, "{\"listings\":\"soon\"}");
        load(ACTIVITY);
        check.accept("no list is an empty one", until(() -> loaded.size() == 2) && loaded.getLast().listings().isEmpty());
    }

    private void failures(URI address) {
        record Bad(String what, Answer answer, Kind kind) {
        }
        for (var bad : List.of(new Bad("a server error", new Answer(500, "oops", null), Kind.AWAY),
                new Bad("half an answer", new Answer(200, "{\"listings\":[", null), Kind.AWAY),
                new Bad("somebody's web page", new Answer(200, "<html>hi</html>", null), Kind.AWAY),
                new Bad("an array", new Answer(200, "[]", null), Kind.AWAY),
                new Bad("nesting without an end", new Answer(200, "[".repeat(200_000), null), Kind.AWAY),
                new Bad("a redirect", new Answer(302, "{}", null), Kind.REFUSED),
                new Bad("too many requests", new Answer(429, "{\"error\":\"too_many_requests\"}", null), Kind.BUSY),
                new Bad("a switched off service", new Answer(503, "{\"error\":\"disabled\"}", null), Kind.CLOSED),
                new Bad("an overloaded one", new Answer(503, "", null), Kind.AWAY),
                new Bad("a blocked account", new Answer(403, "{\"error\":\"banned\"}", null), Kind.BANNED),
                new Bad("a refusal", new Answer(403, "{\"error\":{\"a\":1}}", null), Kind.REFUSED),
                new Bad("not found", new Answer(404, "null", null), Kind.REFUSED))) {
            start(address, Duration.ofSeconds(10));
            // A ban ends every session, so the server says it at the next sign-in.
            answers.put(bad.kind == Kind.BANNED ? FINISH : LISTINGS, bad.answer);
            load(ACTIVITY);
            String word = bad.kind.name().toLowerCase(java.util.Locale.ROOT);
            boolean heard = until(() -> !backend.status().equals("on"));
            check.accept(bad.what + " is " + word + " (" + status() + ")", heard && status().equals("on, last problem: " + word));
            check.accept("said once, without quoting it " + logged, logged.equals(List.of("Online features: " + bad.kind.text)));
            now = now.plusSeconds(10);
            check.accept("and not asked again at once", !load(ACTIVITY) && loaded.isEmpty());
            now = now.plus(BackendClient.LONGEST_WAIT);
            answer(LISTINGS, 200, "{\"listings\":[]}");
            boolean again = load(ACTIVITY);
            check.accept(bad.kind == Kind.BANNED ? "a blocked account does not try again" : "later it tries again and is well",
                    bad.kind == Kind.BANNED ? !again : again && until(() -> backend.status().equals("on")) && loaded.size() == 1);
            if (bad.kind == Kind.BANNED) {
                answer(EXPORT, 200, "{\"banned\":true}");
                check.accept("but still gets what is kept about it", export() == null && status().endsWith("banned"));
            }
        }

        start(address, Duration.ofSeconds(10));
        answers.put(EXPORT, new Answer(429, "{}", "120"));
        check.accept("a command hears that the server is busy", export() == Kind.BUSY);
        int sent = requests.size();
        check.accept("and the next one is not even sent", export() == Kind.BUSY && requests.size() == sent);
        now = now.plusSeconds(121);
        answer(EXPORT, 200, "{\"name\":\"Tester\"}");
        check.accept("after the time it asked for it goes through", export() == null);
    }

    private void signIn(URI address) {
        start(address, Duration.ofSeconds(10));
        answer(START, 200, "{\"nonce\":\"not a nonce\"}");
        check.accept("a strange nonce ends the sign-in", export() == Kind.REFUSED);
        check.accept("before Mojang is asked", joined.isEmpty() && count(FINISH) == 0);
        usual();
        mojangRefuses = true;
        check.accept("Mojang's no is the player's to read", export() == Kind.SIGN_IN && count(FINISH) == 0);
        mojangRefuses = false;
        answer(EXPORT, 200, "{\"name\":\"Tester\"}");
        check.accept("an export needs the join and no session", export() == null && count(FINISH) == 0);
        answer(FINISH, 200, finished("tok.en", NPC));
        check.accept("an answer for another account is refused", session() == Kind.SIGN_IN && count(ME) == 0);
        answer(FINISH, 200, finished("bad token\\r\\nX: y", me()));
        check.accept("a token that is none is refused", session() == Kind.SIGN_IN && count(ME) == 0);
        usual();
        answer(ME, 200, "{\"leaderboardOptIn\":true}");
        check.accept("a whole one works", session() == null);
        long starts = count(START);
        check.accept("and is used again", session() == null && count(START) == starts);
        now = now.plus(Duration.ofHours(13));
        check.accept("until it runs out", session() == null && count(START) == starts + 1);
        answer(ME, 401, "{}");
        check.accept("a session the server never takes is no loop", session() == Kind.SIGN_IN && count(START) == starts + 2);
    }

    private void timeouts(URI address) {
        start(address, Duration.ofMillis(400));
        stallMillis = 3_000;
        answer(EXPORT, 200, "{}");
        long before = System.nanoTime();
        check.accept("a server that does not answer is away", export() == Kind.AWAY);
        check.accept("and nobody waited for it to end", System.nanoTime() - before < 2_900_000_000L);
        stallMillis = 0;
        context.runOnClient(c -> backend.shutdown());
        check.accept("closed, it says so", export() == Kind.OFF && status().equals("off"));

        // A port nobody listens on any more.
        int free;
        try (var socket = new java.net.ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            free = socket.getLocalPort();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        start(URI.create("http://127.0.0.1:" + free + "/"), Duration.ofSeconds(5));
        check.accept("a server that is gone is away", export() == Kind.AWAY && status().endsWith("away"));
        context.runOnClient(c -> backend.shutdown());
    }

    private void start(URI address, Duration timeout) {
        requests.clear();
        joined.clear();
        logged.clear();
        loaded.clear();
        answers.clear();
        usual();
        context.runOnClient(c -> {
            if (backend != null) backend.shutdown();
            var account = new MojangJoin.Account(c.getUser().getName(), c.getUser().getProfileId());
            backend = new BackendClient(Optional.of(address), uri -> new BackendHttp(uri, "SkyblockUltimate/gametest", timeout),
                    new MojangJoin() {
                        @Override
                        public Account account() {
                            return account;
                        }

                        @Override
                        public void join(Account who, String nonce) throws BackendException {
                            if (mojangRefuses) throw new BackendException(Kind.SIGN_IN);
                            joined.add(SessionServiceJoin.serverId(nonce));
                        }
                    }, () -> now, logged::add);
            backend.start(loaded::add);
            backend.lookups(true);
            backend.agreed(address.toString());
        });
    }

    /** The answers of a healthy sign-in. */
    private void usual() {
        answer(START, 200, "{\"nonce\":\"" + NONCE + "\",\"expires\":1}");
        answer(FINISH, 200, finished("session.1", me()));
    }

    private String finished(String token, UUID who) {
        return "{\"token\":\"" + token + "\",\"uuid\":\"" + BackendJson.plain(who) + "\",\"expires\":"
                + now.plus(Duration.ofHours(12)).toEpochMilli() + "}";
    }

    private UUID me() {
        return context.computeOnClient(c -> c.getUser().getProfileId());
    }

    private void answer(String request, int status, String body) {
        answers.put(request, new Answer(status, body, null));
    }

    private void handle(HttpExchange exchange) throws IOException {
        String line = exchange.getRequestMethod() + " " + exchange.getRequestURI();
        requests.add(line + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        hosts.add(String.valueOf(exchange.getRequestHeaders().getFirst("Host")));
        if (stallMillis > 0) {
            try {
                Thread.sleep(stallMillis);
            } catch (InterruptedException e) {
                exchange.close();
                return;
            }
        }
        Answer answer = answers.getOrDefault(line, new Answer(404, "{\"error\":\"not_found\"}", null));
        if (answer.retryAfter != null) exchange.getResponseHeaders().add("Retry-After", answer.retryAfter);
        if (answer.status == 302) exchange.getResponseHeaders().add("Location", "/elsewhere");
        byte[] bytes = answer.body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(answer.status, bytes.length == 0 ? -1 : bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private long count(String line) {
        return requests.stream().filter(r -> r.startsWith(line)).count();
    }

    private boolean load(String activity) {
        return context.computeOnClient(c -> backend.load(activity));
    }

    private String status() {
        return context.computeOnClient(c -> backend.status());
    }

    /** Runs an export into a folder of its own and gives why it failed, or null when the file is there. */
    private Kind export() {
        Path folder = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("sbu-test-online");
        var results = new ArrayList<BackendClient.Result<Path>>();
        Consumer<BackendClient.Result<Path>> then = results::add;
        context.runOnClient(c -> backend.export(folder, then));
        if (!until(() -> !results.isEmpty())) throw new AssertionError("no answer to the export");
        var result = results.getFirst();
        if (!result.ok()) return result.failure();
        try {
            check.accept("the export is a file", Files.readString(result.value()).startsWith("{"));
            Files.delete(result.value());
            Files.delete(folder);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
        return null;
    }

    /** Reads the leaderboard choice, which takes a session, and gives why that failed, or null. */
    private Kind session() {
        var results = new ArrayList<BackendClient.Result<Boolean>>();
        context.runOnClient(c -> backend.leaderboard(Optional.empty(), results::add));
        if (!until(() -> !results.isEmpty())) throw new AssertionError("no answer about the account");
        return results.getFirst().failure();
    }

    /** Ticks as the game does, looking around, with the clock running a little faster. */
    private boolean scan(BooleanSupplier state) {
        return step(state, 20_000, true);
    }

    private boolean until(BooleanSupplier state) {
        return step(state, 20_000, false);
    }

    private void settle(int ticks) {
        for (int i = 0; i < ticks; i++) tick(true);
    }

    private boolean step(BooleanSupplier state, long millis, boolean skyblock) {
        long end = System.nanoTime() + millis * 1_000_000;
        while (System.nanoTime() < end) {
            tick(skyblock);
            if (context.computeOnClient(c -> state.getAsBoolean())) return true;
        }
        return false;
    }

    private void tick(boolean skyblock) {
        if (skyblock) now = now.plusMillis(100);
        context.runOnClient(c -> backend.tick(skyblock, () -> OnlineHost.inView(Minecraft.getInstance())));
        context.waitTick();
    }
}
