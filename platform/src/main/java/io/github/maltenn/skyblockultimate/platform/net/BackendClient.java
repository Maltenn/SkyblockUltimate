package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.online.Cosmetics;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder.Listing;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * The mod's one connection to our online backend (docs/backend.md sections 2 and 15). Everything public runs
 * on the client thread and returns at once; requests wait their turn on a thread of their own and their answers
 * come back in {@link #tick}. Off, or without an address, there is no thread, no connection and no request.
 *
 * <p>It signs in only when something needs it, through Mojang ({@link MojangJoin}). Our own session token
 * lives in memory for as long as online features are on. No message or log line quotes a request.
 */
public final class BackendClient implements Cosmetics {
    static final Duration FIRST_WAIT = Duration.ofSeconds(30);
    static final Duration LONGEST_WAIT = Duration.ofMinutes(30);
    /** The server may ask for more than our own waits, within reason. */
    private static final Duration LONGEST_ASKED = Duration.ofHours(1);
    private static final Duration RENEW_BEFORE = Duration.ofMinutes(5);
    private static final Duration BETWEEN_LOADS = Duration.ofSeconds(5);
    static final int SCAN_TICKS = 20;
    private static final String TOKEN = "[A-Za-z0-9_.-]{1,2048}";
    private static final String NONCE = "[0-9a-f]{40}";

    /** For the list and the socket: every activity at once. */
    static final String ALL = "all";

    /** One answer to {@link #load}. */
    record Listings(String activity, List<Listing> listings, Instant loaded) {
    }

    /** What the server made of a party call: its answer, or its word for why not. */
    record Reply(JsonObject body, String refused) {
    }

    /** What came of one request: a value, or why not. */
    record Result<T>(T value, Kind failure) {
        boolean ok() {
            return failure == null;
        }
    }

    /** From switching on to switching off. Only the worker touches the account and the token. */
    private static final class Session {
        volatile boolean open = true;
        MojangJoin.Account account;
        String token;
        Instant renewAt;
    }

    /** What the backend keeps after a delete. */
    enum Kept { BAN, PURCHASE }

    private interface Job<T> {
        T run(Session session) throws BackendException;
    }

    private final Optional<URI> address;
    private final Function<URI, BackendHttp> connect;
    private final MojangJoin mojang;
    private final InstantSource clock;
    private final Consumer<String> log;
    private final ConcurrentLinkedQueue<Runnable> answers = new ConcurrentLinkedQueue<>();
    private final CosmeticsCache cosmetics = new CosmeticsCache();

    private Session session;
    private ExecutorService worker;
    /** Made and used by the worker only, with the first request. */
    private BackendHttp http;
    private Consumer<Listings> listings = ignored -> { };
    private boolean lookups;
    /** The origin the player agreed to send to; a switch set before there was an address is no agreement. */
    private String agreed = "";
    private int watchers;
    private int ticks;
    private boolean looking;
    private boolean loading;
    private Instant nextLoad = Instant.MIN;
    private int failures;
    private Instant quietUntil = Instant.MIN;
    /** Set by the worker, so that what is already queued heeds it too; for the next session as well. */
    private volatile Instant askedToWait = Instant.MIN;
    private Kind last;
    /** The account a sign-in was refused for. Set by the worker; only signing in again clears it. */
    private volatile UUID banned;
    /**
     * From asking to delete the account until that is confirmed. Even a delete that failed may have gone through, and
     * then the next lookup would sign in and make a new account. Only the player goes on from here.
     */
    private boolean deleting;
    private Runnable onDelete = () -> { };

    BackendClient(Optional<URI> address, Function<URI, BackendHttp> connect, MojangJoin mojang, InstantSource clock,
            Consumer<String> log) {
        this.address = address;
        this.connect = connect;
        this.mojang = mojang;
        this.clock = clock;
        this.log = log;
    }

    /** Switches on. Sends nothing by itself. Closing it switches off and forgets the session and every answer. */
    Subscription start(Consumer<Listings> onListings) {
        stop();
        if (address.isEmpty()) {
            return () -> { };
        }
        Session mine = new Session();
        session = mine;
        listings = onListings;
        return () -> {
            if (session == mine) {
                stop();
            }
        };
    }

    private void stop() {
        if (session != null) {
            session.open = false;
            session = null;
        }
        listings = ignored -> { };
        cosmetics.clear();
        looking = false;
        loading = false;
        failures = 0;
        quietUntil = Instant.MIN;
        nextLoad = Instant.MIN;
        last = null;
        deleting = false;
        onDelete = () -> { };
    }

    /**
     * Carries the hold after a delete over a pause and a restart of the game: both start this again without the
     * player having decided anything.
     *
     * @param unconfirmed whether a delete was left unconfirmed before
     * @param asked runs when the player asks for one, to remember it
     */
    void deletes(boolean unconfirmed, Runnable asked) {
        deleting = unconfirmed;
        onDelete = asked;
    }

    /** The player's switch for looking up others; off also forgets what is known. */
    void lookups(boolean on) {
        lookups = on;
        if (!on) {
            cosmetics.clear();
        }
    }

    /** Where requests would go, empty while there is no service. */
    Optional<String> place() {
        return address.map(URI::toString);
    }

    /** What the player agreed to, as {@link #place()} named it. Anything else sends nothing. */
    void agreed(String origin) {
        agreed = origin;
    }

    /** Switched on with a service to talk to, but the player has not yet been asked about that one. */
    boolean needsConsent() {
        return session != null && !consent();
    }

    private boolean consent() {
        return address.isPresent() && address.get().toString().equals(agreed);
    }

    /** The game is closing. A request under way is dropped, never waited for. */
    void shutdown() {
        stop();
        if (worker != null) {
            worker.shutdownNow();
        }
    }

    /** Once per client tick. {@code inView} is read only when somebody may have to be looked up. */
    void tick(boolean onSkyblock, Supplier<? extends Collection<UUID>> inView) {
        for (Runnable answer = answers.poll(); answer != null; answer = answers.poll()) {
            answer.run();
        }
        if (session == null || !consent() || !lookups || watchers == 0 || !onSkyblock || looking || ++ticks % SCAN_TICKS != 0) {
            return;
        }
        Instant now = clock.instant();
        if (waiting(now)) {
            return;
        }
        List<UUID> due = cosmetics.due(inView.get(), now);
        if (!due.isEmpty()) {
            look(due);
        }
    }

    private void look(List<UUID> players) {
        looking = true;
        var body = new JsonObject();
        var ids = new JsonArray();
        players.forEach(player -> ids.add(BackendJson.plain(player)));
        body.add("uuids", ids);
        Session mine = session;
        submit(s -> BackendJson.worn(call(s, "POST", "/v1/cosmetics/lookup", body)), result -> {
            if (session != mine) {
                return;
            }
            looking = false;
            if (result.ok() && lookups) {
                cosmetics.answer(players, result.value(), clock.instant());
            }
        });
    }

    @Override
    public Map<String, String> equipped(UUID player) {
        return cosmetics.equipped(player);
    }

    @Override
    public Subscription watch() {
        watchers++;
        boolean[] closed = {false};
        return () -> {
            if (!closed[0]) {
                closed[0] = true;
                watchers--;
            }
        };
    }

    /**
     * Asks once for the open listings of {@code activity} or of {@link #ALL}; the answer goes to whoever started this.
     *
     * @return false when nothing was sent: off, one is under way, or too soon after the last or after a failure
     */
    boolean load(String activity) {
        Instant now = clock.instant();
        if (session == null || !consent() || loading
                || !PartyFinder.ACTIVITIES.contains(activity) && !activity.equals(ALL)
                || holds(nextLoad, now, BETWEEN_LOADS) || waiting(now)) {
            return false;
        }
        loading = true;
        nextLoad = now.plus(BETWEEN_LOADS);
        Session mine = session;
        submit(s -> BackendJson.listings(call(s, "GET", "/v1/party/" + activity + "/listings", null)), result -> {
            if (session != mine) {
                return;
            }
            loading = false;
            if (result.ok()) {
                listings.accept(new Listings(activity, result.value(), clock.instant()));
            }
        });
        return true;
    }

    /** Who plays here. */
    UUID me() {
        return mojang.account().id();
    }

    /** One call of the party finder that the player's press asked for. A refusal is an answer, not a failure. */
    void party(String method, String path, JsonObject body, Consumer<Result<Reply>> then) {
        Session mine = session;
        ask(s -> {
            try {
                return new Reply(call(s, method, "/v1/party/" + path, body), "");
            } catch (BackendException e) {
                if (e.code.isEmpty() || e.code.equals("rate_limited") || e.kind != Kind.REFUSED && e.kind != Kind.BUSY) {
                    throw e;
                }
                return new Reply(new JsonObject(), e.code);
            }
        }, result -> then.accept(session == mine ? result : new Result<>(null, Kind.STOPPED)));
    }

    /**
     * Opens the live connection of the party finder. Everything arrives on the client thread, in {@link #tick}.
     *
     * @param then the socket; an empty answer when the server is there but gives none, as behind some networks
     */
    void live(Consumer<BackendJson.Event> heard, IntConsumer closed, Consumer<Result<Optional<BackendHttp.Socket>>> then) {
        ask(s -> {
            try {
                return Optional.of(socket(s, "/v1/party/" + ALL + "/ws", text -> BackendJson.event(text)
                                .ifPresent(event -> answers.add(() -> heard.accept(event))),
                        code -> answers.add(() -> closed.accept(code))));
            } catch (BackendException e) {
                if (s.token == null || e.kind != Kind.AWAY && e.kind != Kind.REFUSED) {
                    throw e;
                }
                if (e.kind == Kind.AWAY) {
                    // No connection, or none for sockets only? A dead server must not count as an answer.
                    call(s, "GET", "/v1/me", null);
                }
                return Optional.empty();
            }
        }, then);
    }

    /** Everything the backend keeps about the player, as a new file in {@code folder}. Also for a banned player. */
    void export(Path folder, Consumer<Result<Path>> then) {
        ask(s -> {
            JsonObject data = prove(s, "/v1/privacy/export");
            Path file = folder.resolve("online-data-" + DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")
                    .withZone(ZoneOffset.UTC).format(clock.instant()) + ".json");
            try {
                Files.createDirectories(folder);
                Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(data) + "\n",
                        StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new BackendException(Kind.FILE);
            }
            return file;
        }, then);
    }

    /**
     * Deletes the player's account there, also a banned one. The session ends with it: any further request would
     * sign in again, and signing in makes a new account. The answer names what stays all the same.
     */
    void delete(Consumer<Result<Set<Kept>>> then) {
        if (blocked() == null) {
            deleting = true;
            onDelete.run();
        }
        ask(s -> {
            JsonObject answer = prove(s, "/v1/privacy/delete");
            s.open = false;
            s.token = null;
            return BackendJson.kept(answer);
        }, then);
    }

    /** Whether a delete is under way or was never confirmed. Until it is, nothing goes out by itself. */
    boolean deleting() {
        return deleting;
    }

    /** @param optIn the new choice, or empty to only read it */
    void leaderboard(Optional<Boolean> optIn, Consumer<Result<Boolean>> then) {
        ask(s -> {
            JsonObject answer;
            if (optIn.isPresent()) {
                var body = new JsonObject();
                body.addProperty("optIn", optIn.get());
                answer = call(s, "PUT", "/v1/privacy/leaderboard", body);
            } else {
                answer = call(s, "GET", "/v1/me", null);
            }
            return switch (BackendJson.text(answer, "leaderboardOptIn", "true|false")) {
                case "true" -> true;
                case "false" -> false;
                default -> throw new BackendException(Kind.REFUSED);
            };
        }, then);
    }

    /** In a few fixed words, for diagnostics and {@code /sbu privacy}: never a token, a name or an address. */
    String status() {
        if (address.isEmpty()) {
            return "no address";
        }
        if (session == null) {
            return "off";
        }
        if (!consent()) {
            return "on, not agreed yet";
        }
        if (deleting) {
            return "on, delete not confirmed yet";
        }
        return last == null ? "on" : "on, last problem: " + last.name().toLowerCase(Locale.ROOT);
    }

    /** For a command the player typed: only being off or the server's own request to wait stops it. */
    private <T> void ask(Job<T> job, Consumer<Result<T>> then) {
        Kind blocked = blocked();
        if (blocked != null) {
            then.accept(new Result<>(null, blocked));
        } else {
            submit(job, then);
        }
    }

    /** Why nothing at all can be sent now, or null. */
    Kind blocked() {
        return address.isEmpty() ? Kind.NO_ADDRESS : session == null || !session.open ? Kind.OFF
                : !consent() ? Kind.NOT_AGREED
                : holds(askedToWait, clock.instant(), LONGEST_ASKED) ? Kind.BUSY : null;
    }

    /** The last thing that went wrong, or null when the last request was answered. */
    Kind problem() {
        return last;
    }

    /** Whether requests nobody typed have to wait. */
    private boolean waiting(Instant now) {
        return deleting || last == Kind.BANNED && mojang.account().id().equals(banned)
                || holds(quietUntil, now, LONGEST_WAIT) || holds(askedToWait, now, LONGEST_ASKED);
    }

    /** An end further off than the longest wait there is means that the PC's clock was set back: no wait any more. */
    private static boolean holds(Instant until, Instant now, Duration longest) {
        return now.isBefore(until) && !until.isAfter(now.plus(longest));
    }

    private <T> void submit(Job<T> job, Consumer<Result<T>> then) {
        if (worker == null) {
            worker = Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Skyblock Ultimate online");
                thread.setDaemon(true);
                return thread;
            });
        }
        Session mine = session;
        try {
            worker.execute(() -> {
                T value = null;
                BackendException problem = null;
                try {
                    value = job.run(mine);
                } catch (BackendException e) {
                    problem = e;
                } catch (RuntimeException | Error e) {
                    // Its message could quote a header, so only our own words go on.
                    problem = new BackendException(Kind.REFUSED);
                }
                T answer = value;
                BackendException failure = problem;
                answers.add(() -> {
                    settle(mine, failure);
                    then.accept(new Result<>(answer, failure == null ? null : failure.kind));
                });
            });
        } catch (RejectedExecutionException closing) {
            then.accept(new Result<>(null, Kind.STOPPED));
        }
    }

    private void settle(Session from, BackendException failure) {
        if (session != from) {
            return;
        }
        if (failure == null || failure.kind == Kind.FILE) {
            failures = 0;
            quietUntil = Instant.MIN;
            // Export and delete also work for a banned player, so they do not mean that the ban is over.
            last = last == Kind.BANNED && banned != null ? last : null;
            return;
        }
        long wait = Math.min(LONGEST_WAIT.toSeconds(), FIRST_WAIT.toSeconds() << Math.min(failures++, 10));
        quietUntil = clock.instant().plusSeconds(wait);
        if (last != failure.kind) {
            log.accept("Online features: " + failure.getMessage());
        }
        last = failure.kind;
    }

    // From here on: the worker's thread.

    private interface Sender {
        BackendHttp.Answer send(String token) throws BackendException;
    }

    private JsonObject call(Session s, String method, String path, JsonObject body) throws BackendException {
        return checked(signedIn(s, token -> send(s, method, path, token, body)));
    }

    private BackendHttp.Socket socket(Session s, String path, Consumer<String> heard, IntConsumer closed) throws BackendException {
        var socket = new BackendHttp.Socket[1];
        BackendHttp.Answer refused = signedIn(s, token -> {
            stillOpen(s);
            BackendHttp.Opened opened = http().open(path, token, heard, closed);
            socket[0] = opened.socket();
            return socket[0] != null ? new BackendHttp.Answer(200, new JsonObject(), 0) : asked(opened.refused());
        });
        checked(refused);
        if (!s.open) {
            socket[0].drop();
        }
        return socket[0];
    }

    /** Sends with a session, once more with a new one when the server has ended it early. */
    private BackendHttp.Answer signedIn(Session s, Sender sender) throws BackendException {
        MojangJoin.Account account = mojang.account();
        boolean fresh = s.token == null || !account.equals(s.account) || !clock.instant().isBefore(s.renewAt);
        if (fresh) {
            signIn(s, account);
        }
        BackendHttp.Answer answer = sender.send(s.token);
        if (answer.status() == 401 && !fresh) {
            // Ended early, by a sign-out elsewhere or a new server secret: once more with a new session.
            signIn(s, account);
            answer = sender.send(s.token);
        }
        if (answer.status() == 401) {
            s.token = null;
        }
        return answer;
    }

    /**
     * Asks something only the player may ask, proven by a join at Mojang alone. A banned player gets no session but
     * can still see and delete what is kept, and without a session no account is made just to be deleted.
     */
    private JsonObject prove(Session s, String path) throws BackendException {
        return checked(send(s, "POST", path, null, join(s, mojang.account())));
    }

    /** Joins at Mojang with a new nonce. Returns what the backend needs to check that: name and nonce. */
    private JsonObject join(Session s, MojangJoin.Account account) throws BackendException {
        var start = new JsonObject();
        start.addProperty("name", account.name());
        String nonce = BackendJson.text(checked(send(s, "POST", "/v1/auth/start", null, start)), "nonce", NONCE);
        if (nonce.isEmpty()) {
            throw new BackendException(Kind.REFUSED);
        }
        stillOpen(s);
        mojang.join(account, nonce);
        var proof = new JsonObject();
        proof.addProperty("name", account.name());
        proof.addProperty("nonce", nonce);
        return proof;
    }

    private void signIn(Session s, MojangJoin.Account account) throws BackendException {
        s.token = null;
        JsonObject answer;
        try {
            answer = checked(send(s, "POST", "/v1/auth/finish", null, join(s, account)));
            banned = null;
        } catch (BackendException e) {
            if (e.kind == Kind.BANNED) {
                banned = account.id();
            }
            throw e;
        }
        String token = BackendJson.text(answer, "token", TOKEN);
        if (token.isEmpty() || !BackendJson.text(answer, "uuid", "[0-9a-f]{32}").equals(BackendJson.plain(account.id()))) {
            throw new BackendException(Kind.SIGN_IN);
        }
        // The end is in the server's time. A PC clock that is hours off must not mean a sign-in per request.
        Instant now = clock.instant();
        long left = Math.clamp(BackendJson.number(answer, "expires") - now.toEpochMilli(),
                RENEW_BEFORE.toMillis() * 2, Duration.ofHours(12).toMillis());
        s.account = account;
        s.token = token;
        s.renewAt = now.plusMillis(left).minus(RENEW_BEFORE);
    }

    private BackendHttp.Answer send(Session s, String method, String path, String token, JsonObject body)
            throws BackendException {
        stillOpen(s);
        if (holds(askedToWait, clock.instant(), LONGEST_ASKED)) {
            throw new BackendException(Kind.BUSY);
        }
        return asked(http().send(method, path, token, body));
    }

    private BackendHttp http() {
        if (http == null) {
            http = connect.apply(address.orElseThrow());
        }
        return http;
    }

    /** Remembers when the server asked us to stay away for a while. */
    private BackendHttp.Answer asked(BackendHttp.Answer answer) {
        if (answer.status() >= 400 && answer.retryAfter() > 0) {
            // Also for the next session: switching off and on again is no way around it.
            askedToWait = clock.instant().plusSeconds(Math.min(answer.retryAfter(), LONGEST_ASKED.toSeconds()));
        }
        return answer;
    }

    /** Switched off in the middle: the rest of a sign-in is not sent either. */
    private static void stillOpen(Session s) throws BackendException {
        if (!s.open) {
            throw new BackendException(Kind.STOPPED);
        }
    }

    private static JsonObject checked(BackendHttp.Answer answer) throws BackendException {
        int status = answer.status();
        if (status >= 200 && status < 300) {
            return answer.body();
        }
        String code = BackendJson.text(answer.body(), "error", "[a-z_]{1,40}");
        throw new BackendException(switch (status) {
            case 401 -> Kind.SIGN_IN;
            case 403 -> code.equals("banned") ? Kind.BANNED : Kind.REFUSED;
            case 429 -> Kind.BUSY;
            case 503 -> code.equals("disabled") ? Kind.CLOSED : Kind.AWAY;
            default -> status >= 500 ? Kind.AWAY : Kind.REFUSED;
        }, code);
    }
}
