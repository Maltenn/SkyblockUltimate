package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Clear;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits.Veil;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyInfo;
import io.github.maltenn.skyblockultimate.api.skyblock.PartyMember;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A clear view of your own slayer boss: what stands between you and it is drawn see-through, or not at all, while
 * it lives. Only bodies known to be somebody else's fight fade. Everything unclear stays as it is.
 */
@RegisterFeature(id = "combat.slayer_focus", islands = {"hub", "spiders_den", "combat_1", "crimson_isle",
        "the_park", "foraging_1", "the_end", "combat_3", "the_rift", "rift"}, enabledByDefault = false)
public final class SlayerFocus implements Feature {
    private static final String PREFIX = "combat.slayer_focus.";
    public static final Setting<String> LOOK = Setting.choice(PREFIX + "look", "fade", "fade", "hide");
    public static final Setting<Long> OPACITY = Setting.wholeNumber(PREFIX + "opacity", 30, RenderLimits.FAINTEST, 70);
    public static final Setting<Long> DISTANCE = Setting.wholeNumber(PREFIX + "distance", 6, 2, 16);
    public static final Setting<Boolean> MOBS = Setting.toggle(PREFIX + "mobs", true);
    public static final Setting<Boolean> PLAYERS = Setting.toggle(PREFIX + "players", true);
    public static final Setting<Boolean> FIREBALLS = Setting.toggle(PREFIX + "fireballs", true);

    private static final Set<String> FIREBALL_TYPES = Set.of("minecraft:fireball", "minecraft:small_fireball");
    private static final double FIREBALL_RADIUS = 10;
    private static final long HIT_MILLIS = 5000;
    /** Wait this long for the party before other players fade. */
    private static final long PARTY_MILLIS = 2000;

