package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.AcrossWarps;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.time.InstantSource;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/** Prepares a line about the last catch or the fishing spot: for the chat box, and a fresh catch for the Share key. */
@RegisterFeature(id = "fishing.share_key")
public final class FishShare implements Feature {
    private static final String PREFIX = "fishing.share_key.";
    public static final Setting<String> CATCH_TOKEN = Setting.text(PREFIX + "catch_token", "!catch").main();
    public static final Setting<String> SPOT_TOKEN = Setting.text(PREFIX + "spot_token", "!spot").main();
    public static final Setting<String> CATCH_TEMPLATE = Setting.text(PREFIX + "catch_template",
            "{double}{creature} ({rarity}) at {area} | x: {x}, y: {y}, z: {z}");
    public static final Setting<String> SPOT_TEMPLATE = Setting.text(PREFIX + "spot_template",
            "x: {x}, y: {y}, z: {z} | {area}");
    public static final Setting<Boolean> HOTSPOTS = Setting.toggle(PREFIX + "hotspots", true);
    public static final Setting<String> HOTSPOT_TEMPLATE = Setting.text(PREFIX + "hotspot_template",
            "x: {x}, y: {y}, z: {z} | {hotspot} at {area}").more();
    public static final Setting<String> CHANNEL = Setting.choice(PREFIX + "channel", "party",
            "party", "guild", "all", "current");
    public static final Setting<String> MIN_CATCH = Setting.choice(PREFIX + "min_catch", "rare", "rare", "any");
    public static final Setting<Long> CATCH_MINUTES = Setting.wholeNumber(PREFIX + "catch_minutes", 5, 1, 60);
    public static final Setting<Long> GAP_SECONDS = Setting.wholeNumber(PREFIX + "gap_seconds", 3, 0, 30);
    static final ValueKey<String> LAST = ValueKey.of("fishing.share_last", String.class);
    static final ValueKey<Long> FILLS = ValueKey.of("fishing.share_fills", Long.class);
    static final Id FILLED = Id.of("fishing.share_filled");
    private static final Map<String, String> CHANNELS = Map.of(
            "/pc", "party", "/gc", "guild", "/ac", "all", "/cc", "co-op");

    /** How long a fresh catch waits for the Share key. The chat fill keeps it for {@link #CATCH_MINUTES}. */
    private static final long OFFER_MILLIS = 60_000;
    /** How long a hotspot line waits for the press that sends it. */
    private static final long HOTSPOT_MILLIS = 15_000;

    private record Offer(String line, String channel, String kind, String name) {}
    private Settings settings;
    private InstantSource clock;
    private Values values;
    private PlayerPosition position;
    private Triggers triggers;
    private ValuePublisher<String> summary;
    private ValuePublisher<Long> fills;
    private static final Setting<Boolean> ENABLED = Setting.toggle("fishing.share_key.enabled", true);

