package io.github.maltenn.skyblockultimate.platform.net;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.online.PartyFinder;
import io.github.maltenn.skyblockultimate.platform.net.BackendException.Kind;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * The party finder over {@link BackendClient}: one live connection for all activities while somebody looks, the
 * player has a listing or waits for a leader. Without one it fetches the list now and then. Client thread only.
 */
public final class PartyLink implements PartyFinder {
    static final Duration PING = Duration.ofSeconds(45);
    static final Duration FETCH = Duration.ofSeconds(30);
    /** Looking away for a moment does not cost a new connection. */
    static final Duration LINGER = Duration.ofMinutes(1);
    /** The server drops a request nobody answered after this. */
    static final Duration REQUEST = Duration.ofMinutes(10);
    private static final Duration FIRST_WAIT = Duration.ofSeconds(5);
    private static final Duration LONGEST_WAIT = Duration.ofMinutes(5);
    /** Another game of the same player took over. */
    private static final int REPLACED = 4000;
    private static final int CONNECT_AGAIN = 4001;
    private static final String PING_TEXT = "{\"type\":\"ping\"}";

    private final BackendClient client;
    private final InstantSource clock;
    private final Runnable agree;

    private Consumer<Board> board;
    private Board shown;
    private boolean changed;
    private int viewers;
    private Instant lookedUntil = Instant.MIN;

    private final Map<String, Listing> listings = new LinkedHashMap<>();
    private String mine = "";
    private final Map<UUID, Request> requests = new LinkedHashMap<>();
    /** By this PC's clock, which can differ from the server's. */
    private final Map<UUID, Instant> requestedAt = new HashMap<>();
    private final Map<String, Instant> asked = new HashMap<>();
    /** Listing to the Discord invite its leader let us see, empty without one. */
    private final Map<String, String> accepted = new HashMap<>();

    /** Every connection has a number, so that a late word of an old one is not heard. */
    private int attempt;
    private boolean connecting;
    private boolean live;
    private boolean fetched;
    private boolean fallback;
    private BackendHttp.Socket socket;
    private Instant liveSince = Instant.MIN;
    private Instant nextTry = Instant.MIN;
    private Instant nextPing = Instant.MIN;
    /** Whether anything came since the last ping, which the server always answers. */
    private boolean answered;
    private Instant nextFetch = Instant.MIN;
    private int failures;

    /** @param agree switches online features on and remembers the agreement */
    PartyLink(BackendClient client, InstantSource clock, Runnable agree) {
        this.client = client;
        this.clock = clock;
        this.agree = agree;
    }

    /** Online features are on. Closing it hangs up and forgets everything. */
    Subscription start(Consumer<Board> onBoard) {
        reset();
        board = onBoard;
        publish(clock.instant());
        return () -> {
            if (board == onBoard) {
                reset();
                board = null;
            }
        };
    }

    private void reset() {
        hangUp();
        clear();
        asked.clear();
        accepted.clear();
        failures = 0;
        nextTry = Instant.MIN;
        shown = null;
    }

    private void clear() {
        listings.clear();
        mine = "";
        requests.clear();
        requestedAt.clear();
        fetched = false;
        changed = true;
    }

    private void hangUp() {
        attempt++;
        connecting = false;
        live = false;
        fallback = false;
        if (socket != null) {
            socket.drop();
            socket = null;
        }
    }

    /** Once per client tick, after the client's own. */
    void tick() {
        if (board == null) {
            return;
        }
        Instant now = clock.instant();
        changed |= asked.values().removeIf(at -> over(at, now, REQUEST));
        requestedAt.forEach((player, at) -> {
            if (over(at, now, REQUEST) && requests.containsKey(player) && !requests.get(player).invited()) {
                requests.remove(player);
                changed = true;
            }
        });
        requestedAt.keySet().retainAll(requests.keySet());
        if (!wanted(now) || client.blocked() != null && client.blocked() != Kind.BUSY || client.deleting()) {
            if (socket != null || connecting || fallback || !listings.isEmpty()) {
                hangUp();
                clear();
            }
        } else if (socket != null) {
            if (!now.isBefore(nextPing)) {
                nextPing = now.plus(PING);
                if (answered) {
                    answered = false;
                    socket.send(PING_TEXT);
                } else {
                    socket.drop(); // half dead, as after a change of network: it closes, and a new one follows
                }
            }
        } else {
            if (!connecting && !now.isBefore(nextTry)) {
                connect(now);
            }
            if (fallback && !live && !now.isBefore(nextFetch)) {
                nextFetch = now.plus(FETCH);
                client.load(BackendClient.ALL);
            }
        }
        publish(now);
    }

