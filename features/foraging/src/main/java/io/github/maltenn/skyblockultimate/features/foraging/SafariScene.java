package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.command.ShareOffers;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.foraging.SafariCritter.Biome;
import java.time.InstantSource;
import java.util.*;


/**
 * The encounters around the critters: what is left to do in the biome the player is in, words over a Scrappy and the
 * Doomspiral, the Hunters' trades, and the ticket nobody has handed over yet.
 */
final class SafariScene {
    static final String DOOMSPIRAL = "minecraft:warden";
    private static final int READY = 0xFF9ECE6A, WAIT = 0xFFFFCF50, PLAIN = 0xFF9AA0AA;
    private static final Set<String> CAPSULES = Set.of("CRITTER_CAPSULE", "MASTERFUL_CRITTER_CAPSULE");
    /** The Safari Manager sends a player without a ticket out after 30 seconds (Safari Patron and the wiki). */
    private static final long REMIND_MS = 15_000, SENT_OUT_MS = 30_000;
    private static final long SHARE_MS = 120_000;

    /** Words over one critter. */
    record Note(String critter, Vec3 position, String text, int color) {}

    private final Settings settings;
    private final InstantSource clock;
    private final Alerts alerts;
    private final Mobs mobs;
    private final PlayerPosition player;
    private final ShareOffers.Handle share;
    private final SafariWalls walls;
    private final ScrappyMeals meals = new ScrappyMeals();
    private SafariEncounters encounters = new SafariEncounters();
    private SafariTrades trades = new SafariTrades();
    /** Keys of the offers the player was told they can pay. */
    private final Set<String> told = new HashSet<>();
    /** What the player carries, null until the first reading. Right after a warp it can still be the old one. */
    private InventorySnapshot carried;
    private long begun;
    private boolean ticketDone, rising;
    private Biome biome;
    private String todo, trade;
    private List<Note> notes = List.of();
    private List<Vec3> standing = List.of(), marked = List.of();

