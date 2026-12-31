package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.MarkerLook;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "world.diana_share", islands = {"hub"})
public final class DianaShare implements Feature {
    private static final String PREFIX = "world.diana_share.";
    static final Id CLEARED = Id.of("diana.share_cleared");
    public static final Setting<Boolean> SHARE = Setting.toggle(PREFIX + "share", true);
    public static final Setting<String> TOKEN = Setting.text(PREFIX + "token", "!inq");
    public static final Setting<Boolean> SHARE_OTHERS = Setting.toggle(PREFIX + "share_others", false).more();
    public static final Setting<String> CHANNEL = Setting.choice(PREFIX + "channel", "party",
            "party", "guild", "co-op", "all");
    public static final Setting<Boolean> NOTIFY = Setting.toggle(PREFIX + "notify", false).more();
    public static final Setting<Boolean> RECEIVE = Setting.toggle(PREFIX + "receive", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true).onlyIf(RECEIVE);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(RECEIVE);
    /** Off: the mark for the coordinates in chat stands there already, with the same name. */
    public static final Setting<Boolean> LABELS = Setting.toggle(PREFIX + "labels", false).onlyIf(RECEIVE);
    public static final Setting<Boolean> LINE = Setting.toggle(PREFIX + "line", true).onlyIf(RECEIVE);
    public static final Setting<Long> SECONDS = Setting.wholeNumber(PREFIX + "seconds", 60, 15, 180);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);

    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<String> TARGET = ValueKey.of("diana.share_target", String.class);
    static final ValueKey<Long> TARGET_DISTANCE = ValueKey.of("diana.share_target_distance", Long.class);
    static final ValueKey<Long> RECEIVED = ValueKey.of("diana.share_received", Long.class);
    static final ValueKey<String> NEAREST = ValueKey.of("diana.share_nearest", String.class);
    static final ValueKey<Long> NEAREST_DISTANCE = ValueKey.of("diana.share_nearest_distance", Long.class);
    static final ValueKey<Long> NEAREST_SECONDS = ValueKey.of("diana.share_nearest_seconds", Long.class);
    private static final ValueKey<Card> CARD = ValueKey.of("diana.share_card", Card.class);
    private record Offer(String text, RareKind kind, String channel, Vec3 point) {}
    private final ShareBook book = new ShareBook();
    private final List<Subscription> listeners = new ArrayList<>();
    private FeatureContext context;
    private DianaHunter hunter;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition position;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private ShareToken token;
    private Set<String> extras;
    private String self = "";
    private Offer pending, echo;
    private ShareOffers.Handle offers;
    private Subscription timer, demand;
    private WorldShapes.Handle shapes;
    private List<Shape> drawn = List.of();
    private ValuePublisher<String> target, nearest;
    private ValuePublisher<Long> distance, received, metres, seconds;
    private ValuePublisher<Card> card;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.DIANA);
        hunter = new DianaHunter(context, this::configure);
        target = context.own(values.publish(TARGET));
        distance = context.own(values.publish(TARGET_DISTANCE));
        received = context.own(values.publish(RECEIVED));
        nearest = context.own(values.publish(NEAREST));
        metres = context.own(values.publish(NEAREST_DISTANCE));
        seconds = context.own(values.publish(NEAREST_SECONDS));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(widget()));
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), this::sent));
        context.own(this::stop);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            configure();
        }));
        // The sidebar names the new server a moment late; an old point must not be shared until then.
        context.on(ServerChanged.class, ignored -> {
            stop();
            configure();
        });
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> configure()));
        context.own(values.observe(RITUAL, ignored -> configure()));
        for (var setting : List.of(SHARE, TOKEN, CHANNEL, SHARE_OTHERS, NOTIFY, RECEIVE, TITLE, SOUND,
                LABELS, LINE, SECONDS, HUD, DianaRare.EXTRA_NAMES))
            context.own(settings.onChange(setting, ignored -> configure()));
        configure();
    }

    static HudWidget widget() {
        return HudWidget.builder("world.diana_share")
                .name("Shared rare mobs").takesTurns("world.diana_burrows", 20).happening(reader -> true)
                .content(reader -> reader.get(CARD).map(Card::render).orElse(Element.EMPTY))
                .preview(CARD, new Card(2, "Inquisitor", false, "type !inq", List.of(
                        new Row("Bob", "Sphinx", 84, 42), new Row("Alice", "King Minos", 21, 8)))).build();
    }

    private void configure() {
        if (!values.get(SkyblockValues.ISLAND).filter("hub"::equals).isPresent()
                || !values.get(RITUAL).orElse(true)) {
            stop();
            return;
        }
        if (token == null || !token.token.equals(settings.get(TOKEN))) {
            token = new ShareToken(settings.get(TOKEN));
            pending = null;
        }
        extras = RareKind.extras(settings.get(DianaRare.EXTRA_NAMES));
        book.configure(settings.get(SECONDS), extras, settings.get(SHARE_OTHERS));
        if (!settings.get(SHARE)) {
            book.forgetTarget();
            pending = echo = null;
        }
        if (!settings.get(RECEIVE)) cleared(book.clearReceived());
        if (listeners.isEmpty()) listen();
        refresh();
    }

    private void listen() {
        var chat = context.service(ChatPatterns.class);
        var id = context.featureId();
        listeners.add(chat.on(id, RarePatterns.DUG, m -> {
            if (settings.get(SHARE)) RareKind.match(m.group("name"), extras).ifPresent(this::dug);
        }));
        listeners.add(chat.on(id, ChatCoordPatterns.CHANNEL, m -> {
            if (book.entries().isEmpty()) return;
            var dead = DianaSharePatterns.DEAD.compiled().matcher(m.group("message"));
            if (dead.matches()) {
                cleared(book.dead(m.group("sender"), DianaSharePatterns.kind(dead.group("kind"))));
                refresh();
            }
        }));
        listeners.add(chat.on(id, DianaSharePatterns.PLAYER_DEATH, m -> {
            String name = m.group("player");
            if (name.equals("You") || name.equalsIgnoreCase(self)) book.forgetTarget();
            cleared(book.died(name.equals("You") ? self : name));
            refresh();
        }));
        listeners.add(triggers.listen(Id.of("world.chat_marker_added"), this::marker));
        listeners.add(context.service(TextInputs.class).add(id, this::hint));
        listeners.add(context.on(MobsUpdated.class, this::scan));
        listeners.add(context.on(MobDied.class, death -> {
            book.killed(death.id());
            refresh();
        }));
    }

    private void stop() {
        listeners.forEach(Subscription::close);
        listeners.clear();
        pending = echo = null;
        self = "";
        cleared(book.reset());
        refresh();
    }

    private Vec3 feet() {
        return position.feet().or(mobs::player).orElse(null);
    }

    private void dug(RareKind kind) {
        Vec3 point = feet();
        if (point == null) return;
        book.dug(kind, point, clock.millis());
        refresh();
        if (settings.get(NOTIFY)) alerts.chat(kind.word + "! "
                + offers.key().map(key -> "Press " + key + " to share it, or type " + token.token + " in chat.")
                        .orElse("Type " + token.token + " in chat to share it."),
                "Enter puts the coordinates in your message. Press it again to send.");
        triggers.fire(Id.of("diana.share_ready"), Map.of("kind", kind.value, "own", true, "approximate", true));
    }

    /** Same bookkeeping as a filled line: the repeat warning and the echo that confirms it. */
    private void sent(ShareOffers.Offer offer) {
        var live = book.target(clock.millis());
        if (live == null || !live.key().equals(offer.key())) return;
        echo = new Offer(offer.text(), live.kind(), offer.channel().id(), live.point());
        book.filled(echo.text, clock.millis());
        refresh();
    }

    private void offer(ShareBook.Target live, long now) {
        if (live == null || !settings.get(SHARE) || !book.fresh(now) || (!live.own() && book.alreadyShared(live))) {
            offers.clear();
            return;
        }
        offers.set(new ShareOffers.Offer(live.key(), shortName(live.kind()),
                ShareOffers.Channel.of(settings.get(CHANNEL)).orElse(ShareOffers.Channel.PARTY),
                ShareToken.fill(live.kind(), live.point()), 60_000, true));
    }

    private void scan(MobsUpdated update) {
        if (!update.self().isBlank()) self = update.self();
        // Sharing others piggybacks on existing reads, never requesting idle scans.
        if (demand == null && !(settings.get(SHARE) && settings.get(SHARE_OTHERS))) return;
        long now = clock.millis();
        Vec3 feet = feet();
        // Never offer to share one that just died: its name tag is still there.
        List<Mob> near = update.mobs();
        if (near.stream().anyMatch(mobs::leftOver)) near = near.stream().filter(mob -> !mobs.leftOver(mob)).toList();
        if (settings.get(SHARE)) book.seen(feet, near, now);
        cleared(book.expire(now));
        cleared(book.checkArrival(feet, near, now));
        refresh();
    }

    private Optional<Hint> hint(TextInputs.Input input) {
        Offer previous = pending;
        pending = null;
        if (!settings.get(SHARE) || input.kind() != TextInputs.Kind.CHAT) return Optional.empty();
        long now = clock.millis();
        if (previous != null && previous.text.equals(input.text())) {
            echo = previous;
            book.filled(previous.text, now);
            triggers.fire(Id.of("diana.share_filled"), Map.of("kind", previous.kind.value, "channel", previous.channel));
            return Optional.empty();
        }
        var hit = token.find(input.text()).orElse(null);
        if (hit == null) return Optional.empty();
        var live = book.target(now);
        if (live == null) return Optional.of(new Hint("No rare mob to share", Tone.WARNING, Optional.empty()));
        var line = hit.apply(ShareToken.fill(live.kind(), live.point()));
        if (line.isEmpty()) return Optional.of(new Hint("Message too long, shorten it", Tone.WARNING, line));
        pending = new Offer(line.get(), live.kind(), hit.channel(), live.point());
        if (book.repeat(pending.text, now))
            return Optional.of(new Hint("Same as last share: Hypixel may refuse it", Tone.WARNING, line));
        String owner = live.approximate() ? "rough spot" : live.own() ? "yours" : "not yours";
        Vec3 p = feet();
        String range = p == null ? "" : " " + Math.round(p.distanceTo(live.point())) + " m";
        String label = live.kind().word + " (" + owner + ")" + range + " · Enter fills it in · " + hit.channel();
        return Optional.of(new Hint(label, Tone.SUCCESS, line));
    }

    /** The rare mob a coordinate note names, or null. */
    static RareKind kind(String note, Set<String> extras) {
        var match = DianaSharePatterns.NOTE.compiled().matcher(note);
        RareKind kind = match.matches() ? DianaSharePatterns.kind(match.group("kind"))
                : RareKind.match(note, extras).orElse(null);
        return kind == null && RareKind.OTHER_RARE.word.equalsIgnoreCase(note) ? RareKind.OTHER_RARE : kind;
    }

    private void marker(Map<String, Object> fields) {
        if (!(fields.get("sender") instanceof String sender) || sender.isBlank()
                || !(fields.get("channel") instanceof String channel) || !(fields.get("note") instanceof String note)
                || !(fields.get("x") instanceof Number x) || !(fields.get("y") instanceof Number y)
                || !(fields.get("z") instanceof Number z)) return;
        RareKind kind = kind(note, extras);
        if (kind == null) return;
        Vec3 point = new Vec3(x.doubleValue(), y.doubleValue(), z.doubleValue());
        if (sender.equalsIgnoreCase(self)) {
            if (echo != null && echo.kind == kind && point.distanceTo(echo.point) <= 3) {
                echo = null;
                triggers.fire(Id.of("diana.share_sent"), Map.of("kind", kind.value, "channel", channel));
            }
            return;
        }
        if (!settings.get(RECEIVE) || !hunter.present()) return;
        long now = clock.millis();
        cleared(book.expire(now));
        cleared(book.received(sender, channel, kind, point, now));
        refresh();
        if (settings.get(TITLE)) alerts.notice("GRIFFIN_FEATHER|minecraft:feather", shortName(kind) + " from " + sender, 3);
        if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
        triggers.fire(Id.of("diana.share_received"), Map.of("kind", kind.value, "channel", channel,
                "sender", sender, "distance", fields.getOrDefault("distance", -1L)));
    }

    private void cleared(List<ShareBook.Removal> removals) {
        for (var removal : removals) {
            triggers.fire(CLEARED, Map.of("kind", removal.report().kind().value, "sender", removal.report().sender(),
                    "reason", removal.reason()));
        }
    }

    private static String shortName(RareKind kind) {
        return kind == RareKind.INQUISITOR ? "Inquisitor" : kind.word;
    }

    private void refresh() {
        long now = clock.millis();
        cleared(book.expire(now));
        var live = book.target(now);
        Vec3 p = feet();
        var entries = new ArrayList<>(book.entries());
        boolean own = live != null && live.own();
        boolean need = book.needsScan(p) || own;
        if (need && demand == null) demand = mobs.need();
        if (!need && demand != null) {
            var previous = demand;
            demand = null;
            previous.close();
        }
        if (live != null || !entries.isEmpty()) {
            if (timer == null) timer = context.scheduler().every(10, this::refresh);
        } else if (timer != null) {
            timer.close();
            timer = null;
        }

        offer(live, now);
        if (live == null) target.clear();
        else target.set(live.kind().value);
        if (live == null || p == null) distance.clear();
        else distance.set(Math.round(p.distanceTo(live.point())));
        if (listeners.isEmpty()) received.clear();
        else received.set((long) entries.size());
        if (p != null) entries.sort(Comparator.comparingDouble(e -> p.distanceTo(e.latest().point())));
        if (entries.isEmpty() || p == null) {
            nearest.clear();
            metres.clear();
            seconds.clear();
        } else {
            var first = entries.getFirst();
            nearest.set(first.latest().kind().word + " · " + first.names());
            metres.set(Math.round(p.distanceTo(first.latest().point())));
            seconds.set(book.seconds(first, now));
        }

        var labels = new ArrayList<Shape>();
        var rows = new ArrayList<Row>();
        for (var entry : entries) {
            var r = entry.latest();
            long remaining = book.seconds(entry, now);
            if (settings.get(LABELS)) {
                String text = r.kind().word + " · " + entry.names() + " · " + TimeText.clock(remaining);
                labels.add(new Shape.Label(r.point().add(.5, 2.8, .5), text, Channel.PARTY.color, true, false));
            }
            if (rows.size() < 3) rows.add(new Row(entry.names(), shortName(r.kind()),
                    p == null ? -1 : Math.round(p.distanceTo(r.point())), remaining));
        }
        if (settings.get(LINE) && p != null && !entries.isEmpty()) {
            Vec3 to = entries.getFirst().latest().point().add(.5, 1, .5);
            if (p.distanceTo(to) > 8) labels.add(new Shape.Guide(to, false, Channel.PARTY.color, false));
        }
        if (!drawn.equals(labels)) {
            drawn = List.copyOf(labels);
            shapes.set(drawn);
        }
        if (settings.get(HUD) && (own || !entries.isEmpty()))
            card.set(new Card(entries.size(), own ? shortName(live.kind()) : null,
                    own && live.approximate(), offers.key().map(key -> "press " + key).orElse("type " + token.token),
                    List.copyOf(rows)));
        else card.clear();
    }

    private record Row(String sender, String mob, long distance, long seconds) {}
    private record Card(int count, String own, boolean approximate, String action, List<Row> received) {
        Element render() {
            var rows = new ArrayList<Element>();
            if (own != null) rows.add(Ui.row("Yours", own + (approximate ? " (rough spot)" : "") + " · " + action,
                    approximate ? Tone.WARNING : Tone.SUCCESS));
            for (var row : received) {
                // The one who shared it stands in chat and at the mark.
                rows.add(Ui.row(row.mob, row.distance < 0 || row.seconds <= 10 ? TimeText.clock(row.seconds) + " left" : row.distance + " m",
                        row.seconds <= 10 ? Tone.WARNING : Tone.NEUTRAL));
            }
            return Ui.card(Ui.header("Shared rare mobs", TimeText.more(count - received.size())), rows);
        }
    }
}
