package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.ServerChanged;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers.Channel;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.text.TextInputs;
import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Anchor;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.SoundHeard;
import io.github.maltenn.skyblockultimate.api.world.Sounds;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.combat.Sighting.Owner;
import io.github.maltenn.skyblockultimate.features.combat.Sighting.Tracked;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@RegisterFeature(id = "combat.vanquisher", islands = {"crimson_isle"})
public final class Vanquisher implements Feature {
    private static final String ID = "combat.vanquisher";
    private static final String WITHER = "minecraft:entity.wither.spawn";
    public static final Setting<Boolean> TITLE = Setting.toggle(ID + ".title", true);
    public static final Setting<Boolean> SOUND = Setting.toggle(ID + ".sound", true);
    public static final Setting<Boolean> CHAT = Setting.toggle(ID + ".chat", true);
    public static final Setting<Boolean> NEARBY_ALERT = Setting.toggle(ID + ".nearby_alert", true);
    public static final Setting<Boolean> PARTY_ALERT = Setting.toggle(ID + ".party_alert", true);
    public static final Setting<Boolean> OUTLINE = Setting.toggle(ID + ".outline", true);
    public static final Setting<Boolean> LABELS = Setting.toggle(ID + ".labels", true);
    public static final Setting<String> COLOR = Setting.text(ID + ".color", "").more();
    public static final Setting<Boolean> SHARE = Setting.toggle(ID + ".share", true);
    public static final Setting<String> TOKEN = Setting.text(ID + ".token", "!vq").more();
    public static final Setting<Boolean> SHARE_OTHERS = Setting.toggle(ID + ".share_others", true).more();
    public static final Setting<Boolean> SHARE_SERVER = Setting.toggle(ID + ".share_server", false).more();
    public static final Setting<String> SHARE_CHANNEL = Setting.choice(ID + ".share_channel", "party",
            "party", "guild", "co-op", "all").more();
    public static final Setting<Boolean> KILLS_SINCE = Setting.toggle(ID + ".kills_since", true).more();
    public static final Setting<Boolean> HUD = Setting.toggle(ID + ".hud", true);

    /** A shared point this close to a mob is that mob, however far it walked since. */
    private static final double SAME_BLOCKS = 16;

    private static final class Name {
        final String text;
        final boolean matches;
        long read;

        Name(String text) {
            this.text = text;
            matches = matches(text);
        }
    }
    private record Offer(String text, String owner, String channel) {}
    private record Shared(String sender, double distance, Vec3 point, long until) {}
    private record Mark(int id, long x, long y, long z, int color, boolean outline, String label) {}
    private record Row(String name, String value, Tone tone) {}
    private record Display(List<Row> rows) {}
    private static final ValueKey<Display> DISPLAY = ValueKey.of(ID + ".display", Display.class);

    private final Sighting book = new Sighting();
    private final PityCount pity = new PityCount();
    private long unsaved;
    private final Map<Integer, Name> names = new HashMap<>();
    private long sequence;
    private final Map<String, Long> senders = new HashMap<>();
    private final Map<Integer, Long> alerted = new HashMap<>();
    private final List<Mob> visible = new ArrayList<>();
    private List<Mark> drawn = List.of();
    private WorldShapes.Handle shapes;
    private String self = "";
    private Shared shared;
    private ShareText share;
    private ShareOffers.Handle offers;
    private Offer pending;
    private Subscription watch;
    private Sounds sounds;
    private InstantSource time;
    private Mobs mobs;
    private PlayerPosition player;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private Triggers triggers;
    private Alerts alerts;
    private ValuePublisher<String> state;
    private ValuePublisher<Double> distance;
    private ValuePublisher<Long> health, kills, multiplier, session, total;
    private ValuePublisher<Display> display;
    private Display last;

