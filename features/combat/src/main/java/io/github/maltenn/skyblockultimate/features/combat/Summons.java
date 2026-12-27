package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.combat.SummonRoster.Summon;
import java.time.InstantSource;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Your summons' health, warnings before valuable ones die, death notices and soul labels. Read-only. */
@RegisterFeature(id = "combat.summons")
public final class Summons implements Feature {
    private static final String PREFIX = "combat.summons.";
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<Long> WARN_PERCENT = Setting.wholeNumber(PREFIX + "warn_percent", 25, 5, 90);
    public static final Setting<Long> VALUABLE_HEALTH = Setting.wholeNumber(PREFIX + "valuable_health", 0, 0, 2_000_000_000);
    public static final Setting<String> VALUABLE_NAMES = Setting.text(PREFIX + "valuable_names", "");
    public static final Setting<Boolean> WARN_TITLE = Setting.toggle(PREFIX + "warn_title", false);
    public static final Setting<Boolean> WARN_SOUND = Setting.toggle(PREFIX + "warn_sound", false);
    public static final Setting<Boolean> DEATH_ALERT = Setting.toggle(PREFIX + "death_alert", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 16, 4, 64);
    public static final Setting<Boolean> SOUL_LABELS = Setting.toggle(PREFIX + "soul_labels", true);
    public static final Setting<String> SOUL_TEXTURES = Setting.text(PREFIX + "soul_textures", "").onlyIf(SOUL_LABELS);
    public static final Setting<Boolean> SOUL_GUESS = Setting.toggle(PREFIX + "soul_guess", true).more().onlyIf(SOUL_LABELS);
    public static final Setting<Boolean> COMPACT_CHAT = Setting.toggle(PREFIX + "compact_chat", false);
    public static final Setting<Boolean> HIDE_TAGS = Setting.toggle(PREFIX + "hide_tags", false).more();
    public static final Setting<Boolean> SHORT_TAGS = Setting.toggle(PREFIX + "short_tags", false).more();

    public static final ValueKey<Long> COUNT = ValueKey.of("summons.count", Long.class);
    public static final ValueKey<Long> LOWEST_PERCENT = ValueKey.of("summons.lowest_percent", Long.class);
    public static final ValueKey<String> LOWEST = ValueKey.of("summons.lowest", String.class);
    public static final ValueKey<Long> TOTAL_HEALTH = ValueKey.of("summons.total_health", Long.class);
    public static final ValueKey<Long> SOULS = ValueKey.of("summons.souls", Long.class);
    public static final ValueKey<Long> DEATHS = ValueKey.of("summons.deaths", Long.class);
    public static final ValueKey<Long> MANA = ValueKey.of("summons.mana", Long.class);

