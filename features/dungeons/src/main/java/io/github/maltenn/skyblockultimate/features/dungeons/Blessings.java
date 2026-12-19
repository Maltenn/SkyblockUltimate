package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

@RegisterFeature(id = "dungeons.blessings", islands = {"dungeon"})
public final class Blessings implements Feature {
    private static final String ID = "dungeons.blessings";
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);
    public static final Setting<Boolean> FINDER = Setting.toggle(ID + ".finder", true);
    public static final Setting<Long> FLASH_SECONDS = Setting.wholeNumber(ID + ".flash_seconds", 5, 0, 15);
    public static final Setting<Boolean> SHOW_LIFE = Setting.toggle(ID + ".show_life", true);
    public static final Setting<Boolean> SHOW_STONE = Setting.toggle(ID + ".show_stone", true);
    public static final Setting<Boolean> SHOW_WISDOM = Setting.toggle(ID + ".show_wisdom", true);
    public static final Setting<Boolean> ALERT_TIME = Setting.toggle(ID + ".alert_time", false);

    public static final ValueKey<String> SUMMARY = ValueKey.of("dungeon.blessings", String.class);
    public static final ValueKey<Boolean> ESTIMATE = ValueKey.of("dungeon.blessings_estimate", Boolean.class);
    static final ValueKey<BlessingCard> CARD = ValueKey.of("dungeon.blessings_card", BlessingCard.class);
    private static final Id GAINED = Id.of("dungeon.blessing_gained");

    private final BlessingBook book = new BlessingBook();
    private final RunClock clock = new RunClock();
    private final Map<BlessingType, ValuePublisher<Long>> totals = new EnumMap<>(BlessingType.class);
    private ValuePublisher<String> summary;
    private ValuePublisher<Boolean> estimate;
    private ValuePublisher<BlessingCard> card;
    private BlessingCard displayed;
    private Settings settings;
    private SkyblockState state;
    private InstantSource time;
    private Triggers triggers;
    private Alerts alerts;
    private boolean flashing;
    private boolean serverKnown;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        state = context.service(SkyblockState.class);
        time = context.service(InstantSource.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        var values = context.service(Values.class);
        for (var type : BlessingType.values()) {
            var key = ValueKey.of("dungeon.blessing_" + type.id(), Long.class);
            totals.put(type, context.own(values.publish(key)));
        }
        summary = context.own(values.publish(SUMMARY));
        estimate = context.own(values.publish(ESTIMATE));
        card = context.own(values.publish(CARD));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).hiddenByDefault().name("Blessings")
                .placement(Placement.screen(Anchor.TOP_RIGHT, -8, 270)).show(Show.ALWAYS).rows(2)
                .content(v -> v.get(CARD).map(BlessingCard::render).orElse(Element.EMPTY))
                .preview(CARD, BlessingCard.PREVIEW).build()));
        for (var setting : List.of(HUD, FINDER, FLASH_SECONDS, SHOW_LIFE, SHOW_STONE, SHOW_WISDOM, ALERT_TIME)) {
            context.own(settings.onChange(setting, ignored -> redraw()));
        }
        clock.update(DungeonText.lines(state.sidebar()));
        context.on(SidebarChanged.class, event -> {
            boolean known = clock.floor() != null;
            if (clock.update(DungeonText.lines(event.sidebar())) && known) reset();
        });
        context.on(ProfileChanged.class, ignored -> reset());
        serverKnown = values.get(SkyblockValues.SERVER).isPresent();
        context.own(values.observe(SkyblockValues.SERVER, server -> {
            // The first sidebar can arrive after Tab and establishes the server baseline.
            if (serverKnown) reset();
            serverKnown = server.isPresent();
        }));
        var chat = context.service(ChatPatterns.class);
        for (var pattern : BlessingPatterns.CHAT) {
            context.own(chat.on(context.featureId(), pattern, this::found));
        }
        context.scheduler().every(10, this::poll);
        poll();
    }

    private void reset() {
        book.reset();
        redraw();
    }

    private void poll() {
        var update = book.poll(state.tabList().footer(), time.millis());
        if (update.changed() || flashing) redraw();
        update.gains().forEach(this::fire);
    }

    private void found(TextMatch match) {
        Roman.parse(match.group("level")).ifPresent(level -> {
            String player = match.result().namedGroups().containsKey("player") ? match.group("player") : null;
            var gain = book.found(match.group("type"), level, Objects.toString(player, ""),
                    match.pattern().key().toString(), time.millis());
            redraw();
            gain.ifPresent(this::fire);
        });
    }

    private void fire(BlessingBook.Gain gain) {
        triggers.fire(GAINED, Map.of("type", gain.type(), "level", (long) gain.amount(),
                "total", (long) gain.total(), "player", gain.player(), "source", gain.source()));
        if (gain.type().equals("Time") && settings.get(ALERT_TIME)) {
            alerts.line("Blessing of Time " + gain.amount(), 3);
        }
    }

    private boolean visible(String type) {
        return switch (type) {
            case "Life" -> settings.get(SHOW_LIFE);
            case "Stone" -> settings.get(SHOW_STONE);
            case "Wisdom" -> settings.get(SHOW_WISDOM);
            default -> true;
        };
    }

    private void redraw() {
        var levels = book.levels();
        totals.forEach((type, publisher) -> {
            if (book.seen() || levels.containsKey(type.label())) {
                publisher.set(levels.getOrDefault(type.label(), 0).longValue());
            } else publisher.clear();
        });
        if (book.seen() || !levels.isEmpty()) {
            var text = new StringJoiner(", ");
            levels.forEach((type, level) -> text.add(type + " " + level));
            summary.set(text.toString());
            estimate.set(book.estimated());
        } else {
            summary.clear();
            estimate.clear();
        }
        flashing = false;
        var next = settings.get(HUD) ? buildCard(levels) : null;
        if (Objects.equals(next, displayed)) return;
        displayed = next;
        if (next == null) card.clear();
        else card.set(next);
    }

    private BlessingCard buildCard(Map<String, Integer> levels) {
        var first = new ArrayList<Span>();
        var second = new ArrayList<Span>();
        long now = time.millis();
        long duration = settings.get(FLASH_SECONDS) * 1000;
        for (var entry : levels.entrySet()) {
            String type = entry.getKey();
            if (!visible(type)) continue;
            var row = type.equals("Power") || type.equals("Time") ? first : second;
            if (!row.isEmpty()) row.add(Span.of(" · "));
            String text = type + " " + (book.estimated(type) ? "~" : "") + entry.getValue();
            int amount = book.flash(type, now, duration);
            if (amount > 0) {
                flashing = true;
                row.add(Span.of(text + " +" + amount, Tone.SUCCESS.text()));
            } else row.add(Span.of(text));
        }
        if (first.isEmpty() && second.isEmpty()) return null;
        var last = book.last();
        String finder = "";
        if (settings.get(FINDER) && last != null && !last.player().isEmpty() && visible(last.type())
                && levels.containsKey(last.type())) {
            finder = "Last: " + last.player() + ", " + last.type() + " " + last.amount();
        }
        return new BlessingCard(List.copyOf(first), List.copyOf(second), finder);
    }
}