    @Override
    public void activate(FeatureContext context) {
        time = context.service(InstantSource.class);
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        alerts = context.service(Alerts.class);
        tracker = context.service(Trackers.class).tracker(context.featureId());
        sounds = context.service(Sounds.class);
        player = context.service(PlayerPosition.class);
        mobs = context.service(Mobs.class);
        context.own(mobs.need());
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        context.own(this::stopWatching);
        context.own(this::save);
        state = publish(context, "state", String.class);
        distance = publish(context, "distance", Double.class);
        health = publish(context, "health", Long.class);
        kills = publish(context, "kills_since", Long.class);
        multiplier = publish(context, "multiplier", Long.class);
        session = publish(context, "spawned_session", Long.class);
        total = publish(context, "spawned_total", Long.class);
        display = context.own(values.publish(DISPLAY));
        hud(context);
        share = new ShareText(settings.get(TOKEN));
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), sent ->
                triggers.fire(Id.of("vanquisher.share_sent"), Map.of("channel", sent.channel().id()))));
        load();
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored -> identified())));
        context.own(values.observe(SkyblockValues.SERVER, id -> reset()));
        // The sidebar names the new server a moment late; an old point must not be shared until then.
        context.on(ServerChanged.class, event -> reset());
        context.own(values.observe(SkyblockValues.ISLAND, id -> reset()));
        for (Setting<?> setting : List.of(TITLE, SOUND, CHAT, NEARBY_ALERT, PARTY_ALERT, OUTLINE, LABELS,
                COLOR, SHARE, TOKEN, SHARE_OTHERS, SHARE_SERVER, SHARE_CHANNEL, KILLS_SINCE, HUD)) {
            context.own(settings.onChange(setting, ignored -> {
                share = new ShareText(settings.get(TOKEN));
                pending = null;
                refresh();
            }));
        }
        context.own(context.service(TextInputs.class).add(context.featureId(), this::hint));
        context.own(triggers.listen(Id.of("world.chat_marker_added"), this::received));
        context.own(context.service(ChatPatterns.class).on(context.featureId(), VanquisherPatterns.SPAWNING, match -> {
            if (!onIsland()) return;
            book.spawnLine(feet(), time.millis());
            if (watch == null && sounds.available()) watch = sounds.watch(Set.of(WITHER));
        }));
        context.on(SoundHeard.class, sound -> {
            if (watch != null && !sound.relative() && WITHER.equals(sound.id())) {
                book.sound(sound.position(), feet(), sound.atMillis());
            }
        });
        context.on(MobsUpdated.class, this::scan);
        context.on(MobDied.class, this::death);
        context.on(KillCredited.class, kill -> credited(kill.death()));
        context.scheduler().every(20, () -> {
            if (onIsland()) update(time.millis());
        });
    }

    private <T> ValuePublisher<T> publish(FeatureContext context, String name, Class<T> type) {
        return context.own(values.publish(ValueKey.of("vanquisher." + name, type)));
    }

    private boolean onIsland() {
        return "crimson_isle".equals(values.get(SkyblockValues.ISLAND).orElse(""));
    }

    private Vec3 feet() {
        return player.feet().or(mobs::player).orElse(null);
    }

    private void stopWatching() {
        if (watch != null) watch.close();
        watch = null;
    }

    private void save() {
        tracker.setLabel("kills_since", pity.encode());
        unsaved = 0;
    }

    /** The kills before the profile line belong to this profile too. */
    private void identified() {
        long before = unsaved;
        pity.decode(tracker.label("kills_since").orElse("0"));
        for (long i = 0; i < before; i++) pity.kill();
        refresh();
    }

    private void load() {
        pity.decode(tracker.label("kills_since").orElse("0"));
        reset();
    }

    private void reset() {
        book.reset();
        stopWatching();
        names.clear();
        visible.clear();
        senders.clear();
        alerted.clear();
        shared = null;
        self = "";
        pending = null;
        refresh();
    }

    private static boolean matches(String name) {
        return VanquisherPatterns.MOB.compiled().matcher(name).matches();
    }

    private void scan(MobsUpdated read) {
        if (!onIsland()) return;
        self = read.self();
        visible.clear();
        sequence++;
        for (Mob mob : read.mobs()) {
            Name name = names.get(mob.id());
            if (name == null || !name.text.equals(mob.name())) {
                name = new Name(mob.name());
                names.put(mob.id(), name);
            }
            name.read = sequence;
            if (name.matches) visible.add(mob);
        }
        names.values().removeIf(name -> name.read != sequence);
        if (visible.isEmpty() && drawn.isEmpty() && book.empty() && shared == null) return;
        long now = time.millis();
        book.position(feet());
        book.seen(visible, now).forEach(this::change);
        update(now);
    }

    private void update(long now) {
        book.absent(feet(), now).forEach(this::change);
        if (!book.claiming()) stopWatching();
        if (shared != null && now >= shared.until) shared = null;
        alerted.values().removeIf(until -> now >= until);
        senders.values().removeIf(until -> now >= until);
        refresh();
    }

    private void death(MobDied death) {
        if (!onIsland() || book.tracked(death.id()) == null) return;
        visible.removeIf(m -> m.id() == death.id());
        book.died(death.id(), time.millis()).ifPresent(this::change);
        refresh();
    }

    /** Your own kill. A Vanquisher's name does not count towards the next one. */
    private void credited(MobDied death) {
        if (!onIsland() || matches(death.name()) || book.tracked(death.id()) != null) return;
        pity.kill();
        unsaved++;
        if (pity.kills() % 25 == 0) save();
        refresh();
    }

    private static String owner(Tracked mob) {
        return mob.owner() == Owner.YOURS ? "yours" : "nearby";
    }

    private double metres(Vec3 point) {
        Vec3 here = feet();
        return point == null || here == null ? -1 : Math.round(here.distanceTo(point) * 10) / 10.0;
    }

    private static String range(double metres) {
        return metres < 0 ? "" : Math.round(metres) + " m";
    }

    /** Offers a Vanquisher seen in the last minute. One that a party member already shared is left alone. */
    private void offer(long now) {
        var target = settings.get(SHARE) && onIsland()
                ? book.shareTarget(now, settings.get(SHARE_OTHERS)).orElse(null) : null;
        Tracked mob = target == null ? null : target.tracked();
        if (mob == null || mob.position() == null || now - mob.lastSeen() >= Sighting.SHARE_MILLIS
                || (mob.owner() == Owner.NEARBY && shared != null && shared.point != null
                        && shared.point.distanceTo(mob.position()) <= SAME_BLOCKS)) {
            offers.clear();
            return;
        }
        offers.set(new ShareOffers.Offer(owner(mob) + mob.id() + "@" + mob.firstSeen(), "Vanquisher",
                Channel.of(settings.get(SHARE_CHANNEL)).orElse(Channel.PARTY),
                ShareText.fill(mob.position(), server()), Sighting.SHARE_MILLIS, true));
    }

    private String server() {
        return settings.get(SHARE_SERVER) ? values.get(SkyblockValues.SERVER).orElse("") : "";
    }

    private void change(Sighting.Change change) {
        Tracked mob = change.tracked();
        boolean own = mob.owner() == Owner.YOURS;
        switch (change.edge()) {
            case KILLED -> {
                if (own) tracker.add("killed", 1);
                triggers.fire(Id.of("vanquisher.killed"), Map.of("owner", owner(mob), "seconds_alive", change.seconds()));
            }
            case GONE -> triggers.fire(Id.of("vanquisher.gone"),
                    Map.of("owner", owner(mob), "seconds_seen", change.seconds()));
            case SPAWNED, SPAWNED_UNSEEN -> {
                long before = pity.kills();
                if (own) {
                    tracker.add("spawned", 1);
                    pity.spawned();
                    save();
                }
                double d = metres(mob.position());
                triggers.fire(Id.of("vanquisher.spawned"), Map.of("owner", owner(mob), "distance", d,
                        "approximate", change.approximate(), "kills_since", before));
                long now = time.millis();
                if (!change.approximate()) {
                    if (alerted.getOrDefault(mob.id(), Long.MIN_VALUE) > now) return;
                    alerted.put(mob.id(), now + 30_000);
                }
                if (own) {
                    if (settings.get(TITLE)) alerts.title("Vanquisher!", 3);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
                    if (settings.get(CHAT)) {
                        offer(now);
                        if (settings.get(SHARE)) alerts.chat("Your Vanquisher spawned. "
                                + offers.key().map(key -> "Press " + key + " to share it, or type ").orElse("Type ")
                                + share.token() + " in chat" + (offers.key().isPresent() ? "." : " to share it."),
                                "Enter puts your coordinates into the message. Enter again sends it.");
                        else alerts.chat("Your Vanquisher spawned.");
                    }
                } else if (settings.get(NEARBY_ALERT)) {
                    alerts.line("Vanquisher nearby" + (d < 0 ? "" : ", " + range(d)), 3);
                    if (settings.get(SOUND)) alerts.sound(Alerts.Sound.PING);
                }
            }
        }
    }

    private void received(Map<String, Object> fields) {
        if (!onIsland() || !(fields.get("note") instanceof String note)
                || !VanquisherPatterns.NOTE.compiled().matcher(note).matches()
                || !(fields.get("sender") instanceof String sender) || sender.isBlank()
                || sender.equalsIgnoreCase(self) || !(fields.get("channel") instanceof String channel)) return;
        long now = time.millis();
        String key = sender.toLowerCase(Locale.ROOT);
        if (senders.getOrDefault(key, Long.MIN_VALUE) > now) return;
        senders.put(key, now + 30_000);
        double d = fields.get("distance") instanceof Number n ? n.doubleValue() : -1;
        Vec3 point = fields.get("x") instanceof Number x && fields.get("y") instanceof Number y
                && fields.get("z") instanceof Number z
                ? new Vec3(x.doubleValue() + 0.5, y.doubleValue(), z.doubleValue() + 0.5) : null;
        shared = new Shared(sender, d, point, now + Sighting.SHARE_MILLIS);
        triggers.fire(Id.of("vanquisher.share_received"), Map.of("sender", sender, "channel", channel, "distance", d));
        if (settings.get(PARTY_ALERT)) {
            alerts.line("Vanquisher from " + sender, 5);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
        }
        refresh();
    }

    private Optional<Hint> hint(TextInputs.Input input) {
        Offer previous = pending;
        pending = null;
        if (input.kind() != TextInputs.Kind.CHAT || !settings.get(SHARE)) return Optional.empty();
        String text = input.text();
        if (previous != null && previous.text.equals(text)) {
            triggers.fire(Id.of("vanquisher.share_filled"),
                    Map.of("owner", previous.owner, "channel", previous.channel));
            return Optional.empty();
        }
        var match = share.find(text).orElse(null);
        if (match == null || !onIsland()) return Optional.empty();
        String channel = match.channel();
        var target = book.shareTarget(time.millis(), settings.get(SHARE_OTHERS)).orElse(null);
        if (target == null) return Optional.of(new Hint("No Vanquisher seen", Tone.WARNING, Optional.empty()));
        var mob = target.tracked();
        var filled = match.apply(ShareText.fill(mob.position(), server()));
        if (filled.isEmpty()) return Optional.of(new Hint("Message too long to add the Vanquisher", Tone.WARNING, filled));
        pending = new Offer(filled.get(), owner(mob), channel);
        String description = target.approximate() ? "approx." : owner(mob);
        String label = "Vanquisher (" + description + ") " + range(metres(mob.position()))
                + " · Enter adds it · " + channel;
        return Optional.of(new Hint(label, Tone.SUCCESS, filled));
    }

    private static int color(String text) {
        if ((text.length() == 6 || text.length() == 8) && text.chars().allMatch(c -> Character.digit(c, 16) >= 0)) {
            return Integer.parseUnsignedInt(text, 16) | (text.length() == 6 ? 0xFF000000 : 0);
        }
        return 0xFFF7768E;
    }

    private static String hp(Tracked mob) {
        return mob.health().isPresent() ? ShortNumber.of(mob.health().getAsLong()) : "";
    }

    private void draw() {
        if (visible.isEmpty() && drawn.isEmpty()) return;
        var marks = new ArrayList<Mark>();
        var bodies = new ArrayList<Mob>();
        for (Mob mob : visible) {
            Tracked tracked = book.tracked(mob.id());
            if (tracked == null || mob.box().isEmpty()) continue;
            boolean own = tracked.owner() == Owner.YOURS;
            String label = settings.get(LABELS)
                    ? (own ? "Your Vanquisher" : "Vanquisher") + (hp(tracked).isBlank() ? "" : " · " + hp(tracked).strip()) : "";
            Vec3 p = mob.position();
            marks.add(new Mark(mob.id(), (long) Math.floor(p.x()), (long) Math.floor(p.y()), (long) Math.floor(p.z()),
                    own ? color(settings.get(COLOR)) : 0xFFBB9AF7, settings.get(OUTLINE), label));
            bodies.add(mob);
        }
        if (marks.equals(drawn)) return;
        drawn = marks;
        var result = new ArrayList<Shape>();
        for (int i = 0; i < marks.size(); i++) {
            Mark mark = marks.get(i);
            var box = bodies.get(i).box().orElseThrow();
            if (mark.outline) result.add(new Shape.Outline(box.grow(0.05), mark.color, false, false));
            if (!mark.label.isEmpty()) {
                Vec3 above = new Vec3(box.center().x(), box.max().y() + 1, box.center().z());
                result.add(new Shape.Label(above, mark.label, mark.color, false, false));
            }
        }
        shapes.set(result);
    }

    private void refresh() {
        draw();
        long now = time.millis();
        offer(now);
        if (!onIsland()) return;
        var target = book.shareTarget(now, true).orElse(null);
        Tracked mob = target == null ? null : target.tracked();
        state.set(mob == null ? "none" : owner(mob));
        double d = mob == null ? -1 : metres(mob.position());
        if (d < 0) distance.clear();
        else distance.set(d);
        if (mob == null || mob.health().isEmpty()) health.clear();
        else health.set(mob.health().getAsLong());
        kills.set(pity.kills());
        multiplier.set(pity.multiplier());
        long count = (long) tracker.session("spawned");
        session.set(count);
        total.set((long) tracker.total("spawned"));
        var rows = new ArrayList<Row>();
        if (settings.get(HUD)) {
            if (mob != null && mob.owner() == Owner.YOURS) {
                String prefix = target.approximate() ? "About here" : hp(mob);
                rows.add(new Row("Yours", prefix + (!prefix.isEmpty() && d >= 0 ? " · " : "") + range(d), Tone.SUCCESS));
            } else if (mob != null) {
                rows.add(new Row("Nearby", range(d), Tone.NEUTRAL));
            }
            if (shared != null && now < shared.until) {
                double current = metres(shared.point);
                rows.add(new Row("Shared by " + shared.sender, range(current < 0 ? shared.distance : current), Tone.NEUTRAL));
            }
            boolean boosted = pity.multiplier() > 1;
            // A count alone is no news: it comes with a Vanquisher, after one, or with a better chance.
            if (settings.get(KILLS_SINCE) && pity.kills() > 0 && (boosted || count > 0 || !rows.isEmpty())) {
                rows.add(new Row("Since last one", "~" + pity.kills() + " kills" + (boosted ? pity.left() == 0 ? " · next is sure"
                        : " · ×" + pity.multiplier() + ", sure in " + pity.left() : ""),
                        boosted ? Tone.SUCCESS : Tone.NEUTRAL));
            }
            if (count > 0) rows.add(new Row("Spawned this session", Long.toString(count), Tone.NEUTRAL));
        }
        var next = new Display(List.copyOf(rows));
        if (!next.equals(last)) {
            last = next;
            display.set(next);
        }
    }

    private void hud(FeatureContext context) {
        var preview = new Display(List.of(new Row("Yours", "3.2M HP · 14 m", Tone.SUCCESS),
                new Row("Since last one", "~412 kills", Tone.NEUTRAL)));
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 40).name("hud." + ID)
                .placement(new Placement(new Placement.Target.Widget(Id.of("combat.crimson_minibosses")),
                        Anchor.BOTTOM_RIGHT, Anchor.TOP_RIGHT, 0, 4, 1f))
                .content(Vanquisher::content).activity(DISPLAY).preview(DISPLAY, preview).build()));
    }

    static Element content(ValueReader values) {
        var view = values.get(DISPLAY).orElse(null);
        if (view == null || view.rows.isEmpty()) return Element.EMPTY;
        return Ui.card("Vanquisher", view.rows.stream().map(row -> Ui.row(row.name, row.value, row.tone))
                .toArray(Element[]::new));
    }
}
