package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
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
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import io.github.maltenn.skyblockultimate.api.world.Waypoints;
import io.github.maltenn.skyblockultimate.features.world.IncomingShares.Pending;
import io.github.maltenn.skyblockultimate.features.world.IncomingShares.Row;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RegisterFeature(id = "world.coord_share")
public final class CoordShare implements Feature {
    private static final String PREFIX = "world.coord_share.";
    public static final Setting<String> HERE_TOKEN = Setting.text(PREFIX + "here_token", "!here");
    public static final Setting<String> WAYPOINT_TOKEN = Setting.text(PREFIX + "waypoint_token", "!wp");
    public static final Setting<Boolean> AREA_NOTE = Setting.toggle(PREFIX + "area_note", true);
    public static final Setting<Boolean> CARD = Setting.toggle(PREFIX + "card", true);
    public static final Setting<Long> ROWS = Setting.wholeNumber(PREFIX + "rows", 3, 1, 5).onlyIf(CARD);
    public static final Setting<Boolean> KEEP = Setting.toggle(PREFIX + "keep", true).more().onlyIf(CARD);
    public static final Setting<Boolean> REFUSED_LINE = Setting.toggle(PREFIX + "refused_line", true).more();

    /** The Share key offers your spot while no other line waits on it. */
    public static final Setting<Boolean> KEY = Setting.toggle(PREFIX + "key", true);
    public static final Setting<String> KEY_CHANNEL = Setting.choice(PREFIX + "key_channel", "party",
            "party", "guild", "co-op", "all").onlyIf(KEY);
    public static final Setting<String> KEY_WHAT = Setting.choice(PREFIX + "key_what", "spot", "spot", "waypoint").onlyIf(KEY);
    /** One press sends without showing the line first. */
    public static final Setting<Boolean> KEY_AT_ONCE = Setting.toggle(PREFIX + "key_at_once", false).onlyIf(KEY);
    /** As long as the key takes its second press. */
    private static final long OFFER_MILLIS = 10_000;