    private static boolean over(Instant since, Instant now, Duration time) {
        return !now.isBefore(since.plus(time)) || now.isBefore(since.minus(time));
    }

    private boolean wanted(Instant now) {
        return viewers > 0 || !mine.isEmpty() || !asked.isEmpty() || now.isBefore(lookedUntil);
    }

    private void connect(Instant now) {
        int number = ++attempt;
        boolean[] ended = {false};
        connecting = true;
        answered = true;
        nextPing = now.plus(PING);
        client.live(event -> {
            if (attempt == number) {
                heard(event);
            }
        }, code -> {
            if (attempt == number) {
                ended[0] = true;
                closed(code);
            }
        }, result -> {
            BackendHttp.Socket opened = result.ok() ? result.value().orElse(null) : null;
            if (attempt != number) {
                if (opened != null) {
                    opened.drop();
                }
                return;
            }
            connecting = false;
            if (opened == null) {
                if (!ended[0]) {
                    retryLater(clock.instant());
                }
                if (result.ok() && !fallback) {
                    fallback = true;
                    nextFetch = clock.instant();
                }
            } else if (!ended[0]) {
                socket = opened;
            }
        });
    }

    private void closed(int code) {
        Instant now = clock.instant();
        // Only a connection that held for a while counts as proof that all is well again.
        if (live && over(liveSince, now, Duration.ofMinutes(1))) {
            failures = 0;
        }
        live = false;
        socket = null;
        changed = true;
        if (code == REPLACED) {
            nextTry = now.plusSeconds(60);
        } else if (code == CONNECT_AGAIN && failures == 0) {
            failures = 1;
            nextTry = now;
        } else {
            retryLater(now);
        }
    }

    /** Longer each time, and not in step with everybody else: a restart of the server cuts off all at once. */
    private void retryLater(Instant now) {
        long wait = Math.min(LONGEST_WAIT.toMillis(), FIRST_WAIT.toMillis() << Math.min(failures++, 10));
        nextTry = now.plusMillis(wait + ThreadLocalRandom.current().nextLong(wait / 2));
    }

    private void heard(BackendJson.Event event) {
        answered = true;
        switch (event.type()) {
            case "pong" -> {
                return;
            }
            case "snapshot" -> {
                live = true;
                fallback = false;
                liveSince = clock.instant();
                replace(event.listings());
            }
            case "listing.upsert" -> event.listings().forEach(this::put);
            case "listing.remove" -> remove(event.id());
            case "join.request" -> {
                if (event.id().equals(mine)) {
                    event.requests().forEach(this::put);
                }
            }
            case "join.withdrawn" -> {
                if (event.id().equals(mine)) {
                    event.requests().forEach(gone -> requests.remove(gone.player()));
                }
            }
            case "join.accepted" -> {
                if (listings.containsKey(event.id())) {
                    accepted(event.id(), event.invite());
                }
            }
            default -> { }
        }
        changed = true;
    }

    /** The list as a whole, fetched because there is no live connection. */
    void listed(BackendClient.Listings answer) {
        if (board != null && !live && fallback && answer.activity().equals(BackendClient.ALL)) {
            replace(answer.listings());
        }
    }

    private void replace(Collection<Listing> now) {
        listings.clear();
        now.forEach(this::put);
        asked.keySet().retainAll(listings.keySet());
        accepted.keySet().retainAll(listings.keySet());
        if (!listings.containsKey(mine)) {
            mine = "";
            requests.clear();
        }
        fetched = true;
        changed = true;
        if (!mine.isEmpty()) {
            fetchRequests(listings.get(mine));
        }
        asked.keySet().forEach(id -> fetchAnswer(listings.get(id)));
    }

