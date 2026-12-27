package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.hud.*;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.*;

/** Year of the Pig: the way back to the player's own orb, the time left, and what the pigs gave. */
@RegisterFeature(id = "world.shiny_pigs", islands = {"hub"})
public final class ShinyPigs implements Feature {
    private static final String ID = "world.shiny_pigs";
    public static final Setting<Boolean> LINE = Setting.toggle(ID + ".line", true);
    public static final Setting<Boolean> SIDE = Setting.toggle(ID + ".side", true);
    public static final Setting<Long> WARN_AT = Setting.wholeNumber(ID + ".warn_at", 15, 0, 60);
    public static final Setting<Boolean> PET = Setting.toggle(ID + ".pet_line", true);
    public static final Setting<Boolean> STATS = Setting.toggle(ID + ".stats", false);
    public static final Setting<Long> BEFORE = Setting.wholeNumber(ID + ".pigs_before", 0, 0, 100_000);

    static final ValueKey<ShinyPigCard> CARD = ValueKey.of("world.shiny_pigs.card", ShinyPigCard.class);
    public static final ValueKey<Long> RUNNING = ValueKey.of("world.shiny_pigs_running", Long.class);
    public static final ValueKey<Long> SECONDS = ValueKey.of("world.shiny_pig_seconds", Long.class);
    public static final ValueKey<Long> PROFIT = ValueKey.of("world.shiny_pig_profit", Long.class);

    /** Coins at Piggy's shop. */
    private static final long ORB_PRICE = 5000;
    private static final String PIG = "minecraft:pig";
    private static final String NAME = "SHINY PIG";
    private static final String ITEM = "item.";
    private static final String CREST = "Blood God Crest", TALISMAN = "Potato Talisman";
    private static final int[] COLORS = {0xFFF0C541, 0xFFFF9BD2};
    private static final long PET_REST = 600_000;
    private static final long STATS_STAY = 300_000;
    private static final Kept<long[]> PET_SAID = new Kept<>(() -> new long[1]);