    static final ValueKey<Long> INCOMING = ValueKey.of("world.coord_share_incoming", Long.class);
    static final ValueKey<String> NEWEST = ValueKey.of("world.coord_share_newest", String.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("world.coord_share_newest_distance", Long.class);
    private static final ValueKey<Card> DISPLAY = ValueKey.of("world.coord_share_card", Card.class);

    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Waypoints waypoints;
    private PlayerPosition position;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private ValuePublisher<Long> count, distance;
    private ValuePublisher<String> newest;
    private ValuePublisher<Card> display;
    private IncomingShares book;
    private String island;
    private ShareToken here, waypoint;
    private ShareFill.Ok offer, spot;
    private ShareOffers.Handle offers;
    private String lastLine;
    private long lastTime;
    private Pending pending;
    private final List<Subscription> confirmations = new ArrayList<>();
    private Subscription timer;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        waypoints = context.service(Waypoints.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        count = context.own(values.publish(INCOMING));
        distance = context.own(values.publish(DISTANCE));
        newest = context.own(values.publish(NEWEST));
        display = context.own(values.publish(DISPLAY));
        book = new IncomingShares(settings.get(ChatCoords.SECONDS));
        island = values.get(SkyblockValues.ISLAND).orElse("");
        context.own(this::reset);
        context.own(values.observe(SkyblockValues.ISLAND, next -> {
            reset();
            island = next.orElse("");
            refresh();
        }));
        tokens();
        for (var setting : List.of(HERE_TOKEN, WAYPOINT_TOKEN))
            context.own(settings.onChange(setting, ignored -> tokens()));
        for (var setting : List.of(CARD, ROWS, KEEP, ChatCoords.SECONDS))
            context.own(settings.onChange(setting, ignored -> {
                book.configure(settings.get(ChatCoords.SECONDS));
                refresh();
            }));
        context.own(context.service(TextInputs.class).add(context.featureId(), this::hint));
        context.own(triggers.listen(ChatCoords.ADDED, this::incoming));
        context.own(triggers.listen(ChatCoords.REACHED, fields -> {
            book.reached((String) fields.get("sender"), axis(fields, "x"), axis(fields, "y"), axis(fields, "z"));
            refresh();
        }));
        var share = context.service(ShareOffers.class);
        offers = context.own(share.open(context.featureId(), ignored -> {
            if (spot != null) sending(spot);
        }));
        context.own(share.whenIdle(context.featureId(), this::offerSpot));
        context.own(context.service(Hud.class).add(widget()));
        refresh();
    }

    private void reset() {
        finish();
        if (timer != null) timer.close();
        timer = null;
        offer = null;
        lastLine = null;
        book.clearIsland();
    }

    private void tokens() {
        here = new ShareToken(settings.get(HERE_TOKEN), "!here");
        waypoint = new ShareToken(settings.get(WAYPOINT_TOKEN), "!wp");
        if (here.token.equalsIgnoreCase(waypoint.token))
            waypoint = new ShareToken(here.token.equalsIgnoreCase("!wp") ? "!wpt" : "!wp", "!wp");
    }

    private Optional<Hint> hint(TextInputs.Input input) {
        var previous = offer;
        offer = null;
        if (island.isBlank() || input.kind() != TextInputs.Kind.CHAT) return Optional.empty();
        if (previous != null && previous.line().equals(input.text())) {
            filled(previous);
            return Optional.empty();
        }
        var local = here.find(input.text());
        var match = local.or(() -> waypoint.find(input.text()));
        if (match.isEmpty()) return Optional.empty();
        var result = ShareFill.build(match.get(), local.isPresent() ? "here" : "waypoint", position.feet(),
                local.isPresent() ? List.of() : waypoints.savedOn(island), values.get(SkyblockValues.AREA).orElse(""),
                settings.get(AREA_NOTE));
        if (result instanceof ShareFill.Problem problem)
            return Optional.of(new Hint(problem.label(), Tone.WARNING, Optional.empty()));
        offer = (ShareFill.Ok) result;
        return Optional.of(offer.hint(offer.line().equals(lastLine) && clock.millis() - lastTime < 60_000));
    }

    /** The player pressed the Share key with nothing waiting: the same line that !here fills in. */
    private boolean offerSpot() {
        if (!settings.get(KEY) || island.isBlank()) return false;
        var channel = ShareOffers.Channel.of(settings.get(KEY_CHANNEL)).orElse(ShareOffers.Channel.PARTY);
        var saved = settings.get(KEY_WHAT).equals("waypoint") ? waypoints.savedOn(island) : List.<Waypoint>of();
        var result = ShareFill.build(new ShareToken.Match("", channel.place(), 0, 0), saved.isEmpty() ? "here" : "waypoint",
                position.feet(), saved, values.get(SkyblockValues.AREA).orElse(""), settings.get(AREA_NOTE));
        if (!(result instanceof ShareFill.Ok ok)) return false;
        spot = ok;
        offers.set(new ShareOffers.Offer("here-" + clock.millis(), ok.name().isEmpty() ? "Your spot" : ShareFill.clip(ok.name(), 24), channel, ok.line(), OFFER_MILLIS, true));
        // Not in a party: nothing may turn up later that the player did not just ask for.
        if (offers.key().isEmpty()) offers.clear();
        return settings.get(KEY_AT_ONCE);
    }

    private void filled(ShareFill.Ok fill) {
        sending(fill);
        triggers.fire(Id.of("world.coord_share_filled"),
                Map.of("kind", fill.kind(), "channel", fill.channel(), "name", fill.name()));
    }

    /** The line is about to go out or just did. Its echo confirms it. */
    private void sending(ShareFill.Ok fill) {
        finish();
        lastTime = clock.millis();
        lastLine = fill.line();
        pending = new Pending(fill.kind(), fill.channel(), fill.x(), fill.y(), fill.z(), lastTime);
        var chat = context.service(ChatPatterns.class);
        for (var pattern : List.of(ChatCoordPatterns.CHANNEL, ChatCoordPatterns.PUBLIC))
            confirmations.add(chat.on(context.featureId(), pattern, m -> echo(m.group("message"))));
        confirmations.add(chat.on(context.featureId(), CoordSharePatterns.REFUSED, ignored -> refused()));
        refresh();
    }

    private void echo(String body) {
        if (pending == null) return;
        var point = new CoordinateParser(true).parse(body).orElse(null);
        if (point == null || !pending.matches(point.x(), point.y(), point.z(), clock.millis())) return;
        Pending sent = pending;
        finish();
        refresh();
        triggers.fire(Id.of("world.coord_share_sent"), Map.of("kind", sent.kind(), "channel", sent.channel()));
    }

    private void refused() {
        if (pending == null || !pending.active(clock.millis())) return;
        String kind = pending.kind();
        finish();
        refresh();
        if (settings.get(REFUSED_LINE)) alerts.urgent("Hypixel refused the repeat · add a note and send again", 3);
        triggers.fire(Id.of("world.coord_share_refused"), Map.of("kind", kind));
    }

    private void finish() {
        pending = null;
        confirmations.forEach(Subscription::close);
        confirmations.clear();
    }

    private static int axis(Map<String, Object> fields, String key) {
        return ((Number) fields.get(key)).intValue();
    }

    private void incoming(Map<String, Object> fields) {
        if (island.isBlank()) return;
        for (Channel channel : Channel.values()) {
            if (!channel.id.equals(fields.get("channel"))) continue;
            book.add(island, (String) fields.get("sender"), channel, axis(fields, "x"), axis(fields, "y"),
                    axis(fields, "z"), (String) fields.get("note"), clock.millis(), pending,
                    values.get(DianaShare.RECEIVED).isPresent());
            refresh();
            return;
        }
    }

    private void refresh() {
        long now = clock.millis();
        book.expire(now);
        if (pending != null && !pending.active(now)) finish();
        boolean active = book.size() > 0 || pending != null;
        if (active && timer == null) timer = context.scheduler().every(10, this::refresh);
        if (!active && timer != null) {
            timer.close();
            timer = null;
        }
        if (island.isBlank()) count.clear();
        else count.set((long) book.size());
        var rows = book.rows(island, position.feet(), now, settings.get(ROWS).intValue());
        if (rows.isEmpty()) {
            newest.clear();
            distance.clear();
        } else {
            Row row = rows.getFirst();
            newest.set(row.sender() + row.bearing());
            row.distance().ifPresentOrElse(distance::set, distance::clear);
        }
        if (rows.isEmpty() || !settings.get(CARD)) display.clear();
        else display.set(new Card(book.size(), rows, settings.get(KEEP)));
    }

    private void keep() {
        if (!settings.get(KEEP) || !settings.get(CARD)) return;
        book.expire(clock.millis());
        var entry = book.newest(island).orElse(null);
        if (entry == null) return;
        KeepName result = KeepName.resolve(entry, waypoints.savedOn(island));
        book.kept(entry);
        if (result.already()) {
            alerts.urgent("Already a waypoint here", 2);
        } else {
            waypoints.put(island, new Waypoint(result.name(), entry.x(), entry.y(), entry.z(), entry.channel().color));
            alerts.urgent("Kept " + result.name() + " as a waypoint", 2);
            triggers.fire(Id.of("world.coord_share_kept"), Map.of("sender", entry.sender(), "name", result.name()));
        }
        refresh();
    }

    private HudWidget widget() {
        return HudWidget.builder("world.coord_share").name("Shared coordinates")
                .happening(reader -> reader.get(DISPLAY).isPresent())
                .content(reader -> reader.get(DISPLAY).map(card -> card.render(reader.get(HudWidget.HOVERED).orElse(false)))
                        .orElse(Element.EMPTY))
                .preview(DISPLAY, new Card(2, List.of(new Row("Alice", "vein", Optional.of(42L), "NE", 95, false),
                        new Row("Bob", "bridge", Optional.of(83L), "S", 9, false)), true))
                .onClick(this::keep).build();
    }

    /** A longer note would make the scoreboard above as wide as the note. */
    private static final int NOTE = 20;

    static String cut(String note) {
        if (note.length() <= NOTE) return note;
        // At a word, so that no half word stands there.
        int word = note.lastIndexOf(' ', NOTE - 1);
        return note.substring(0, word >= NOTE / 2 ? word : NOTE - 1).stripTrailing() + "…";
    }

    private record Card(int count, List<Row> rows, boolean keep) {
        Element render(boolean hovered) {
            List<Element> body = new ArrayList<>();
            for (Row row : rows) {
                // What and which way. Who shared it stands in chat and at the mark in the world.
                String bearing = row.bearing();
                body.add(Ui.row(row.note().isBlank() ? row.sender() : cut(row.note()),
                        row.kept() ? "Kept" : bearing.isEmpty() ? TimeText.clock(row.seconds()) + " left" : bearing.substring(3),
                        row.kept() ? Tone.SUCCESS : Tone.NEUTRAL));
            }
            if (count > rows.size()) body.add(Ui.hint("+" + (count - rows.size()) + " more"));
            if (hovered && keep) body.add(Ui.hint("Click: keep newest as a waypoint"));
            return Ui.card(Element.EMPTY, body);
        }
    }
}