    /** A leader may have said yes while there was no connection. Only then does the server show the voice channel. */
    private void fetchAnswer(Listing listing) {
        client.party("GET", path(listing) + "/voice", null, result -> {
            if (result.ok() && result.value().refused().isEmpty() && asked.containsKey(listing.id())) {
                accepted(listing.id(), BackendJson.invite(result.value().body()).orElse(""));
            }
        });
    }

    private void accepted(String id, String invite) {
        asked.remove(id);
        accepted.put(id, invite);
        put(listings.get(id));
    }

    private void put(Listing listing) {
        String invite = accepted.getOrDefault(listing.id(), "");
        Listing known = listing;
        if (!invite.isEmpty() && listing.voiceInvite().isEmpty()) {
            known = new Listing(listing.id(), listing.activity(), listing.leader(), listing.leaderName(), listing.tier(),
                    listing.slotsMax(), listing.slotsFilled(), listing.tags(), listing.requirements(), listing.note(),
                    listing.voice(), Optional.of(invite), listing.created(), listing.expires());
        }
        listings.put(known.id(), known);
        if (known.leader().equals(client.me()) && !known.id().equals(mine)) {
            mine = known.id();
            requests.clear();
        }
        changed = true;
    }

    private void put(Request request) {
        requests.put(request.player(), request);
        requestedAt.put(request.player(), clock.instant());
        changed = true;
    }

    private void remove(String id) {
        listings.remove(id);
        asked.remove(id);
        accepted.remove(id);
        if (id.equals(mine)) {
            mine = "";
            requests.clear();
        }
        changed = true;
    }

    private void fetchRequests(Listing own) {
        client.party("GET", own.activity() + "/listings/mine/requests", null, result -> {
            if (result.ok() && result.value().refused().isEmpty() && own.id().equals(mine)) {
                requests.clear();
                BackendJson.requests(result.value().body()).forEach(this::put);
                changed = true;
            }
        });
    }

    private void publish(Instant now) {
        Link link = link();
        if (!changed && shown != null && shown.link() == link) {
            return;
        }
        changed = false;
        shown = new Board(link, List.copyOf(listings.values()),
                Optional.ofNullable(listings.get(mine)).map(own -> new Mine(own, List.copyOf(requests.values()))),
                asked.keySet(), accepted.keySet(), now);
        board.accept(shown);
    }

    @Override
    public Link link() {
        Kind blocked = client.blocked();
        if (blocked == Kind.NO_ADDRESS) {
            return Link.NOT_OPEN;
        }
        if (blocked == Kind.OFF || client.deleting()) {
            return Link.OFF;
        }
        if (blocked == Kind.NOT_AGREED) {
            return Link.ASK;
        }
        if (client.problem() == Kind.BANNED) {
            return Link.BLOCKED;
        }
        if (live) {
            return Link.LIVE;
        }
        if (!wanted(clock.instant())) {
            return Link.IDLE;
        }
        if (blocked != null || client.problem() != null) {
            return Link.AWAY;
        }
        return fallback && fetched ? Link.SLOW : Link.CONNECTING;
    }

    @Override
    public List<String> terms() {
        return client.place().map(PrivacyDesk::terms).orElse(List.of());
    }

    @Override
    public void agree() {
        if (client.place().isPresent()) {
            agree.run();
        }
    }

    @Override
    public Subscription open() {
        viewers++;
        if (!live && !connecting) {
            failures = 0;
            nextTry = Instant.MIN;
        }
        boolean[] closed = {false};
        return () -> {
            if (!closed[0]) {
                closed[0] = true;
                viewers--;
                lookedUntil = clock.instant().plus(LINGER);
            }
        };
    }

    @Override
    public void post(Draft draft, Consumer<Outcome> then) {
        var body = new JsonObject();
        body.addProperty("tier", draft.tier());
        body.addProperty("slotsMax", draft.slotsMax());
        body.addProperty("slotsFilled", draft.slotsFilled());
        body.add("tags", array(draft.tags()));
        var needs = new JsonObject();
        draft.requirements().forEach(needs::addProperty);
        body.add("requirements", needs);
        body.addProperty("note", draft.note());
        body.addProperty("voice", draft.voice());
        send("POST", draft.activity() + "/listings", body, this::own, then);
    }