    /** The catch stays shareable after an island change, which restarts the feature. */
    private static final class Session {
        private long total;
        private ShareCatch last;
        private String filled;
        private long filledAt;
        private long catches;
    }
    private static final AcrossWarps<Session> SESSION = new AcrossWarps<>(Session::new);
    private Session session;
    private boolean hookLine, doubled, outsideParty;
    private Offer pending;
    private ShareOffers.Handle offers;
    /** Its own place: a line for a hotspot must not push out a catch that waits. */
    private ShareOffers.Handle spots;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        values = context.service(Values.class);
        position = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        summary = context.own(values.publish(LAST));
        fills = context.own(values.publish(FILLS));
        context.own(() -> {
            if (!settings.get(ENABLED)) SESSION.forget(values);
        });
        session = SESSION.of(values);
        fills.set(session.total);
        for (var setting : List.of(CATCH_TOKEN, SPOT_TOKEN, CATCH_TEMPLATE, SPOT_TEMPLATE,
                CHANNEL, MIN_CATCH, CATCH_MINUTES, GAP_SECONDS, HOTSPOTS, HOTSPOT_TEMPLATE)) settings.get(setting);
        Consumer<ShareOffers.Offer> note = sent -> {
            session.filled = "/" + switch (sent.channel()) {
                case PARTY -> "pc ";
                case GUILD -> "gc ";
                case ALL -> "ac ";
                case COOP -> "cc ";
            } + sent.text();
            session.filledAt = clock.millis();
        };
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), note));
        spots = context.own(context.service(ShareOffers.class).open(context.featureId(), note));
        context.own(context.service(ShareOffers.class).whenIdle(context.featureId(), this::offerHotspot));
        context.own(settings.onChange(CHANNEL, ignored -> {
            offers.clear();
            spots.clear();
        }));
        // The answer about the party may be older than this start.
        outsideParty = context.service(SkyblockState.class).party().filter(party -> !party.inParty()).isPresent();
        context.on(PartyChanged.class, event -> outsideParty = !event.party().inParty());
        var chat = context.service(ChatPatterns.class);
        var owner = context.featureId();
        for (var pattern : List.of(SeaCreatureSpecies.DOUBLE_HOOK, SeaCreatureSpecies.DOUBLE_HOOK_ALT))
            context.own(chat.on(owner, pattern, match -> hookLine = true));
        // GameSession posts this after dispatching patterns, including for unrelated chat.
        context.on(ChatReceived.class, event -> {
            doubled = hookLine;
            hookLine = false;
        });
        context.own(chat.onAny(owner, SeaCreatureSpecies.LINES, match -> {
            var species = SeaCreatureSpecies.species(match);
            if (species.rare() || any()) remember(new ShareCatch("sea creature", species.name(), species.rarity(),
                    species.category(), doubled || match.group("double") != null, "", "", 1, clock.millis()));
        }));
        context.own(chat.on(owner, TreasurePatterns.TREASURE, this::treasure));
        context.own(chat.on(owner, FishingTracker.TROPHY, match -> {
            String tier = match.group("tier");
            if (any() || tier.equals("GOLD") || tier.equals("DIAMOND"))
                remember(new ShareCatch("trophy fish", match.group("fish"), tier.toLowerCase(Locale.ROOT),
                        "", false, "", tier, FishingTracker.trophyCount(match), clock.millis()));
        }));
        context.scheduler().every(20, this::refresh);
        context.own(context.service(TextInputs.class).add(owner, this::hint));
    }

    private boolean any() {
        return settings.get(MIN_CATCH).equals("any");
    }

    private void treasure(TextMatch match) {
        String grade = match.group("grade");
        if (!any() && grade.equals("GOOD")) return;
        long count = match.group("count") != null ? match.number("count")
                : match.group("suffix") != null ? match.number("suffix") : 1;
        remember(new ShareCatch("treasure", match.group("item"), grade.toLowerCase(Locale.ROOT),
                "", false, grade, "", count, clock.millis()));
    }

    private void remember(ShareCatch caught) {
        session.last = caught;
        refresh();
        offer();
    }

    /** The line as it reads at the catch: the creature is here, wherever you walk next. */
    private void offer() {
        var channel = ShareOffers.Channel.of(settings.get(CHANNEL)).orElse(null);
        String body = position.feet().isEmpty() ? "" : fill(settings.get(CATCH_TEMPLATE), session.last);
        if (channel == null || body.isEmpty()) offers.clear();
        else offers.set(new ShareOffers.Offer("catch" + ++session.catches, title(session.last.name()), channel, body, OFFER_MILLIS, true));
    }

    /** The player pressed the Share key at a hotspot with nothing waiting. The next press sends the line. */
    private boolean offerHotspot() {
        var spot = values.get(Hotspots.PLACE).orElse(null);
        var channel = ShareOffers.Channel.of(settings.get(CHANNEL)).orElse(null);
        if (spot == null || channel == null || !settings.get(HOTSPOTS)) return false;
        String body = ShareTemplate.fill(settings.get(HOTSPOT_TEMPLATE), fields(spot.position().x(),
                spot.position().y() - 1, spot.position().z()));
        if (body.isEmpty()) return false;
        spots.set(new ShareOffers.Offer("hotspot" + clock.millis(), title(spot.name()), channel, body,
                HOTSPOT_MILLIS, true));
        // Not in a party: nothing may turn up later that the player did not just ask for.
        if (spots.key().isEmpty()) spots.clear();
        return false;
    }

    private static String title(String name) {
        return name.length() > 40 ? name.substring(0, 39) + "…" : name;
    }

    /** @param caught null for the spot alone */
    private String fill(String template, ShareCatch caught) {
        var fields = position.feet().map(point -> fields(point.x(), point.y(), point.z())).orElseGet(HashMap::new);
        if (caught != null) fields.putAll(caught.fields(clock.millis()));
        return ShareTemplate.fill(template, fields);
    }

    private Map<String, Object> fields(double x, double y, double z) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("x", (long) Math.floor(x));
        fields.put("y", (long) Math.floor(y));
        fields.put("z", (long) Math.floor(z));
        String island = values.get(SkyblockValues.ISLAND).orElse("");
        fields.put("island", island);
        fields.put("server", values.get(SkyblockValues.SERVER).orElse(""));
        fields.put("area", values.get(FishingAreas.NAME).filter(s -> !s.isBlank())
                .or(() -> values.get(SkyblockValues.AREA).filter(s -> !s.isBlank())).orElse(island));
        values.get(Hotspots.PLACE).ifPresent(spot -> fields.put("hotspot", spot.name()));
        return fields;
    }

    private void refresh() {
        if (session.last == null) return;
        long now = clock.millis();
        long age = now - session.last.atMillis();
        if (age < 0 || age > settings.get(CATCH_MINUTES) * 60000) {
            session.last = null;
            summary.clear();
        } else {
            summary.set(session.last.name() + " · " + session.last.rarity() + " · " + session.last.ago(now) + " ago");
        }
    }

    private Optional<Hint> hint(TextInputs.Input input) {
        Offer previous = pending;
        pending = null;
        if (input.kind() != TextInputs.Kind.CHAT) return Optional.empty();
        long now = clock.millis();
        if (previous != null && previous.line.equals(input.text())) {
            session.filled = previous.line;
            session.filledAt = now;
            fills.set(++session.total);
            triggers.fire(FILLED, Map.of("kind", previous.kind, "channel", previous.channel, "name", previous.name));
            return Optional.empty();
        }
        String token = input.text().strip();
        String channel = settings.get(CHANNEL);
        if (token.startsWith("/")) {
            int space = token.indexOf(' ');
            if (space < 0) return Optional.empty();
            channel = CHANNELS.get(token.substring(0, space).toLowerCase(Locale.ROOT));
            if (channel == null) return Optional.empty();
            token = token.substring(space).strip();
        }
        String catchToken = token(settings.get(CATCH_TOKEN), "!catch");
        String spotToken = token(settings.get(SPOT_TOKEN), "!spot");
        if (catchToken.equalsIgnoreCase(spotToken))
            spotToken = catchToken.equalsIgnoreCase("!spot") ? "!fishspot" : "!spot";
        boolean spot = token.equalsIgnoreCase(spotToken);
        if (!spot && !token.equalsIgnoreCase(catchToken)) return Optional.empty();

        refresh();
        if (!spot && session.last == null) return warning("No catch to share yet");
        long wait = settings.get(GAP_SECONDS) * 1000 - (now - session.filledAt);
        if (session.filled != null && wait > 0) return warning("Wait " + (wait + 999) / 1000 + "s before sharing again");
        if (spot && position.feet().isEmpty()) return warning("No fishing position");
        String body = fill(settings.get(spot ? SPOT_TEMPLATE : CATCH_TEMPLATE), spot ? null : session.last);
        if (body.isEmpty() || body.length() > 252) return warning("Your share text is empty or over 252 characters");
        String prefix = switch (channel) {
            case "party" -> "/pc ";
            case "guild" -> "/gc ";
            case "all" -> "/ac ";
            case "co-op" -> "/cc ";
            default -> "";
        };
        String line = prefix + body;
        pending = new Offer(line, channel, spot ? "spot" : "catch", spot ? "" : session.last.name());
        boolean repeat = line.equals(session.filled);
        boolean absent = outsideParty && channel.equals("party");
        String title = spot ? "Fishing spot" : title(session.last.name());
        String label = repeat ? "Same as last share: Hypixel may refuse it" : title + " · Enter fills it in · " + channel;
        if (absent) label += " · not in a party";
        return Optional.of(new Hint(label, repeat || absent ? Tone.WARNING : Tone.SUCCESS, Optional.of(line)));
    }

    private static String token(String raw, String fallback) {
        String value = raw.strip();
        return value.isEmpty() || value.equalsIgnoreCase("!here") || value.startsWith("/")
                || value.length() > 256 || value.contains("§") || value.chars().anyMatch(Character::isWhitespace)
                ? fallback : value;
    }

    private static Optional<Hint> warning(String label) {
        return Optional.of(new Hint(label, Tone.WARNING, Optional.empty()));
    }
}
