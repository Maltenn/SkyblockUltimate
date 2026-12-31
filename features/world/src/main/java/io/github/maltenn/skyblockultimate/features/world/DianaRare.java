package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.ShortNumber;
import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.EntityAttacked;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.WorldShapes;
import io.github.maltenn.skyblockultimate.features.world.DamageShareBook.Estimate;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Encounter;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Outcome;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Owner;
import io.github.maltenn.skyblockultimate.features.world.RareBook.Transition;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RegisterFeature(id = "world.diana_rare", islands = {"hub"})
public final class DianaRare implements Feature {
    private static final String PREFIX = "world.diana_rare.";
    public static final Setting<Boolean> ALERT_OWN = Setting.toggle(PREFIX + "alert_own", true);
    public static final Setting<Boolean> TITLE = Setting.toggle(PREFIX + "title", true).onlyIf(ALERT_OWN);
    public static final Setting<Boolean> SOUND = Setting.toggle(PREFIX + "sound", true).onlyIf(ALERT_OWN);
    public static final Setting<Boolean> ALERT_OTHER = Setting.toggle(PREFIX + "alert_other", true);
    public static final Setting<Boolean> SOUND_OTHER = Setting.toggle(PREFIX + "sound_other", false).more().onlyIf(ALERT_OTHER);
    public static final Setting<Boolean> ALERT_END = Setting.toggle(PREFIX + "alert_end", false).more();
    public static final Setting<Boolean> OUTLINE = Setting.toggle(PREFIX + "outline", true);
    public static final Setting<String> MARK = MarkStyle.seen(PREFIX + "mark", MarkStyle.NAME);
    public static final Setting<Boolean> OTHERS = Setting.toggle(PREFIX + "others", true);
    public static final Setting<Boolean> HUD = Setting.toggle(PREFIX + "hud", true);
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 32, 8, 64);
    public static final Setting<String> EXTRA_NAMES = Setting.text(PREFIX + "extra_names", "");
    public static final Setting<String> COLOR_OWN = Setting.color(PREFIX + "color_own", "FF7AA2F7");
    public static final Setting<String> COLOR_MAYBE = Setting.color(PREFIX + "color_maybe", "FFBB9AF7");
    public static final Setting<String> COLOR_OTHER = Setting.color(PREFIX + "color_other", "FFE0AF68");

    /** The mobs that are not rare. */
    public static final Setting<String> COMMON = Setting.choice(PREFIX + "common", "off", "off", "yours", "all").more();
    public static final Setting<String> COLOR_COMMON = Setting.color(PREFIX + "color_common", "FF7DCFFF").more().onlyIfNot(COMMON, "off");

    private static final ValueKey<Boolean> RITUAL = ValueKey.of("mayor.perk.mythological_ritual.active", Boolean.class);
    static final ValueKey<String> KIND = ValueKey.of("diana.rare_kind", String.class);
    static final ValueKey<String> OWNER = ValueKey.of("diana.rare_owner", String.class);
    static final ValueKey<Long> HEALTH = ValueKey.of("diana.rare_health", Long.class);
    static final ValueKey<Long> DISTANCE = ValueKey.of("diana.rare_distance", Long.class);
    static final ValueKey<Long> OWN = ValueKey.of("diana.rare_own_session", Long.class);
    static final ValueKey<Long> KILLS = ValueKey.of("diana.rare_kills_session", Long.class);
    static final Id DUG = Id.of("diana.rare_dug");
    static final Id SEEN = Id.of("diana.rare_seen");
    static final Id DECIDED = Id.of("diana.rare_owner");
    static final Id ENDED = Id.of("diana.rare_ended");

    public static final Setting<Boolean> LOOTSHARE = Setting.toggle(PREFIX + "lootshare", true);
    public static final Setting<Boolean> LOOTSHARE_ALERT = Setting.toggle(PREFIX + "lootshare_alert", true).more().onlyIf(LOOTSHARE);
    public static final Setting<Double> LOOTSHARE_PERCENT = Setting.number(PREFIX + "lootshare_percent", 1, .1, 10).onlyIf(LOOTSHARE);
    public static final Setting<Boolean> HIDE_PLAYERS = Setting.toggle(PREFIX + "hide_players", false).more();
    public static final Setting<String> PLAYERS_LOOK = Setting.choice(PREFIX + "players_look", "hide", "hide", "fade").more().onlyIf(HIDE_PLAYERS);
    public static final Setting<Long> PLAYERS_OPACITY = Setting.wholeNumber(PREFIX + "players_opacity", 30, RenderLimits.FAINTEST, 70)
            .more().onlyIf(HIDE_PLAYERS).onlyIf(PLAYERS_LOOK, "fade");
    public static final Setting<Boolean> LOOTSHARE_PARTY = Setting.toggle(PREFIX + "lootshare_party", true).onlyIf(LOOTSHARE);
    /** SBO only knows lines with its mark, Skysoft only the line without. */
    public static final Setting<String> LOOTSHARE_REPORT = Setting.choice(PREFIX + "lootshare_report", "plain", "plain", "sbo", "off").more().onlyIf(LOOTSHARE);
    static final Setting<Boolean> FISHING = Setting.toggle("fishing.lootshare.enabled", true);
    static final ValueKey<Long> DAMAGE = ValueKey.of("diana.lootshare_damage", Long.class);
    static final ValueKey<Long> PROGRESS = ValueKey.of("diana.lootshare_progress", Long.class);
    static final ValueKey<Boolean> SECURED = ValueKey.of("diana.lootshare_secured", Boolean.class);
    static final ValueKey<Boolean> CONTESTED = ValueKey.of("diana.lootshare_contested", Boolean.class);
    static final ValueKey<PartyLoot.View> PARTY = ValueKey.of("diana.lootshare_party", PartyLoot.View.class);
    static final Id REACHED = Id.of("diana.lootshare_secured");
    static final Id RESULT = Id.of("diana.lootshare_result");
    private DianaHunter hunter;
    private final DamageShareBook shares = new DamageShareBook();
    private record Kill(String kind, Estimate estimate, long at) {}
    private PartyLoot party;
    private Subscription partyChat;
    private ShareOffers.Handle offers;
    /** The mob whose share the offer tells about. */
    private int offered;
    private ValuePublisher<PartyLoot.View> partyView;
    private final ArrayDeque<Kill> waiting = new ArrayDeque<>();
    private final ArrayDeque<Long> receipts = new ArrayDeque<>();
    private Subscription attacks;
    private ValuePublisher<Long> damage, progress;
    private ValuePublisher<Boolean> secured, contested;

    private static final Kept<RareBook.Counts> COUNTS = new Kept<>(RareBook.Counts::new);
    private final RareNames names = new RareNames();
    private final RareBook book = new RareBook(names::kind);
    private final Set<Integer> alerted = new HashSet<>();
    private final List<Mob> visible = new ArrayList<>();
    private Set<String> extras = Set.of();
    private FeatureContext context;
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition position;
    private InstantSource clock;
    private Alerts alerts;
    private Triggers triggers;
    private Subscription demand, chat, timer, widget;
    private WorldShapes.Handle shapes;
    private RoomPlayers crowd;
    private CommonMarks common;
    private record Mark(RareKind kind, Owner owner, Box box, Vec3 label, long hp, long max, int colour, Long share) {}
    private final List<Mark> marks = new ArrayList<>();
    private List<Mark> drawn = List.of();
    public static final Setting<Boolean> LOOTSHARE_RING = Setting.toggle(PREFIX + "lootshare_ring", false).more();
    /** Blocks around the mob in which a kill is shared. Source: Skysoft's Diana loot share settings. */
    private static final double SHARE_RANGE = 30;
    /** The nearest mob that is drawn, and where the ring around it stands now. */
    private Vec3 ring, drawnRing;
    private Vec3 player;
    private ValuePublisher<Long> health, distance, own, kills;
    private ValuePublisher<String> kind, owner;

    @Override
    public void activate(FeatureContext context) {
        this.context = context;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        position = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        hunter = new DianaHunter(context, this::refresh);
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.style(MARK);
        crowd = new RoomPlayers(context, HIDE_PLAYERS, PLAYERS_LOOK, PLAYERS_OPACITY);
        common = new CommonMarks(context, hunter);
        kind = context.own(values.publish(KIND));
        owner = context.own(values.publish(OWNER));
        health = context.own(values.publish(HEALTH));
        distance = context.own(values.publish(DISTANCE));
        own = context.own(values.publish(OWN));
        kills = context.own(values.publish(KILLS));
        damage = context.own(values.publish(DAMAGE));
        progress = context.own(values.publish(PROGRESS));
        secured = context.own(values.publish(SECURED));
        contested = context.own(values.publish(CONTESTED));
        party = new PartyLoot(context.service(SkyblockState.class), context.service(Party.class));
        partyView = context.own(values.publish(PARTY));
        offers = context.own(context.service(ShareOffers.class).open(context.featureId(), sent -> {}));
        context.on(PartyChanged.class, ignored -> refresh());
        context.own(settings.onChange(LOOTSHARE_REPORT, ignored -> offers.clear()));
        context.own(this::stop);
        book.count(COUNTS.open(context));
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            book.count(COUNTS.of(values));
            refresh();
        }));
        context.own(settings.onChange(FISHING, ignored -> clearResults()));
        context.own(triggers.listen(Id.of("fishing.lootshare_received"), ignored -> {
            if (attacks == null || !settings.get(FISHING)) return;
            long now = clock.millis();
            settle(now);
            if (waiting.isEmpty()) receipts.addLast(now);
            else report(waiting.removeFirst(), true);
        }));
        context.on(MobsUpdated.class, update -> {
            if (demand != null) mobs.player().ifPresent(p -> scan(update.mobs(), p));
        });
        context.on(MobDied.class, death -> {
            if (demand != null && book.get(death.id()) != null) {
                long now = clock.millis();
                // MobState has captured the final tags before posting the death.
                readDamage(now);
                act(book.died(death.id(), now), now);
                refresh();
            }
        });
        context.own(values.observe(SkyblockValues.SERVER, ignored -> {
            stop();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> { stop(); refresh(); }));
        context.own(settings.onChange(LOOTSHARE_RING, ignored -> refresh()));
        context.own(settings.onChange(HIDE_PLAYERS, ignored -> refresh()));
        context.own(values.observe(RITUAL, ignored -> refresh()));
        for (var setting : List.of(ALERT_OWN, TITLE, SOUND, ALERT_OTHER, SOUND_OTHER, ALERT_END,
                OUTLINE, MARK, OTHERS, RANGE, HUD, COMMON, COLOR_COMMON, LOOTSHARE, LOOTSHARE_PARTY, LOOTSHARE_PERCENT, COLOR_OWN, COLOR_MAYBE, COLOR_OTHER))
            context.own(settings.onChange(setting, ignored -> refresh()));
        extras = RareKind.extras(settings.get(EXTRA_NAMES));
        context.own(settings.onChange(EXTRA_NAMES, ignored -> {
            extras = RareKind.extras(settings.get(EXTRA_NAMES));
            if (demand == null) return;
            names.begin(extras);
            long now = clock.millis();
            act(book.removeExtras(names::removed, now), now);
            mobs.player().ifPresent(p -> scan(mobs.nearby(), p));
        }));
        refresh();
    }

    private boolean active() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub")
                && values.get(RITUAL).orElse(true);
    }

    private void stop() {
        if (demand == null) return;
        stopDamage();
        crowd.leave();
        common.stop();
        demand.close();
        chat.close();
        if (timer != null) timer.close();
        demand = chat = timer = null;
        long now = clock.millis();
        act(book.reset(now), now);
        names.clear();
        marks.clear();
        visible.clear();
        alerted.clear();
        if (partyChat != null) partyChat.close();
        partyChat = null;
        party.clear();
        player = null;
        updateCard(null);
        draw(List.of());
        publish(null);
    }

    private void scan(List<Mob> read, Vec3 feet) {
        player = feet;
        common.scan(read, feet, extras);
        visible.clear();
        names.begin(extras);
        names.retain(book::remembers);
        for (Mob mob : read)
            if (names.visible(mob) && (book.get(mob.id()) != null || !mobs.leftOver(mob))) visible.add(mob);
        long now = clock.millis();
        var changes = book.seen(visible, player, now);
        readDamage(now);
        if (changes.isEmpty() && visible.isEmpty() && !book.busy() && subject == null && drawn.isEmpty()) return;
        act(changes, now);
        refresh();
    }

    private void dug(RareKind type) {
        book.dug(type, position.feet().orElse(player), clock.millis());
        if (settings.get(ALERT_OWN)) {
            if (settings.get(TITLE)) alerts.asked("minecraft:golden_shovel", type.word + "!", 2.5);
            else alerts.asked(type.word + "!", 3);
            if (settings.get(SOUND)) alerts.sound(Alerts.Sound.MOB);
        }
        triggers.fire(DUG, Map.of("kind", type.value));
        refresh();
    }

    private void tick() {
        long now = clock.millis();
        if (player != null) player = position.feet().orElse(player);
        settle(now);
        act(book.tick(player, now), now);
        refresh();
    }

    private void act(List<Transition> changes, long now) {
        for (Transition change : changes) {
            Encounter e = change.encounter();
            var fields = new HashMap<String, Object>();
            fields.put("kind", e.kind().value);
            fields.put("owner", e.owner().name().toLowerCase(Locale.ROOT));
            switch (change.change()) {
                case SEEN -> {
                    party.seen(e.id(), now);
                    fields.put("distance", Math.round(e.lastPosition().distanceTo(player)));
                    e.health().ifPresent(h -> fields.put("health", h));
                    triggers.fire(SEEN, fields);
                }
                case OWNER -> {
                    if (e.owner() == Owner.OWN) {
                        shares.remove(e.id());
                        if (offered == e.id()) offers.clear();
                    }
                    triggers.fire(DECIDED, fields);
                }
                case ENDED -> {
                    party.ended(e.id(), e.outcome() == Outcome.KILLED, now);
                    if (offered == e.id()) offers.clear();
                    if (e.outcome() == Outcome.KILLED) killed(e, now);
                    shares.remove(e.id());
                    fields.put("outcome", e.outcome().name().toLowerCase(Locale.ROOT));
                    fields.put("seconds", (now - e.firstSeen()) / 1000);
                    triggers.fire(ENDED, fields);
                    if (settings.get(ALERT_END) && e.owner() != Owner.OTHER && e.outcome() != Outcome.RESET) {
                        String word = e.kind() == RareKind.INQUISITOR ? "Inquisitor" : e.kind().word;
                        alerts.asked(word + (e.outcome() == Outcome.KILLED ? " killed" : " gone"), 2);
                    }
                }
            }
        }
    }

    private Estimate estimate(Encounter e) {
        return shares.estimate(e, settings.get(LOOTSHARE_PERCENT));
    }

    private void readDamage(long now) {
        if (attacks == null || shares.idle()) return;
        for (Encounter e : shares.read(book.encounters(), mobs.nearby(), mobs.nameTags(), now,
                settings.get(LOOTSHARE_PERCENT))) {
            Estimate total = estimate(e);
            if (settings.get(LOOTSHARE_ALERT)) alerts.line("Loot share likely safe", 2);
            offer(e, now);
            triggers.fire(REACHED, Map.of("kind", e.kind().value, "damage", total.damage(), "percent", total.percent()));
        }
    }

    /** Only the player's own key sends it. The party then knows that the mob may die. */
    private void offer(Encounter e, long now) {
        String report = settings.get(LOOTSHARE_REPORT);
        if (report.equals("off")) return;
        offered = e.id();
        offers.set(new ShareOffers.Offer(e.kind().value + "@" + e.id() + "@" + now, "Loot share", ShareOffers.Channel.PARTY,
                "Loot share secured!" + (report.equals("sbo") ? " [SBO-LS]" : ""), 60_000, true));
    }

    /** The spawner always gets the loot, everybody else once enough damage is done. */
    private boolean safe() {
        for (Encounter e : book.encounters()) {
            if (e.owner() == Owner.OWN) return true;
            Estimate total = estimate(e);
            if (total != null && total.secured()) return true;
        }
        return false;
    }

    private void clearResults() {
        receipts.clear();
        waiting.clear();
    }

    private void stopDamage() {
        if (attacks != null) attacks.close();
        attacks = null;
        shares.clear();
        clearResults();
    }

    private void killed(Encounter e, long now) {
        Estimate total = estimate(e);
        if (total == null || !settings.get(FISHING)) return;
        settle(now);
        Kill kill = new Kill(e.kind().value, total, now);
        if (receipts.isEmpty()) waiting.addLast(kill);
        else {
            receipts.removeFirst();
            report(kill, true);
        }
    }

    private void settle(long now) {
        while (!receipts.isEmpty() && now - receipts.getFirst() > 5000) receipts.removeFirst();
        while (!waiting.isEmpty() && now - waiting.getFirst().at > 5000) report(waiting.removeFirst(), false);
    }

    private void report(Kill kill, boolean received) {
        if (!settings.get(FISHING)) return;
        Estimate total = kill.estimate;
        triggers.fire(RESULT, Map.of("kind", kill.kind, "damage", total.damage(), "percent", total.percent(),
                "secured", total.secured(), "contested", total.contested(), "received", received));
    }

    private void refresh() {
        if (!active()) {
            stop();
            return;
        }
        if (demand == null) {
            demand = mobs.need();
            var patterns = context.service(ChatPatterns.class);
            var dug = patterns.on(context.featureId(), RarePatterns.DUG,
                    match -> RareKind.match(match.group("name"), extras).ifPresent(this::dug));
            var cocooned = patterns.on(context.featureId(), TimePatterns.CAUGHT,
                    match -> RareKind.match(match.group("name"), extras).ifPresent(kind -> {
                        if (book.cocooned(kind, clock.millis())) refresh();
                    }));
            chat = () -> {
                dug.close();
                cocooned.close();
            };
        }
        common.start();
        if (!settings.get(LOOTSHARE_PARTY)) {
            if (partyChat != null) partyChat.close();
            partyChat = null;
        } else if (partyChat == null) {
            partyChat = context.service(ChatPatterns.class).on(context.featureId(), ChatCoordPatterns.CHANNEL, line -> {
                if (line.group("channel").equals("Party")
                        && party.chat(line.group("sender"), line.group("message"), clock.millis())) refresh();
            });
        }
        if (!settings.get(LOOTSHARE)) {
            if (attacks != null) stopDamage();
        } else if (attacks == null) {
            attacks = context.on(EntityAttacked.class, event -> shares.attacked(event.id(), event.position(),
                    event.atMillis(), book.encounters(), mobs.nearby(), mobs.nameTags()));
        }
        boolean busy = book.busy() || !waiting.isEmpty();
        if (busy && timer == null) timer = context.scheduler().every(10, this::tick);
        if (!busy && timer != null) {
            timer.close();
            timer = null;
        }
        Encounter nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (Encounter e : book.encounters()) {
            if (!shown(e) || shares.replaced(e.id())) continue;
            double blocks = e.lastPosition().distanceTo(player);
            if (blocks < best) {
                nearest = e;
                best = blocks;
            }
        }
        publish(nearest);
        updateCard(settings.get(HUD) ? subject(nearest) : null);
        crowd(nearest, best);
        if (visible.isEmpty()) {
            draw(List.of());
            return;
        }
        marks.clear();
        ring = null;
        for (Mob mob : visible) {
            Encounter e = book.get(mob.id());
            if (e == null || mob.position().distanceTo(player) > settings.get(RANGE)) continue;
            if (e.owner() == Owner.OTHER && settings.get(ALERT_OTHER) && hunter.present() && alerted.add(mob.id())) {
                alerts.urgent(e.kind().word + " nearby", 2);
                if (settings.get(SOUND_OTHER)) alerts.sound(Alerts.Sound.PING);
            }
            if (shown(e)) mark(e, mob);
            if (e == nearest) ring = mob.position();
        }
        draw(marks);
    }

    /** Players in front of the mob, so it can be seen and hit. The box moves a block at a time. */
    private void crowd(Encounter nearest, double blocks) {
        if (nearest == null || blocks > settings.get(RANGE) || !settings.get(HIDE_PLAYERS)) {
            crowd.leave();
            return;
        }
        Vec3 at = nearest.lastPosition();
        crowd.enter(Box.around(new Vec3(Math.floor(at.x()) + .5, Math.floor(at.y()) - 3, Math.floor(at.z()) + .5), 11, 9));
    }

    private boolean shown(Encounter e) {
        return e.owner() != Owner.OTHER || settings.get(OTHERS) && hunter.present();
    }

    private <T> void set(ValueKey<T> key, ValuePublisher<T> publisher, T value) {
        if (Objects.equals(values.get(key).orElse(null), value)) return;
        if (value == null) publisher.clear();
        else publisher.set(value);
    }

    private void publish(Encounter e) {
        Estimate total = estimate(e);
        set(DAMAGE, damage, total == null ? null : total.damage());
        set(PROGRESS, progress, total == null ? null : total.progress());
        set(SECURED, secured, total == null || total.progress() == null ? null : total.secured());
        set(CONTESTED, contested, total == null ? null : total.contested());
        set(PARTY, partyView, e == null || !settings.get(LOOTSHARE_PARTY) ? null : party.view(safe()).orElse(null));
        set(KIND, kind, e == null ? null : e.kind().value);
        set(OWNER, owner, e == null ? null : e.owner().name().toLowerCase(Locale.ROOT));
        set(HEALTH, health, e == null || e.health().isEmpty() ? null : e.health().getAsLong());
        set(DISTANCE, distance, e == null ? null : Math.round(e.lastPosition().distanceTo(player)));
        set(OWN, own, demand == null ? null : book.ownSpawns());
        set(KILLS, kills, demand == null ? null : book.kills());
    }

    private void draw(List<Mark> next) {
        Vec3 around = next.isEmpty() || !settings.get(LOOTSHARE_RING) ? null : ring;
        if (drawn.equals(next) && Objects.equals(around, drawnRing)) return;
        drawn = List.copyOf(next);
        drawnRing = around;
        var output = new ArrayList<Shape>();
        if (around != null) output.add(new Shape.Round(around.add(0, .1, 0), SHARE_RANGE, 0xFF9ECE6A, false));
        for (Mark mark : next) {
            if (mark.box != null)
                output.add(new Shape.Outline(mark.box.grow(.05), mark.colour, false, false));
            if (mark.label == null) continue;
            String text = mark.kind.word + switch (mark.owner) {
                case OWN -> "";
                case MAYBE -> " · maybe yours";
                case OTHER -> " · not yours";
            };
            if (mark.hp >= 0) text += " · " + hp(mark.hp, mark.max);
            if (mark.share != null && mark.share > 0)
                text += " · loot share " + (mark.share == 100 ? "likely safe" : "~" + mark.share + "%");
            output.add(new Shape.Label(mark.label, text, mark.colour, false, false));
        }
        shapes.set(List.copyOf(output));
    }

    private void mark(Encounter e, Mob mob) {
        Box box = settings.get(OUTLINE) ? mob.box().orElse(null) : null;
        boolean label = MarkStyle.named(settings.get(MARK));
        if (box == null && !label) return;
        int colour = switch (e.owner()) {
            case OWN -> colour(COLOR_OWN);
            case MAYBE -> colour(COLOR_MAYBE);
            case OTHER -> colour(COLOR_OTHER);
        };
        Vec3 feet = mob.position();
        double top = mob.box().isPresent() ? mob.box().get().max().y() : feet.y();
        Estimate total = estimate(e);
        marks.add(new Mark(e.kind(), e.owner(), box, label ? new Vec3(feet.x(), top + .6, feet.z()) : null,
                label ? e.health().orElse(-1) : -1, label ? e.maxHealth().orElse(-1) : -1, colour,
                total == null ? null : total.progress()));
    }

    private int colour(Setting<String> setting) {
        return ColorCode.of(settings.get(setting), setting);
    }

    private static String hp(long current, long max) {
        return compact(current) + (max < 0 ? "" : "/" + compact(max));
    }

    private static String compact(long number) {
        return ShortNumber.of(number);
    }

    // Only structural changes replace the widget. Health, distance and totals are reactive values.
    private record Subject(RareKind kind, Owner owner, long max, Outcome outcome) {}
    private Subject subject;

    private Subject subject(Encounter open) {
        if (open != null) return new Subject(open.kind(), open.owner(), open.maxHealth().orElse(-1), null);
        if (book.pending() != null) return new Subject(book.pending(), book.pendingOwner(), -1, null);
        for (var result : book.recent().reversed()) {
            Encounter e = result.encounter();
            if (shown(e) && clock.millis() - result.ended() < 10_000)
                return new Subject(e.kind(), e.owner(), -1, e.outcome());
        }
        return null;
    }

    private static final ValueKey<Boolean> PREVIEW = ValueKey.of("diana.rare_preview", Boolean.class);

    private void updateCard(Subject next) {
        if (Objects.equals(subject, next)) return;
        if (widget != null) widget.close();
        subject = next;
        widget = next == null ? null : context.service(Hud.class).add(HudWidget.builder("world.diana_rare")
                .name("Rare Diana mobs").takesTurns("world.diana_burrows", 40).happening(reader -> true).content(this::card)
                .preview(PREVIEW, true).preview(HEALTH, 12_400_000L).preview(DISTANCE, 8L)
                .preview(PROGRESS, 64L).preview(PARTY, new PartyLoot.View(2, 3, List.of("Bob"))).preview(OWN, 2L).preview(KILLS, 1L).build());
    }

    private Element card(ValueReader reader) {
        Subject s = reader.get(PREVIEW).orElse(false)
                ? new Subject(RareKind.INQUISITOR, Owner.OTHER, 40_000_000, null) : subject;
        Tone tone = s.owner != Owner.OWN ? Tone.ACCENT : s.outcome == Outcome.KILLED ? Tone.SUCCESS
                : s.outcome == null ? Tone.WARNING : Tone.ACCENT;
        String chip = switch (s.owner) {
            case OWN -> "Yours";
            case MAYBE -> "Maybe yours";
            case OTHER -> "Not yours";
        };
        var rows = new ArrayList<Element>();
        if (s.outcome != null) {
            rows.add(Ui.row("Result", switch (s.outcome) {
                case KILLED -> "Killed";
                case GONE -> "Gone";
                case LEFT -> "Left behind";
                case RESET -> "Reset";
            }, TimeText.plain(tone)));
        } else if (reader.get(DISTANCE).isEmpty()) {
            rows.add(Ui.hint("Waiting for mob"));
        } else {
            Long share = reader.get(PROGRESS).filter(p -> p > 0).orElse(null);
            // Your own share first while it is open, then the ones you wait for.
            if (share != null && share < 100) rows.add(Ui.row("Loot share", "~" + share + "%"));
            reader.get(PARTY).ifPresent(p -> p.rows(rows));
            if (share != null && share == 100) rows.add(Ui.row("Loot share", "Likely safe", Tone.SUCCESS));
            reader.get(HEALTH).ifPresent(h -> rows.add(Ui.row("Health", hp(h, s.max), tone)));
            rows.add(Ui.row("Distance", reader.get(DISTANCE).orElseThrow() + " m"));
        }
        rows.add(Ui.hint(reader.get(OWN).orElse(0L) + " dug up · " + reader.get(KILLS).orElse(0L) + " killed"));
        return Ui.card(Ui.header(TimeText.name(s.kind), Ui.chip(chip, tone)), rows);
    }
}