    private record Row(String name, String health, float fraction, Tone tone) {}
    private record Card(List<Row> rows, int souls) {}
    private static final ValueKey<Card> CARD = ValueKey.of("summons.card", Card.class);
    private final SummonRoster roster = new SummonRoster();
    private final Set<Integer> warned = new HashSet<>();
    /** The mobs of the read before this one. */
    private List<Mob> previous = List.of();
    private static final AcrossWarps<AtomicBoolean> SKIN_SEEN = new AcrossWarps<>(AtomicBoolean::new);
    private AtomicBoolean skinSeen;
    private SoulWatch watch;
    private Set<String> textures;
    private Map<Integer, String> own = Map.of();
    private List<Summon> live = List.of();
    private List<SoulWatch.Soul> labels = List.of();
    private long despawn = -1;
    private long recall = -1;
    private static final WarpMemory<AtomicLong> DEATHS_KEPT = new WarpMemory<>(AtomicLong::new, WarpMemory.SESSION);
    private AtomicLong deaths;
    private boolean summonerSeen;
    private Settings settings;
    private Alerts alerts;
    private Triggers triggers;
    private InstantSource clock;
    private Mobs mobs;
    private WorldShapes.Handle shapes;
    private NameTagText.Handle tags;
    private Subscription filter;
    private Runnable publish;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        clock = context.service(InstantSource.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.meaning(0x55FF55, Tone.SUCCESS);
        shapes.meaning(0xFFAA00, Tone.WARNING);
        shapes.meaning(0xFF5555, Tone.DANGER);
        Values values = context.service(Values.class);
        skinSeen = SKIN_SEEN.of(values);
        publish = publishers(context, values);
        deaths = DEATHS_KEPT.open(context, fresh -> {
            deaths = fresh;
            publish.run();
        });
        reset();
        criteria();
        textures = AshfangTextures.with(HeadSkins.SOUL, settings.get(SOUL_TEXTURES));
        context.own(settings.onChange(SOUL_TEXTURES, value -> textures = AshfangTextures.with(HeadSkins.SOUL, value)));
        context.own(settings.onChange(VALUABLE_HEALTH, ignored -> criteria()));
        context.own(settings.onChange(VALUABLE_NAMES, ignored -> criteria()));
        context.own(settings.onChange(HUD, ignored -> publish.run()));
        context.on(GameContextChanged.class, ignored -> reset());
        context.on(MobsUpdated.class, this::read);
        context.on(MobDied.class, event -> {
            for (Mob mob : previous) if (mob.id() == event.id()) remember(mob, clock.millis());
        });

        ChatPatterns chat = context.service(ChatPatterns.class);
        var mana = context.own(values.publish(MANA));
        context.own(chat.on(context.featureId(), SummonPatterns.SPAWNED, match -> {
            summonerSeen = true;
            long cost = match.number("mana");
            mana.set(cost);
            triggers.fire(Id.of("summons.spawned"), Map.of("name", match.group("name"), "mana", cost));
        }));
        context.own(chat.on(context.featureId(), SummonPatterns.DESPAWNED, ignored -> despawn = clock.millis()));
        context.own(chat.on(context.featureId(), SummonPatterns.RECALLED, ignored -> recall = clock.millis()));
        display(context);
        context.own(settings.onChange(COMPACT_CHAT, ignored -> display(context)));
        context.own(settings.onChange(SHORT_TAGS, ignored -> display(context)));
        context.own(settings.onChange(HIDE_TAGS, ignored -> display(context)));
        context.own((Subscription) this::closeDisplay);

        context.own(context.service(Hud.class).add(HudWidget.builder("combat.summons").hiddenByDefault()
                .name("hud.combat.summons").placement(Placement.screen(Anchor.TOP_LEFT, 8, 130))
                .content(Summons::content).activity(CARD)
                .preview(CARD, new Card(List.of(new Row("Tank Zombie", "1.2M/2.1M HP", .57f, Tone.SUCCESS)), 2))
                .build()));
    }

    private static Set<String> entries(String csv) {
        Set<String> result = new HashSet<>();
        for (String part : csv.split(",")) if (!part.isBlank()) result.add(part.strip());
        return result;
    }

    private void criteria() {
        roster.criteria(settings.get(VALUABLE_HEALTH), entries(settings.get(VALUABLE_NAMES).toLowerCase(Locale.ROOT)));
    }

    private void reset() {
        roster.clear();
        warned.clear();
        previous = List.of();
        watch = new SoulWatch(skinSeen);
        despawn = recall = -1;
        live = List.of();
        labels = List.of();
        own = Map.of();
        if (tags != null) tags.refresh();
        shapes.set(List.of());
        publish.run();
    }

    private void read(MobsUpdated event) {
        if (event.self().isEmpty() || mobs.player().isEmpty()) {
            reset();
            return;
        }
        long now = clock.millis();
        Vec3 player = mobs.player().orElseThrow();
        var read = roster.update(mobs.nameTags(), event.self(), player, now);
        boolean idle = labels.isEmpty() && live.isEmpty() && read.live().isEmpty() && read.gone().isEmpty();
        souls(event.mobs(), player, now);
        if (idle && labels.isEmpty()) return;
        live = read.live();
        Map<Integer, String> names = new HashMap<>();
        for (Summon summon : live) names.put(summon.tagId(), event.self());
        if (!names.equals(own)) {
            own = names;
            if (tags != null) tags.refresh();
        }
        List<Shape> draw = new ArrayList<>();
        List<Shape.Label> words = new ArrayList<>();
        if (!live.isEmpty() && settings.get(OUTLINE)) {
            for (NameTag tag : mobs.nameTags()) {
                if (draw.size() >= 16) break;
                if (!own.containsKey(tag.id())) continue;
                Summon s = live.stream().filter(it -> it.tagId() == tag.id()).findFirst().orElseThrow();
                int color = color(s.tone());
                body(tag, event.mobs()).ifPresent(box -> {
                    draw.add(new Shape.Outline(box, color, false, false));
                    if (s.tone() != Tone.SUCCESS) {
                        words.add(Shape.Label.over(box, s.tone() == Tone.WARNING ? "Hurt" : "Nearly dead", color));
                    }
                });
            }
        }
        for (var soul : labels) draw.add(new Shape.Label(soul.position().add(0, 2.5, 0),
                soul.label(), 0xff55ffff, false, false));
        shapes.set(draw, words);
        for (var gone : read.gone()) departed(gone, now);
        publish.run();
        for (Summon summon : live) check(summon);
    }