    private Settings settings;
    private Mobs mobs;
    private PlayerPosition player;
    private InstantSource clock;
    private Party party;
    private MobLines lines;
    private RenderLimits.VeilHandle veil;
    private RenderLimits render;
    private NameTagText.Handle tags;
    private Subscription bodies;
    private Set<String> members = Set.of();
    /** The last read before the fight, and the ids in it once the fight is on. */
    private List<Mob> calm = List.of();
    private Set<Integer> before = Set.of();
    private Map<Integer, String> hidden = Map.of();
    private Veil shown = Veil.NONE;
    private final Map<String, Boolean> kept = new java.util.HashMap<>();
    private String keptFor = "";
    private boolean fighting, demonlord, partyKnown;
    private long asked, hitAt;
    private int hit;
    private String self = "";

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        clock = context.service(InstantSource.class);
        party = context.service(Party.class);
        render = context.service(RenderLimits.class);
        lines = new MobLines(context.service(Trackers.class).tracker(Id.of("slayer_mobs"))::label);
        members = Set.of();
        before = Set.of();
        calm = List.of();
        hidden = Map.of();
        shown = Veil.NONE;
        fighting = demonlord = partyKnown = false;
        hit = -1;
        bodies = null;
        context.own(mobs.need());
        veil = context.own(render.veil());
        tags = context.own(context.service(NameTagText.class).add(context.featureId(), tag -> MobTags.hide(hidden, tag)));
        context.own((Subscription) this::releaseBodies);
        context.service(SkyblockState.class).party().ifPresent(this::roster);
        context.on(PartyChanged.class, event -> roster(event.party()));
        context.on(EntityAttacked.class, event -> {
            long now = clock.millis();
            // Many clicks on one mob are one piece of news.
            boolean news = event.id() != hit || now - hitAt > HIT_MILLIS;
            hit = event.id();
            hitAt = now;
            if (fighting && news) update();
        });
        context.on(MobsUpdated.class, event -> {
            if (!event.self().isBlank()) self = event.self();
            update();
        });
        for (Setting<?> setting : List.of(LOOK, OPACITY, DISTANCE, MOBS, PLAYERS, FIREBALLS)) {
            context.own(settings.onChange(setting, ignored -> update()));
        }
        update();
    }

    private void roster(PartyInfo info) {
        partyKnown = true;
        var next = new HashSet<String>();
        for (PartyMember member : info.others()) next.add(member.uuid());
        members = next;
    }

    private void update() {
        var near = mobs.nearby();
        var feet = mobs.player().orElse(null);
        boolean fight = feet != null && mobs.ownBoss().isPresent();
        if (fight != fighting) {
            fighting = fight;
            demonlord = false;
            if (fight) begin();
            else releaseBodies();
        }
        if (!fight) {
            calm = near;
            show(Veil.NONE, Map.of());
            return;
        }
        if (settings.get(PLAYERS)) {
            if (bodies == null) bodies = mobs.watchBodies(Set.of("minecraft:player"));
        } else {
            releaseBodies();
        }
        var targets = new ArrayList<Vec3>();
        SlayerLevels line = null;
        for (Mob mob : near) {
            if (!mob.boss() || !mob.ownedByPlayer()) continue;
            targets.add(middle(mob));
            var its = SlayerLevels.fromBoss(mob.name());
            if (its != null) line = its;
        }
        // The Demonlord's two demons carry names of their own.
        if (line != null) demonlord = line == SlayerLevels.BLAZE;
        var eye = feet.add(0, 1, 0);
        var ids = new HashSet<Integer>();
        if (settings.get(MOBS)) mobs(near, eye, targets, line, ids);
        var gone = "hide".equals(settings.get(LOOK));
        // With the body gone its name would be left floating.
        Map<Integer, String> names = gone && render.veilAvailable()
                ? MobTags.of(near, mobs.nameTags(), mob -> ids.contains(mob.id())) : Map.of();
        if (settings.get(PLAYERS)) players(eye, targets, ids);
        Set<Clear> clear = new HashSet<>();
        if (demonlord && settings.get(FIREBALLS)) {
            for (Vec3 target : targets) clear.add(new Clear(FIREBALL_TYPES, target, FIREBALL_RADIUS));
        }
        int opacity = gone ? 0 : settings.get(OPACITY).intValue();
        // Most reads change nothing: no new rule then.
        if (!ids.equals(shown.bodies()) || opacity != shown.opacity() || !clear.equals(shown.clear())) {
            shown = new Veil(ids, opacity, clear);
        }
        show(shown, names);
    }

    /** Whose party it is has been answered, or cannot be asked, or the wait is over. */
    private boolean partyRead() {
        return partyKnown || !party.available() || clock.millis() - asked >= PARTY_MILLIS;
    }

    private void begin() {
        asked = clock.millis();
        var ids = new HashSet<Integer>();
        for (Mob mob : calm) ids.add(mob.id());
        before = ids;
        calm = List.of();
        if (party.available()) party.refresh();
    }

    private void show(Veil next, Map<Integer, String> names) {
        veil.set(next.active() ? next : Veil.NONE);
        if (names.equals(hidden)) return;
        hidden = names;
        tags.refresh();
    }

    private void mobs(List<Mob> near, Vec3 eye, List<Vec3> targets, SlayerLevels line, Set<Integer> ids) {
        int aimed = MobTags.aimed(player, near);
        boolean fresh = clock.millis() - hitAt <= HIT_MILLIS;
        for (Mob mob : near) {
            if (mob.box().isEmpty() || mob.id() == aimed || fresh && mob.id() == hit) continue;
            // The place first: it rules out most of a crowd without reading a name.
            if (between(mob.box().get().center(), eye, targets) && theirs(mob, line)) ids.add(mob.id());
        }
    }

    private boolean theirs(Mob mob, SlayerLevels line) {
        if (mob.ownedByPlayer()) return false;
        if (mob.boss()) {
            return SlayerLevels.fromBoss(mob.name()) != null && partyRead()
                    && mob.spawnedBy().filter(owner -> !inParty(owner)).isPresent();
        }
        if (mob.level().isEmpty() || kept(mob.name())) return false;
        // The Broodfather's hatchlings have to be killed. Their name is not known, so there only known mobs fade.
        return line != SlayerLevels.SPIDER || before.contains(mob.id()) || !lines.lines(mob.name()).isEmpty();
    }

    /** Minibosses, what a boss calls to its side, and your summons, which carry your name. A crowd has few names: each is read once. */
    private boolean kept(String name) {
        if (!self.equals(keptFor) || kept.size() > 256) {
            kept.clear();
            keptFor = self;
        }
        Boolean known = kept.get(name);
        if (known == null) {
            known = SlayerMinibosses.NAMES.contains(name) || SvenPups.PUP.compiled().matcher(name).find()
                    || SlayerCleanupPatterns.CHIEF.compiled().matcher(name).find()
                    || SlayerCleanupPatterns.DEMON.compiled().matcher(name).find()
                    || !self.isEmpty() && name.toLowerCase(Locale.ROOT).contains(self.toLowerCase(Locale.ROOT));
            kept.put(name, known);
        }
        return known;
    }

    private boolean inParty(String name) {
        for (String uuid : members) if (party.name(uuid).filter(name::equalsIgnoreCase).isPresent()) return true;
        return false;
    }

    private void players(Vec3 eye, List<Vec3> targets, Set<Integer> ids) {
        if (!partyRead()) return;
        for (BodySeen body : mobs.bodies()) {
            if (!body.type().equals("minecraft:player") || !body.variant().equals("real")) continue;
            var profile = mobs.profile(body.id()).orElse(null);
            if (profile != null && !members.contains(profile.uuid())
                    && between(body.box().center(), eye, targets)) ids.add(body.id());
        }
    }

    private boolean between(Vec3 point, Vec3 eye, List<Vec3> targets) {
        long reach = settings.get(DISTANCE);
        for (Vec3 target : targets) if (MobTags.toLine(point, eye, target) <= reach) return true;
        return false;
    }

    private static Vec3 middle(Mob mob) {
        return mob.box().map(Box::center).orElse(mob.position().add(0, 1, 0));
    }

    private void releaseBodies() {
        if (bodies != null) bodies.close();
        bodies = null;
    }
}