    @Override
    public void change(Change change, Consumer<Outcome> then) {
        Listing own = listings.get(mine);
        if (own == null) {
            then.accept(new Outcome(refusal("no_own_listing")));
            return;
        }
        var body = new JsonObject();
        change.slotsFilled().ifPresent(filled -> body.addProperty("slotsFilled", filled));
        change.note().ifPresent(note -> body.addProperty("note", note));
        change.tags().ifPresent(tags -> body.add("tags", array(tags)));
        send("PATCH", own.activity() + "/listings/mine", body, answer -> {
            if (answer.has("removed")) {
                remove(own.id());
            } else {
                own(answer);
            }
        }, then);
    }

    /** The listing as only its leader gets it. */
    private void own(JsonObject answer) {
        if (answer.get("listing") instanceof JsonObject listing) {
            BackendJson.listing(listing).ifPresent(this::put);
        }
    }

    @Override
    public void close(Consumer<Outcome> then) {
        Listing own = listings.get(mine);
        if (own == null) {
            then.accept(Outcome.DONE);
            return;
        }
        send("DELETE", own.activity() + "/listings/mine", null, answer -> remove(own.id()), then);
    }

    @Override
    public void ask(Listing listing, Consumer<Outcome> then) {
        send("POST", path(listing) + "/join", new JsonObject(), answer -> {
            if (listings.containsKey(listing.id()) && !accepted.containsKey(listing.id())) {
                asked.put(listing.id(), clock.instant());
                changed = true;
            }
        }, then);
    }

    @Override
    public void takeBack(Listing listing, Consumer<Outcome> then) {
        send("DELETE", path(listing) + "/join", null, answer -> {
            asked.remove(listing.id());
            accepted.remove(listing.id());
            changed = true;
        }, then);
    }

    @Override
    public void invited(UUID player, Consumer<Outcome> then) {
        Listing own = listings.get(mine);
        if (own == null) {
            then.accept(new Outcome(refusal("no_own_listing")));
            return;
        }
        requests.computeIfPresent(player, (id, request) -> new Request(id, request.name(), request.at(), true));
        changed = true;
        send("POST", own.activity() + "/listings/mine/requests/" + BackendJson.plain(player) + "/accept",
                new JsonObject(), answer -> { }, then);
    }

    @Override
    public void report(Listing listing, String reason, Consumer<Outcome> then) {
        var body = new JsonObject();
        body.addProperty("reason", reason);
        send("POST", path(listing) + "/report", body, answer -> { }, then);
    }

    private static String path(Listing listing) {
        return listing.activity() + "/listings/" + listing.id();
    }

    private static JsonArray array(List<String> texts) {
        var out = new JsonArray();
        texts.forEach(out::add);
        return out;
    }

    private void send(String method, String path, JsonObject body, Consumer<JsonObject> worked, Consumer<Outcome> then) {
        client.party(method, path, body, result -> {
            if (!result.ok()) {
                then.accept(new Outcome(result.failure().text));
            } else if (result.value().refused().isEmpty()) {
                worked.accept(result.value().body());
                then.accept(Outcome.DONE);
            } else {
                then.accept(new Outcome(refusal(result.value().refused())));
            }
        });
    }

    /** The server's word for a refusal, as one sentence for the player. */
    static String refusal(String code) {
        return switch (code) {
            case "already_listed" -> "You already have a party listed.";
            case "too_many_listings" -> "Wait a minute before you list another party.";
            case "lobby_full" -> "Too many parties are listed right now. Try again in a few minutes.";
            case "bad_note" -> "The note can't have links, contact details or bad words.";
            case "bad_tier" -> "The goal can only have letters, numbers and spaces, and no bad words.";
            case "bad_slots" -> "A party has 2 to 24 places, and one must be free.";
            case "bad_tags" -> "Pick up to 4 tags.";
            case "bad_requirements" -> "That level is not possible.";
            case "no_listing" -> "This party is no longer listed.";
            case "no_own_listing" -> "Your party is no longer listed.";
            case "no_request" -> "This player no longer waits.";
            case "own_listing" -> "This is your own party.";
            case "too_many_edits" -> "Wait a minute before the next change.";
            case "too_many_requests" -> "You asked too many parties. Wait a little.";
            case "too_many_reports" -> "You sent the most reports for one day.";
            default -> Kind.REFUSED.text;
        };
    }
}