    static int color(Tone tone) {
        return switch (tone) {
            case SUCCESS -> 0xff55ff55;
            case WARNING -> 0xffffaa00;
            default -> 0xffff5555;
        };
    }

    /** Follows deaths nearby, which name a soul, and the souls themselves. */
    private void souls(List<Mob> nearby, Vec3 player, long now) {
        if (!settings.get(SOUL_LABELS)) {
            if (previous.isEmpty() && labels.isEmpty()) return;
            previous = List.of();
            watch = new SoulWatch(skinSeen);
            labels = List.of();
            return;
        }
        // Runs on every read, for everybody: compare the two lists in place and keep nothing else.
        for (int i = 0; i < previous.size(); i++) {
            Mob mob = previous.get(i);
            if (!present(mob.id(), i, nearby) && player.distanceTo(mob.position()) <= 16) remember(mob, now);
        }
        previous = nearby;
        labels = watch.update(mobs.heads(), textures, settings.get(SOUL_GUESS), summonerSeen, now);
    }

    /** Whether the mob is still there, most likely at the same place in the list. */
    private static boolean present(int id, int hint, List<Mob> nearby) {
        if (hint < nearby.size() && nearby.get(hint).id() == id) return true;
        for (int i = 0; i < nearby.size(); i++) if (nearby.get(i).id() == id) return true;
        return false;
    }

    private void remember(Mob mob, long now) {
        watch.deaths(mob.name(), mob.level().orElse(0), mob.maxHealth().orElse(mob.health().orElse(0)),
                mob.position(), now);
    }