    SafariScene(FeatureContext context, Runnable redraw) {
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        alerts = context.service(Alerts.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        walls = new SafariWalls(context.service(VisibleBlocks.class));
        share = context.own(context.service(ShareOffers.class).open(context.featureId(), ignored -> { }));
        begun = clock.millis();
        var chat = context.service(ChatPatterns.class);
        class Lines {
            void on(TextPattern pattern, java.util.function.Consumer<TextMatch> heard) {
                context.own(chat.on(context.featureId(), pattern, match -> {
                    heard.accept(match);
                    redraw.run();
                }));
            }
        }
        var lines = new Lines();
        lines.on(SafariScenePatterns.CANDLE, match -> encounters.candle(match.group("sign")));
        lines.on(SafariScenePatterns.SUMMONED, ignored -> encounters.summoned(clock.millis()));
        lines.on(SafariScenePatterns.STIRS, ignored -> encounters.summoned(clock.millis()));
        lines.on(SafariScenePatterns.ENRAGED, match -> {
            if (match.group("critter").equals("Wumpa")) encounters.wumpaEnraged(clock.millis());
            else encounters.enraged(clock.millis());
        });
        lines.on(CapsulePatterns.ESCAPED, match -> {
            if (match.group("critter").strip().equals("Doomspiral")) encounters.enraged(clock.millis());
        });
        lines.on(SafariScenePatterns.DOOM_OVER, ignored -> encounters.doomOver());
        lines.on(SafariScenePatterns.WUMPA_NEAR, ignored -> encounters.wumpaNear());
        lines.on(SafariScenePatterns.WUMPA_AWAKE, ignored -> encounters.wumpaAwake());
        lines.on(SafariScenePatterns.WUMPA_OVER, ignored -> encounters.wumpaOver());
        lines.on(SafariScenePatterns.GEM, match -> encounters.gem(match.group("gem")));
        lines.on(SafariScenePatterns.CHAMBER, ignored -> encounters.chamber());
        lines.on(SafariScenePatterns.OFFER, match -> trades.named(match.group("npc"), match.group("name")));
        lines.on(SafariScenePatterns.PRICE, match -> priced(match.group("npc"), match.group("name")));
        lines.on(SafariScenePatterns.TAKEN, match -> {
            String critter = match.group("given") == null ? match.group("shard") : match.group("given");
            if (trades.taken(critter)) share.clear();
        });
        context.on(InventorySnapshot.class, this::inventory);
    }

    void reset() {
        encounters = new SafariEncounters();
        trades = new SafariTrades();
        walls.reset();
        meals.reset();
        told.clear();
        share.clear();
        ticketDone = rising = false;
        begun = clock.millis();
        todo = trade = null;
        notes = List.of();
        standing = marked = List.of();
    }

    /** What to do here now, or null. */
    String todo() { return todo; }

    /** The Hunter's offer worth showing now, or null. */
    String trade() { return trade; }

    List<Note> notes() { return notes; }

    /** By the player or by somebody of the group. */
    void caught(String name) { encounters.caught(name); }

    private Vec3 feet() { return player.feet().or(mobs::player).orElse(null); }

    /** Comes with every change of a slot: what the card needs of it is read at the next look. */
    private void inventory(InventorySnapshot snapshot) {
        carried = snapshot;
        if (trades.none() || !settings.get(SafariHelper.TRADES)) return;
        for (var offer : trades.payable(this::has)) {
            if (told.add(offer.key())) alerts.line(offer.npc() + " gives a " + offer.critter() + " Shard for your " + offer.item(), 6);
        }
    }

    /** By name, which may stand behind an icon. */
    private boolean has(String name) {
        if (carried == null) return false;
        for (var item : carried.slots().values()) {
            if (item.name().endsWith(name) && item.name().length() <= name.length() + 2) return true;
        }
        return false;
    }

    private boolean hasId(Set<String> ids) {
        if (carried == null) return false;
        for (var item : carried.slots().values()) if (ids.contains(item.id())) return true;
        return false;
    }

    private void priced(String npc, String item) {
        Vec3 here = feet();
        if (here == null) return;
        Vec3 place = mobs.nameTags().stream().filter(tag -> tag.text().contains(npc)).map(NameTag::position)
                .min(Comparator.comparingDouble(here::distanceTo)).orElse(here);
        var offer = trades.priced(npc, item, place, clock.millis());
        if (offer == null || !settings.get(SafariHelper.TRADES)) return;
        // Who has the item now stands before the Hunter and needs no reminder.
        if (has(item)) told.add(offer.key());
        String where = (biome == null ? "" : biome.display + " ") + (int) Math.floor(place.x()) + " "
                + (int) Math.floor(place.y()) + " " + (int) Math.floor(place.z());
        share.set(new ShareOffers.Offer(offer.key(), "Hunter's trade", ShareOffers.Channel.PARTY,
                npc + " (" + where + "): " + offer.text(), SHARE_MS, true));
    }

    /**
     * Looks around and at the clock.
     *
     * @param here the biome the player is in, null at the start or when unknown
     * @return whether something shown has changed
     */
    boolean look(Biome here, SafariRun run, List<Vec3> mounds) {
        biome = here;
        Vec3 feet = feet();
        long now = clock.millis();
        var before = Arrays.asList(todo, trade, notes, standing, marked);
        todo = trade = null;
        notes = List.of();
        standing = marked = List.of();
        if (here != Biome.HAUNTED) rising = false;
        if (feet != null) {
            if (here != null && settings.get(SafariHelper.ENCOUNTERS)) encounters(here, run, mounds, feet, now);
            if (here == Biome.CAVERN && settings.get(SafariHelper.SCRAPPY_FOOD) && !run.caught("Scrappy")) scrappies();
            if (settings.get(SafariHelper.TRADES)) {
                var offer = trades.shown(this::has, now);
                if (offer != null) trade = offer.text() + " · " + offer.npc().substring(offer.npc().indexOf(' ') + 1) + " "
                        + SafariCard.metres(offer.place().distanceTo(feet));
            }
        }
        return !before.equals(Arrays.asList(todo, trade, notes, standing, marked));
    }

    private void encounters(Biome here, SafariRun run, List<Vec3> mounds, Vec3 feet, long now) {
        var places = here == Biome.CAVERN && !run.caught("Snoozle") ? SafariWalls.SNOOZLE
                : here == Biome.ICY && !run.caught("Troodon") ? SafariWalls.TROODON : List.<Vec3>of();
        walls.look(places, feet);
        standing = walls.left(places);
        marked = standing.stream().filter(wall -> !walls.open(wall)).toList();
        switch (here) {
            case CAVERN -> {
                walls.mounds(mounds, feet);
                var gems = new HashSet<String>();
                for (String gem : SafariEncounters.GEMS) if (has(gem + " Gem")) gems.add(gem);
                todo = encounters.cavern(standing.size(), run.caught("Rockmite") ? 0 : walls.mounds(), gems);
            }
            case ICY -> todo = encounters.icy(standing.size(), now);
            case HAUNTED -> {
                var bodies = mobs.bodies().stream().filter(body -> body.type().equals(DOOMSPIRAL)).toList();
                if (!bodies.isEmpty()) encounters.body(bodies.getFirst().id(), now);
                todo = encounters.haunted(now);
                String text = encounters.doomspiral(now);
                if (text != null) notes = bodies.stream().map(body -> new Note("Doomspiral", over(body), text,
                        text.equals("Catch now") ? READY : WAIT)).toList();
                boolean stillRising = encounters.rising(now);
                if (rising && !stillRising && text != null) {
                    alerts.urgent("Catch the Doomspiral now", 3);
                    if (settings.get(SafariHelper.SOUND)) alerts.sound(Alerts.Sound.BELL);
                }
                rising = stillRising;
            }
            case FOREST -> { }
        }
    }

    private void scrappies() {
        var bodies = mobs.bodies().stream().filter(body -> body.type().equals(ScrappyMeals.BODY)).toList();
        if (bodies.isEmpty()) return;
        meals.look(bodies, mobs.nameTags());
        var found = new ArrayList<Note>();
        for (var body : bodies) {
            var food = meals.of(body.id());
            if (food != null) found.add(new Note("Scrappy", over(body), "Eats " + food.display,
                    hasId(Set.of(food.item)) ? READY : PLAIN));
        }
        notes = List.copyOf(found);
    }

    /** Above the name tag. */
    private static Vec3 over(BodySeen body) {
        return new Vec3(body.position().x(), body.box().max().y() + 1.2, body.position().z());
    }

    /** Walls still to break. The places are always the same, and blocks in front hide the marks. */
    void draw(Vec3 here, long range, List<Shape> marks) {
        for (var wall : marked) {
            if (here == null || wall.distanceTo(here) > range) continue;
            var box = Box.block((int) wall.x(), (int) wall.y(), (int) wall.z()).grow(.01);
            marks.add(new Shape.Outline(box, WAIT, false, false));
            marks.add(Shape.Label.over(box, biome == Biome.ICY ? "Ice wall" : "Snoozle wall", WAIT));
        }
    }

    /** Once per visit, for a player who is still at the start without capsules: those come with the ticket. */
    void ticket(boolean onTheWay) {
        if (ticketDone) return;
        long waited = clock.millis() - begun;
        if (onTheWay || waited >= SENT_OUT_MS || hasId(CAPSULES)) ticketDone = true;
        else if (waited >= REMIND_MS && carried != null) {
            ticketDone = true;
            if (!settings.get(SafariHelper.TICKET)) return;
            alerts.urgent("Give the Safari Manager your ticket, or you are sent out", 8);
            if (settings.get(SafariHelper.SOUND)) alerts.sound(Alerts.Sound.WARNING);
        }
    }
}