    private final PigRuns pigs = new PigRuns();
    private Settings settings;
    private Values values;
    private InstantSource clock;
    private Tracker tracker;
    private Prices prices;
    private Alerts alerts;
    private Triggers triggers;
    private PlayerPosition player;
    private PetHistory pets;
    private Mobs mobs;
    private SkyblockState game;
    private WorldShapes.Handle shapes;
    private GuideLines.Line ground;
    private Subscription reading, bodies;
    private ValuePublisher<ShinyPigCard> card;
    private ValuePublisher<Long> running, seconds, profit;
    private long lastLoot;
    private boolean drawn;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        tracker = context.service(Trackers.class).tracker(Id.of("shiny_pigs"));
        prices = context.service(Prices.class);
        alerts = context.service(Alerts.class);
        triggers = context.service(Triggers.class);
        player = context.service(PlayerPosition.class);
        pets = context.service(PetHistory.class);
        mobs = context.service(Mobs.class);
        game = context.service(SkyblockState.class);
        card = context.own(values.publish(CARD));
        running = context.own(values.publish(RUNNING));
        seconds = context.own(values.publish(SECONDS));
        profit = context.own(values.publish(PROFIT));
        shapes = context.own(context.service(WorldShapes.class).add(List.of()));
        shapes.category(MarkerLook.HELPERS);
        shapes.living(); // The pig is marked too.
        ground = context.own(context.service(GuideLines.class).join(context.featureId(), GuideLines.Rank.TIMED, this::draw));
        PET_SAID.open(context);
        context.own((Subscription) this::rest);
        context.own(context.service(Hud.class).add(HudWidget.builder(ID).takesTurns("combat.area_bosses", 25)
                .name("Shiny Pigs").happening(r -> r.get(CARD).isPresent())
                .content(r -> r.get(CARD).map(c -> c.render(r.get(HudWidget.EXPANDED).orElse(false))).orElse(Element.EMPTY))
                .preview(CARD, ShinyPigCard.preview()).build()));
        restart();
        for (var key : List.of(SkyblockValues.ISLAND, SkyblockValues.SERVER)) {
            context.own(values.observe(key, ignored -> restart()));
        }
        // The id comes seconds after a warp: a pig begun before it stays. A profile switch takes the old id away first.
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            if (id.isEmpty()) restart();
            else {
                life();
                changed();
            }
        }));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> {
            item.filter(ShinyPigs::orb).ifPresent(orb -> pigs.held(orb.count()));
            look();
        }));
        context.on(EntityUsed.class, this::click);
        context.on(MobsUpdated.class, ignored -> update());
        context.on(PetReading.class, pet -> {
            if (!pet.dismissed() && pig(pet.name())) own();
        });
        context.on(MenuChanged.class, event -> event.menu().filter(menu -> menu.type().equals("pets")).ifPresent(menu -> {
            var label = game.compiled(PetPatterns.LABEL);
            if (menu.items().stream().map(item -> label.matcher(item.name())).anyMatch(m -> m.matches() && pig(m.group("name")))) own();
        }));
        context.scheduler().every(10, () -> {
            if (reading != null || values.get(CARD).isPresent()) publish();
        });
        context.own(tracker.onReset(this::publish));
        for (var setting : List.of(LINE, SIDE, STATS)) context.own(settings.onChange(setting, ignored -> {
            draw();
            publish();
        }));
        listen(context);
    }

    private void listen(FeatureContext context) {
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), ShinyPigPatterns.CHARGED, m -> {
            if (!hub()) return;
            pigs.charged();
            triggers.fire(Id.of("world.shiny_pig_charged"), Map.of());
            changed();
        }));
        context.own(chat.on(context.featureId(), ShinyPigPatterns.LOOTED, m -> {
            if (hub()) looted(PigLoot.read(m.group("loot")));
        }));
        context.own(chat.on(context.featureId(), ShinyPigPatterns.EXPIRED, m -> {
            if (!hub()) return;
            pigs.expired(clock.millis()).ifPresent(life -> {
                pigs.life = life;
                tracker.setLabel("life", Long.toString(life));
            });
            triggers.fire(Id.of("world.shiny_pig_expired"), Map.of());
            changed();
        }));
    }

    private static boolean orb(SkyblockItem item) {
        return item.id().equals(PigRuns.ORB);
    }

    private static boolean pig(String pet) {
        return pet.equals("Pig");
    }

    private boolean hub() {
        return Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("hub");
    }

    private void own() {
        if (Profiles.key(values).isPresent() && tracker.label("pig_pet").isEmpty()) tracker.setLabel("pig_pet", "1");
    }

    private void restart() {
        pigs.clear();
        life();
        lastLoot = 0;
        changed();
    }

    private void life() {
        pigs.life = tracker.label("life").flatMap(SavedNumbers::whole).filter(PigRuns::plausible).orElse(PigRuns.LIFE);
    }

    private void changed() {
        look();
        draw();
        publish();
    }

    /** Mobs are read only with an orb or the rod in hand, and while a pig runs. */
    private void look() {
        boolean wanted = hub() && (pigs.busy() || values.get(SkyblockValues.HELD_ITEM)
                .filter(item -> orb(item) || item.id().equals("SHINY_ROD")).isPresent());
        if (!wanted) rest();
        else if (reading == null) {
            reading = mobs.need();
            bodies = mobs.watchBodies(Set.of(PIG));
        }
    }

    private void rest() {
        if (reading == null) return;
        reading.close();
        bodies.close();
        reading = bodies = null;
    }

    private void click(EntityUsed used) {
        var item = values.get(SkyblockValues.HELD_ITEM).filter(ShinyPigs::orb);
        if (item.isEmpty() || !hub()) return;
        // The click can land on the name instead of the body.
        mobs.nearby().stream().filter(mob -> mob.name().equalsIgnoreCase(NAME))
                .filter(mob -> mob.id() == used.id() || mob.position().distanceTo(used.position()) <= 3)
                .min(Comparator.comparingDouble(mob -> mob.id() == used.id() ? -1 : mob.position().distanceTo(used.position())))
                .ifPresent(mob -> pigs.click(mob.id(), mob.position(), clock.millis(), item.get().count(), mobs.heads()));
    }

    private void update() {
        if (!pigs.busy()) return;
        long now = clock.millis();
        var seen = new HashMap<Integer, Vec3>();
        for (var body : mobs.bodies()) if (body.type().equals(PIG)) seen.put(body.id(), body.position());
        for (var mob : mobs.nearby()) if (mob.name().equalsIgnoreCase(NAME)) seen.putIfAbsent(mob.id(), mob.position());
        int before = pigs.runs.size();
        var begun = pigs.update(now, mobs.heads(), seen);
        for (var ignored : begun) {
            tracker.add("orbs", 1);
            triggers.fire(Id.of("world.shiny_pig_started"), Map.of());
            pet(now);
        }
        for (var run : pigs.runs) {
            long left = (pigs.left(run, now) + 999) / 1000;
            if (run.charged || run.warned || left == 0 || left > settings.get(WARN_AT)) continue;
            run.warned = true;
            alerts.urgent("Shiny Pig: " + left + "s left", 3);
        }
        draw();
        if (!begun.isEmpty() || before != pigs.runs.size()) publish();
        if (!pigs.busy()) look();
    }

    /** Only for who has a Pig, and only when we know that another pet or none is out. */
    private void pet(long now) {
        if (!settings.get(PET) || tracker.label("pig_pet").isEmpty()) return;
        var out = Profiles.key(values).flatMap(pets::last);
        if (out.isEmpty() || !out.get().dismissed() && (out.get().name().isBlank() || pig(out.get().name()))) return;
        long[] said = PET_SAID.of(values);
        if (said[0] != 0 && now - said[0] < PET_REST) return;
        said[0] = now;
        alerts.line("Your Pig pet is not out", 3);
    }

    private void looted(PigLoot loot) {
        // An orb from before we watched has to be paid for as well.
        if (!pigs.looted(player.feet().orElse(null))) tracker.add("orbs", 1);
        tracker.add("pigs", 1);
        if (loot.coins() > 0) tracker.add("coins", loot.coins());
        if (loot.xp() > 0) tracker.add("xp", loot.xp());
        double worth = loot.coins();
        for (var item : loot.items().entrySet()) {
            tracker.add(ITEM + item.getKey(), item.getValue());
            worth += PigLoot.worth(item.getKey(), prices).orElse(0) * item.getValue();
        }
        lastLoot = clock.millis();
        triggers.fire(Id.of("world.shiny_pig_looted"), Map.of("coins", loot.coins(), "xp", loot.xp(),
                "items", String.join(", ", loot.items().keySet()), "value", Math.round(worth)));
        changed();
    }

    private long earned() {
        double sum = tracker.session("coins") - tracker.session("orbs") * ORB_PRICE;
        for (String counter : tracker.sessionCounters()) {
            if (counter.startsWith(ITEM)) sum += tracker.session(counter)
                    * PigLoot.worth(counter.substring(ITEM.length()), prices).orElse(0);
        }
        return Math.round(sum);
    }

    private void draw() {
        if (ground == null) return;
        if (pigs.runs.isEmpty()) {
            ground.rest();
            if (drawn) shapes.set(List.of());
            drawn = false;
            return;
        }
        long now = clock.millis();
        boolean way = settings.get(LINE) && pigs.runs.stream().anyMatch(run -> !run.charged && run.position != null);
        boolean leads = false;
        if (way) leads = ground.lead(true);
        else ground.rest();
        var next = new ArrayList<Shape>();
        for (var run : pigs.runs) {
            int color = COLORS[run.slot];
            long left = (pigs.left(run, now) + 999) / 1000;
            // The orb is the player's own and stays where they put it.
            next.add(new Shape.Label(run.orb.add(0, 1, 0), run.charged ? "Loot"
                    : left > 0 ? "Orb " + ShinyPigCard.clock(left) : "Orb", color, true, true));
            if (run.charged) {
                next.add(new Shape.Beam(run.orb, color));
                continue;
            }
            if (run.position == null) continue;
            next.add(new Shape.Outline(Box.around(run.position, .9, .9), color, false, false));
            if (leads) way(run, color, next);
        }
        drawn = true;
        shapes.set(next);
    }

    /** From the pig to the orb, and faintly on to the side to hit it from. */
    private void way(PigRuns.Run run, int color, List<Shape> next) {
        Vec3 pig = run.position.add(0, .45, 0);
        next.add(new Shape.Line(pig, run.orb, color, false));
        double x = pig.x() - run.orb.x(), z = pig.z() - run.orb.z(), far = Math.hypot(x, z);
        if (settings.get(SIDE) && far > 1) {
            next.add(new Shape.Line(pig, pig.add(x / far * 2.5, 0, z / far * 2.5), color & 0xFFFFFF | 0x66000000, false));
        }
    }

    private void publish() {
        long now = clock.millis();
        boolean recent = settings.get(STATS) && lastLoot > 0 && now - lastLoot < STATS_STAY;
        long sum = earned();
        if (tracker.session("orbs") > 0 && hub()) profit.set(sum);
        else profit.clear();
        if (!hub() || pigs.runs.isEmpty() && !recent) {
            card.clear();
            running.clear();
            seconds.clear();
            return;
        }
        var lines = new ArrayList<ShinyPigCard.Line>();
        long soonest = Long.MAX_VALUE;
        for (var run : pigs.runs) {
            long left = (pigs.left(run, now) + 999) / 1000;
            if (!run.charged) soonest = Math.min(soonest, left);
            lines.add(new ShinyPigCard.Line(run.slot, run.charged, left, run.position == null ? -1
                    : Math.round(run.position.distanceTo(run.orb)), left <= settings.get(WARN_AT)));
        }
        lines.sort(Comparator.comparingInt(ShinyPigCard.Line::slot));
        if (lines.isEmpty()) running.clear();
        else running.set((long) lines.size());
        if (soonest == Long.MAX_VALUE) seconds.clear();
        else seconds.set(soonest);
        long done = settings.get(BEFORE) + Math.round(tracker.total("pigs"));
        boolean crest = tracker.total(ITEM + CREST) == 0 && done < 1000;
        boolean talisman = tracker.total(ITEM + TALISMAN) == 0 && done < 2000;
        var next = new ShinyPigCard(lines, sum, done, Math.round(tracker.session("pigs")),
                crest ? 1000 - done : talisman ? 2000 - done : 0, crest ? "Crest" : "Talisman",
                settings.get(STATS), prices.valuation() == Valuation.NPC);
        if (!next.equals(values.get(CARD).orElse(null))) card.set(next);
    }
}