    private static Optional<Box> body(NameTag tag, List<Mob> nearby) {
        Box best = null;
        double nearest = Double.POSITIVE_INFINITY;
        boolean matched = false;
        for (Mob mob : nearby) {
            if (mob.box().isEmpty()) continue;
            boolean exact = !mob.lines().isEmpty() && mob.lines().getFirst().equals(tag.text());
            if (matched && !exact) continue;
            Box box = mob.box().orElseThrow();
            Vec3 center = box.center();
            Vec3 p = tag.position();
            double dy = p.y() - box.max().y();
            if (!exact && (dy < 0 || dy > 3.5 || Math.hypot(center.x() - p.x(), center.z() - p.z()) > .9)) continue;
            double distance = center.distanceTo(p);
            if (exact && !matched || distance < nearest) {
                best = box;
                matched = exact;
                nearest = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    private void check(Summon s) {
        long threshold = settings.get(WARN_PERCENT);
        if (s.fraction() > (threshold + 10) / 100.0) warned.remove(s.tagId());
        if (s.fraction() <= threshold / 100.0 && roster.valuable(s) && warned.add(s.tagId())) {
            if (settings.get(WARN_TITLE)) alerts.title(s.summary(), 1.5);
            else alerts.urgent(s.summary(), 2);
            if (settings.get(WARN_SOUND)) alerts.sound(Alerts.Sound.BELL);
            triggers.fire(Id.of("summons.low"), Map.of("name", s.name(), "percent", s.percent(), "max_health", s.max()));
        }
    }

    private void departed(SummonRoster.Gone gone, long now) {
        warned.remove(gone.tagId());
        var reason = SummonRoster.classify(gone, despawn, recall, now, settings.get(RANGE));
        if (reason != SummonRoster.Reason.DIED) {
            triggers.fire(Id.of("summons.gone"), Map.of("name", gone.name(), "reason", reason.name().toLowerCase(Locale.ROOT)));
            return;
        }
        deaths.incrementAndGet();
        String message = gone.name() + " died";
        if (settings.get(DEATH_ALERT)) {
            alerts.chat(message + " (" + SlayerTracker.shortNumber(gone.max()) + " max health)");
            // Every summon counts as valuable until the player names the ones that matter.
            if (gone.wasValuable() && (settings.get(VALUABLE_HEALTH) > 0 || !settings.get(VALUABLE_NAMES).isBlank())) {
                alerts.title(message, 1.5);
                alerts.sound(Alerts.Sound.BELL);
            }
        }
        triggers.fire(Id.of("summons.died"), Map.of("name", gone.name(), "max_health", gone.max(),
                "valuable", gone.wasValuable()));
    }

    private Runnable publishers(FeatureContext context, Values values) {
        var count = context.own(values.publish(COUNT));
        var lowest = context.own(values.publish(LOWEST));
        var percent = context.own(values.publish(LOWEST_PERCENT));
        var hp = context.own(values.publish(TOTAL_HEALTH));
        var souls = context.own(values.publish(SOULS));
        var dead = context.own(values.publish(DEATHS));
        var card = context.own(values.publish(CARD));
        return () -> {
            count.set((long) live.size());
            souls.set((long) labels.size());
            dead.set(deaths.get());
            hp.set(live.stream().mapToLong(Summon::health).sum());
            if (live.isEmpty()) {
                lowest.clear();
                percent.clear();
            } else {
                lowest.set(live.getFirst().summary());
                percent.set(live.getFirst().percent());
            }
            if (live.isEmpty() || !settings.get(HUD)) card.clear();
            else card.set(new Card(live.stream().map(s -> new Row(s.name(),
                    SlayerTracker.shortNumber(s.health()) + "/" + SlayerTracker.shortNumber(s.max()) + " HP",
                    (float) s.fraction(), s.tone())).toList(), labels.size()));
        };
    }

    static Element content(ValueReader values) {
        Card card = values.get(CARD).orElse(null);
        if (card == null) return Element.EMPTY;
        List<Element> rows = new ArrayList<>();
        for (Row row : card.rows) {
            rows.add(Ui.row(row.name, row.health, row.tone));
            rows.add(Ui.meter(row.fraction, row.tone));
        }
        if (card.souls > 0) rows.add(Ui.row("Souls to take", card.souls + " near"));
        return Ui.card(Ui.header("Summons", Ui.chip(card.rows.size() + " alive", Tone.NEUTRAL)), rows);
    }

    private void closeDisplay() {
        if (filter != null) filter.close();
        if (tags != null) tags.close();
        filter = null;
        tags = null;
    }

    private void display(FeatureContext context) {
        closeDisplay();
        if (settings.get(COMPACT_CHAT)) filter = context.service(ChatFilter.class).add(context.featureId(),
                ChatFilter.Filter.named(ChatFilter.Kind.of("Summon messages", settings, COMPACT_CHAT), Summons::compact));
        if (settings.get(SHORT_TAGS) || settings.get(HIDE_TAGS)) tags = context.service(NameTagText.class).add(context.featureId(), this::shorten);
    }

    private static ChatFilter.Decision compact(String line) {
        var match = SummonPatterns.SPAWNED.compiled().matcher(line);
        if (match.matches()) return ChatFilter.Decision.styled(List.of(
                new ChatFilter.Span("Summoned " + match.group("name"), 0x55ff55, false),
                new ChatFilter.Span(" · " + match.group("mana") + " mana", 0x55ffff, false)), line);
        if (SummonPatterns.DESPAWNED.compiled().matcher(line).matches()
                || SummonPatterns.RECALLED.compiled().matcher(line).matches()) return ChatFilter.Decision.HIDE;
        return ChatFilter.Decision.KEEP;
    }

    private Optional<NameTagText.Edit> shorten(NameTagText.Tag tag) {
        String owner = own.get(tag.entityId());
        if (owner == null) return Optional.empty();
        var match = SummonPatterns.TAG.compiled().matcher(tag.plain());
        if (!match.matches() || !owner.equalsIgnoreCase(match.group("owner"))) return Optional.empty();
        if (settings.get(HIDE_TAGS)) return Optional.of(NameTagText.Edit.hide());
        int start = match.start("owner");
        int end = match.start("name");
        if (tag.plain().length() - (end - start) > 64) return Optional.empty();
        List<NameTagText.Span> spans = new ArrayList<>();
        int offset = 0;
        for (var span : tag.spans()) {
            String text = span.text();
            int from = Math.clamp(start - offset, 0, text.length());
            int to = Math.clamp(end - offset, 0, text.length());
            String keep = text.substring(0, from) + text.substring(to);
            if (!keep.isEmpty()) spans.add(new NameTagText.Span(keep, span.rgb(), span.bold()));
            offset += text.length();
        }
        return spans.size() > 16 ? Optional.empty() : Optional.of(NameTagText.Edit.text(spans));
    }
}
