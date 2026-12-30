package io.github.maltenn.skyblockultimate.core.render;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.render.RenderLimits;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The {@link RenderLimits} service: merges every feature's limits into the strictest set.
 * {@code platform} reads {@link #current()} and {@link #version()} to know when to re-plan.
 */
public final class RenderLimitRegistry implements RenderLimits {
    private final ClientThread thread;
    private final Set<Entry> entries = new LinkedHashSet<>();
    private Limits merged = Limits.NONE;
    /** A rule changed since the last merge. A warp changes one per feature, and nobody reads in between. */
    private boolean changed;
    private long version;
    private Stats stats = Stats.NONE;

    private final List<WhipTrails> whipRules = new ArrayList<>();
    private WhipDust whipDust;

    @Override
    public Subscription hideWhipTrails(WhipTrails rule) {
        thread.check("RenderLimits.hideWhipTrails");
        whipRules.add(Objects.requireNonNull(rule));
        rebuildWhips();
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                whipRules.remove(rule);
                rebuildWhips();
            }
        };
    }

    private void rebuildWhips() {
        int flay = 0, whip = 0;
        for (var rule : whipRules) {
            flay = Math.max(flay, rule.flay());
            whip = Math.max(whip, rule.whip());
        }
        whipDust = flay == 0 && whip == 0 ? null : new WhipDust(flay, whip);
    }

    public WhipDust whipDust() { return whipDust; }

    private final List<Integer> frostRules = new ArrayList<>();
    private int frost = 100;
    private boolean frostAvailable;

    @Override
    public Subscription fadeFrost(int opacity) {
        thread.check("RenderLimits.fadeFrost");
        if (opacity < 0 || opacity > 100) throw new IllegalArgumentException("Frost must be 0 to 100: " + opacity);
        Integer rule = opacity;
        frostRules.add(rule);
        frost = Collections.min(frostRules);
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                frostRules.remove(rule);
                frost = frostRules.isEmpty() ? 100 : Collections.min(frostRules);
            }
        };
    }

    /** Percent of the frost on the screen to keep. */
    public int frost() { return frost; }

    @Override
    public boolean frostAvailable() { return frostAvailable; }

    public void reportFrost(boolean available) { frostAvailable = available; }

    private final List<Integer> brightRules = new ArrayList<>();
    private int bright;
    private boolean brightAvailable;

    @Override
    public Subscription fullBright(int strength) {
        thread.check("RenderLimits.fullBright");
        if (strength < 0 || strength > 100) throw new IllegalArgumentException("Light must be 0 to 100: " + strength);
        Integer rule = strength;
        brightRules.add(rule);
        bright = Collections.max(brightRules);
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                brightRules.remove(rule);
                bright = brightRules.isEmpty() ? 0 : Collections.max(brightRules);
            }
        };
    }

    /** Percent of full light that every place gets at least. */
    public int bright() { return bright; }

    @Override
    public boolean fullBrightAvailable() { return brightAvailable; }

    public void reportFullBright(boolean available) { brightAvailable = available; }

    private final List<ClearView> viewRules = new ArrayList<>();
    private ViewRules view;

    @Override
    public Subscription clearView(ClearView rule) {
        thread.check("RenderLimits.clearView");
        viewRules.add(Objects.requireNonNull(rule));
        rebuildView();
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                viewRules.remove(rule);
                rebuildView();
            }
        };
    }

    private void rebuildView() {
        view = viewRules.isEmpty() ? null : new ViewRules(viewRules);
    }

    /** Immutable snapshot for the particle hook. Each feature keeps its own distance and exceptions. */
    public static final class ViewRules {
        private final ClearView[] rules;
        private final double maxSquared;

        private ViewRules(List<ClearView> active) {
            rules = active.toArray(ClearView[]::new);
            double radius = 0;
            for (var rule : rules) radius = Math.max(radius, rule.radius());
            maxSquared = radius * radius;
        }

        public boolean inRange(double distanceSquared) {
            return distanceSquared <= maxSquared;
        }

        /** In first person, where every rule counts. */
        public boolean hides(String particle, double distanceSquared) {
            return hides(particle, distanceSquared, true);
        }

        public boolean hides(String particle, double distanceSquared, boolean firstPerson) {
            for (var rule : rules) {
                if ((firstPerson || rule.everyCamera()) && rule.hides(particle, distanceSquared)) return true;
            }
            return false;
        }
    }

    /** The rules of all features together, or null without one. */
    public ViewRules clearView() { return view; }

    private int dragonTints;

    @Override
    public Subscription hideDragonTint() {
        thread.check("RenderLimits.hideDragonTint");
        dragonTints++;
        return once(() -> dragonTints--);
    }

    private static Subscription once(Runnable end) {
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                end.run();
            }
        };
    }

    public boolean dragonTintHidden() { return dragonTints > 0; }

    private final List<Unridden> unriddenRules = new ArrayList<>();
    private List<Unridden> unridden = List.of();

    @Override
    public Subscription hideUnridden(Unridden rule) {
        thread.check("RenderLimits.hideUnridden");
        unriddenRules.add(Objects.requireNonNull(rule));
        unridden = List.copyOf(unriddenRules);
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                unriddenRules.remove(rule);
                unridden = List.copyOf(unriddenRules);
            }
        };
    }

    /** Every open rule. An entity is hidden when any of them matches. */
    public List<Unridden> unridden() { return unridden; }

    private final List<VeilEntry> veilEntries = new ArrayList<>();
    private List<Veil> veils = List.of();
    private boolean veilAvailable;

    private final class VeilEntry implements VeilHandle {
        private Veil veil = Veil.NONE;

        @Override
        public void set(Veil next) {
            thread.check("RenderLimits.veil");
            if (veil.equals(Objects.requireNonNull(next)) || !veilEntries.contains(this)) return;
            veil = next;
            rebuildVeils();
        }

        @Override
        public void close() {
            if (veilEntries.remove(this)) rebuildVeils();
        }
    }

    @Override
    public VeilHandle veil() {
        thread.check("RenderLimits.veil");
        var entry = new VeilEntry();
        veilEntries.add(entry);
        return entry;
    }

    private void rebuildVeils() {
        veils = veilEntries.stream().map(entry -> entry.veil).filter(Veil::active).toList();
    }

    /** Every veil with something in it. A new list whenever one changed. */
    public List<Veil> veils() { return veils; }

    @Override
    public boolean veilAvailable() { return veilAvailable; }

    private final List<Integer> airRules = new ArrayList<>();
    private int clearAir;
    private boolean clearAirAvailable;

    @Override
    public Subscription clearAir(int blocks) {
        thread.check("RenderLimits.clearAir");
        if (blocks <= 0) throw new IllegalArgumentException("Distance must be positive");
        airRules.add(blocks);
        clearAir = Math.max(clearAir, blocks);
        return new Subscription() {
            private boolean closed;

            @Override
            public void close() {
                if (closed) return;
                closed = true;
                airRules.remove((Integer) blocks);
                clearAir = airRules.stream().mapToInt(Integer::intValue).max().orElse(0);
            }
        };
    }

    /** Blocks the air stays clear for, 0 without a rule. */
    public int clearAir() { return clearAir; }

    @Override
    public boolean clearAirAvailable() { return clearAirAvailable; }

    public void reportView(boolean veil, boolean air) {
        thread.check("RenderLimits.reportView");
        veilAvailable = veil;
        clearAirAvailable = air;
    }

    private final Set<Object> entityFire = new HashSet<>();
    private final Set<Object> ownName = new HashSet<>();

    @Override
    public Subscription hideEntityFire() {
        thread.check("RenderLimits.hideEntityFire");
        return hold(entityFire);
    }

    @Override
    public Subscription showOwnName() {
        thread.check("RenderLimits.showOwnName");
        return hold(ownName);
    }

    private static Subscription hold(Set<Object> holders) {
        Object holder = new Object();
        holders.add(holder);
        return () -> holders.remove(holder);
    }

    /** True while a feature hides the flames on entities. */
    public boolean hidesEntityFire() { return !entityFire.isEmpty(); }

    /** True while a feature shows the player's own name. */
    public boolean showsOwnName() { return !ownName.isEmpty(); }

    private final Set<Object> unseen = new HashSet<>();
    private boolean unseenAvailable;
    private int unseenEntities;

    @Override
    public Subscription skipUnseenWork() {
        thread.check("RenderLimits.skipUnseenWork");
        Object holder = new Object();
        unseen.add(holder);
        return () -> unseen.remove(holder);
    }

    /** True while a feature asks to skip work that draws nothing. */
    public boolean skipsUnseenWork() { return !unseen.isEmpty(); }

    @Override
    public boolean unseenWorkAvailable() { return unseenAvailable; }

    @Override
    public int unseenEntities() { return unseenEntities; }

    public void reportUnseen(boolean available, int entities) {
        thread.check("RenderLimits.reportUnseen");
        unseenAvailable = available;
        unseenEntities = entities;
    }

    private boolean staleAvailable;
    private long staleHidden;
    private int staleNow;

    @Override
    public boolean staleAvailable() { return staleAvailable; }

    @Override
    public long staleHidden() { return staleHidden; }

    @Override
    public int staleNow() { return staleNow; }

    public void reportStale(boolean available, long hidden, int now) {
        thread.check("RenderLimits.reportStale");
        staleAvailable = available;
        staleHidden = hidden;
        staleNow = now;
    }

    private boolean cloudsAvailable;
    private boolean skyFogAvailable;

    @Override
    public boolean cloudsAvailable() { return cloudsAvailable; }

    @Override
    public boolean skyFogAvailable() { return skyFogAvailable; }

    public void reportSky(boolean clouds, boolean fog) {
        thread.check("RenderLimits.reportSky");
        cloudsAvailable = clouds;
        skyFogAvailable = fog;
    }

    private boolean nightVisionAvailable;
    private int nightVisionShown = -1;

    @Override
    public boolean nightVisionAvailable() { return nightVisionAvailable; }

    @Override
    public int nightVisionShown() { return nightVisionShown; }

    public void reportNightVision(boolean available, int shown) {
        thread.check("RenderLimits.reportNightVision");
        nightVisionAvailable = available;
        nightVisionShown = shown;
    }

    private boolean armorAvailable;
    private int armorPlayers;

    @Override
    public boolean armorAvailable() { return armorAvailable; }

    @Override
    public int armorPlayers() { return armorPlayers; }

    public void reportArmor(boolean available, int players) {
        thread.check("RenderLimits.reportArmor");
        armorAvailable = available;
        armorPlayers = players;
    }

    private boolean propsAvailable;
    private long propsHidden;
    private long endSceneHidden;

    @Override
    public boolean propsAvailable() { return propsAvailable; }

    @Override
    public long propsHidden() { return propsHidden; }

    @Override
    public long endSceneHidden() { return endSceneHidden; }

    public void reportProps(boolean available, long props, long scene) {
        thread.check("RenderLimits.reportProps");
        propsAvailable = available;
        propsHidden = props;
        endSceneHidden = scene;
    }

    private boolean flashAvailable;
    private boolean fireAvailable;
    private boolean lavaAvailable;
    private boolean lavaFogAvailable;
    private boolean burning;
    private boolean treeDebrisAvailable;
    private long treeDebrisHidden;
    private long axeTrailHidden;

    @Override
    public boolean treeDebrisAvailable() { return treeDebrisAvailable; }

    @Override
    public long treeDebrisHidden() { return treeDebrisHidden; }

    @Override
    public long axeTrailHidden() { return axeTrailHidden; }

    public void reportTreeDebris(boolean available, long hidden) {
        reportTreeDebris(available, hidden, axeTrailHidden);
    }

    public void reportTreeDebris(boolean available, long hidden, long trailHidden) {
        thread.check("RenderLimits.reportTreeDebris");
        axeTrailHidden = trailHidden;
        treeDebrisAvailable = available;
        treeDebrisHidden = hidden;
    }

    @Override
    public boolean lavaAvailable() { return lavaAvailable; }

    @Override
    public boolean lavaFogAvailable() { return lavaFogAvailable; }

    private boolean iconsAvailable;
    private int iconsShown;
    private int iconsHidden;

    @Override
    public boolean statusIconsAvailable() { return iconsAvailable; }

    @Override
    public int statusIconsShown() { return iconsShown; }

    @Override
    public int statusIconsHidden() { return iconsHidden; }

    public void reportStatusIcons(boolean available, int shown, int hidden) {
        thread.check("RenderLimits.reportStatusIcons");
        iconsAvailable = available;
        iconsShown = shown;
        iconsHidden = hidden;
    }

    @Override
    public boolean fireAvailable() {
        return fireAvailable;
    }

    @Override
    public boolean burning() {
        return burning;
    }

    @Override
    public boolean flashAvailable() {
        return flashAvailable;
    }

    public void report(Stats report) {
        report(report, false);
    }

    public void report(Stats report, boolean flashAvailable) {
        report(report, flashAvailable, false, false);
    }

    public void report(Stats report, boolean flashAvailable, boolean fireAvailable, boolean burning) {
        report(report, flashAvailable, fireAvailable, burning, false, false);
    }

    public void report(Stats report, boolean flashAvailable, boolean fireAvailable, boolean burning,
            boolean lavaAvailable, boolean lavaFogAvailable) {
        thread.check("RenderLimits.report");
        this.lavaAvailable = lavaAvailable;
        this.lavaFogAvailable = lavaFogAvailable;
        stats = Objects.requireNonNull(report);
        this.flashAvailable = flashAvailable;
        this.fireAvailable = fireAvailable;
        this.burning = burning;
    }

    @Override
    public Stats stats() {
        return stats;
    }

    public RenderLimitRegistry(ClientThread thread) {
        this.thread = Objects.requireNonNull(thread);
    }

    @Override
    public Handle apply(Limits limits) {
        thread.check("RenderLimits.apply");
        Entry entry = new Entry(Objects.requireNonNull(limits));
        entries.add(entry);
        changed = true;
        return entry;
    }

    /** Merges here when a rule changed. Any other thread gets what the client thread read last. */
    @Override
    public Limits current() {
        if (changed && thread.isCurrent()) remerge();
        return merged;
    }

    /** Goes up by one every time a read finds {@link #current()} changed. */
    public long version() {
        if (changed && thread.isCurrent()) remerge();
        return version;
    }

    private void remerge() {
        changed = false;
        Limits next = Limits.NONE;
        for (Entry e : entries) {
            if (!e.limits.none()) next = strictest(next, e.limits);
        }
        if (!next.equals(merged)) {
            merged = next;
            version++;
        }
    }

    /** Of each limit the stricter one; keep-lists and hidden particles are joined. */
    static Limits strictest(Limits a, Limits b) {
        List<String> keep = a.keepNames();
        if (!b.keepNames().isEmpty()) {
            keep = new ArrayList<>(keep);
            for (String name : b.keepNames()) if (!keep.contains(name)) keep.add(name);
        }
        Set<String> particles = a.hiddenParticles();
        if (!b.hiddenParticles().isEmpty()) particles = union(particles, b.hiddenParticles());
        return new Limits(a.hideDecorativeStands() || b.hideDecorativeStands(),
                min(a.nameTagDistance(), b.nameTagDistance()), min(a.maxNameTags(), b.maxNameTags()), keep,
                min(a.maxDamageNumbers(), b.maxDamageNumbers()), min(a.maxItems(), b.maxItems()),
                a.hideOtherPlayers() || b.hideOtherPlayers(), particles,
                Math.min(a.particlePercent(), b.particlePercent()), a.hideBiteMarker() || b.hideBiteMarker(),
                a.hideOtherBobbers() || b.hideOtherBobbers(), a.hideChum() || b.hideChum(),
                merge(a.fishingFocus(), b.fishingFocus()), merge(a.otherHooks(), b.otherHooks()),
                merge(a.distances(), b.distances()), merge(a.particles(), b.particles()),
                merge(a.dying(), b.dying()), merge(a.clutter(), b.clutter()), merge(a.fire(), b.fire()),
                merge(a.statusIcons(), b.statusIcons()), merge(a.lava(), b.lava()),
                merge(a.treeDebris(), b.treeDebris()), merge(a.props(), b.props()), merge(a.endScene(), b.endScene()),
                merge(a.armor(), b.armor()), merge(a.nightVision(), b.nightVision()), merge(a.stale(), b.stale()),
                new Sky(a.sky().hideClouds() || b.sky().hideClouds(),
                        Math.min(a.sky().nightVisionPercent(), b.sky().nightVisionPercent()),
                        b.sky().color() >= 0 ? b.sky().color() : a.sky().color()),
                merge(a.local(), b.local()));
    }

    private static Local merge(Local a, Local b) {
        if (a.equals(Local.NONE)) return b;
        if (b.equals(Local.NONE)) return a;
        return new Local(union(a.players(), b.players()), union(a.keepPlayers(), b.keepPlayers()),
                union(a.particles(), b.particles()), union(a.titles(), b.titles()));
    }

    private static Stale merge(Stale a, Stale b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new Stale(a.tags() || b.tags(), a.models() || b.models(), a.flashStands() || b.flashStands(),
                Math.max(a.graceTicks(), b.graceTicks()));
    }

    private static NightVision merge(NightVision a, NightVision b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        String fade = a.fade().equals("smooth") || b.fade().equals("smooth") ? "smooth"
                : a.fade().equals("hold") || b.fade().equals("hold") ? "hold" : "vanilla";
        return new NightVision(Math.min(a.strength(), b.strength()), fade, Math.max(a.fadeSeconds(), b.fadeSeconds()));
    }

    private static Armor merge(Armor a, Armor b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new Armor(a.others() || b.others(), a.self() || b.self(), a.head() || b.head(),
                a.chest() || b.chest(), a.legs() || b.legs(), a.feet() || b.feet(),
                a.heads() || b.heads(), a.keepPreviews() && b.keepPreviews(), Math.min(a.opacity(), b.opacity()));
    }

    private static <T> Set<T> union(Set<T> a, Set<T> b) {
        var both = new HashSet<>(a);
        both.addAll(b);
        return both;
    }

    private static Props merge(Props a, Props b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new Props(union(a.ids(), b.ids()), union(a.wornHeads(), b.wornHeads()),
                union(a.heldHeads(), b.heldHeads()), union(a.groundItems(), b.groundItems()),
                a.damageNumbers() || b.damageNumbers(), merge(a.displays(), b.displays()));
    }

    private static RenderLimits.ItemDisplays merge(RenderLimits.ItemDisplays a, RenderLimits.ItemDisplays b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new RenderLimits.ItemDisplays(union(a.always(), b.always()), union(a.near(), b.near()),
                Math.max(a.distance(), b.distance()));
    }

    private static EndScene merge(EndScene a, EndScene b) {
        if (a.equals(EndScene.NONE)) return b;
        if (b.equals(EndScene.NONE)) return a;
        return new EndScene(a.hide() || b.hide(), a.keepPlayers() && b.keepPlayers(),
                union(a.keepIds(), b.keepIds()), union(a.keepTypes(), b.keepTypes()));
    }

    private static TreeDebris merge(TreeDebris a, TreeDebris b) {
        if (a.equals(TreeDebris.NONE)) return b;
        if (b.equals(TreeDebris.NONE)) return a;
        var blocks = new java.util.HashSet<>(a.blocks());
        blocks.addAll(b.blocks());
        var axes = new java.util.HashSet<>(a.axes());
        axes.addAll(b.axes());
        return new TreeDebris(a.breaking() || b.breaking(), a.runes() || b.runes(), blocks,
                a.ghosts() || b.ghosts(), a.trail() || b.trail(), axes);
    }

    private static StatusIcons merge(StatusIcons a, StatusIcons b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        var hide = new HashSet<>(a.hide());
        hide.addAll(b.hide());
        var keep = new HashSet<>(a.keep());
        keep.addAll(b.keep());
        return new StatusIcons(min(a.lastingSeconds(), b.lastingSeconds()), a.keepHarmful() || b.keepHarmful(),
                hide, keep, a.inventory() || b.inventory());
    }

    private static Lava merge(Lava a, Lava b) {
        return new Lava(a.see() || b.see(), Math.min(a.opacity(), b.opacity()),
                a.tint().isEmpty() ? b.tint() : a.tint(), a.clearFog() || b.clearFog());
    }

    private static Fire merge(Fire a, Fire b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new Fire(a.hide() || b.hide(), Math.max(a.lower(), b.lower()), Math.min(a.opacity(), b.opacity()));
    }

    private static Clutter merge(Clutter a, Clutter b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        return new Clutter(a.fallingBlocks() || b.fallingBlocks(), a.lightning() || b.lightning(),
                a.skyFlash() || b.skyFlash(), a.orbs() || b.orbs());
    }

    private static Dying merge(Dying a, Dying b) {
        if (a.equals(Dying.NONE)) return b;
        if (b.equals(Dying.NONE)) return a;
        var ids = new HashSet<>(a.keepIds());
        ids.addAll(b.keepIds());
        return new Dying(a.bodies() || b.bodies(), a.tags() || b.tags(), a.players() || b.players(), ids);
    }

    private static ParticleRules merge(ParticleRules a, ParticleRules b) {
        if (!a.active()) return b;
        if (!b.active()) return a;
        var shares = new HashMap<>(a.percent());
        b.percent().forEach((id, share) -> shares.merge(id, share, Math::min));
        // Safety exception: one feature's exemption beats another's general hiding rule.
        var keep = new HashSet<>(a.neverHide());
        keep.addAll(b.neverHide());
        return new ParticleRules(shares, keep, Math.min(a.keepNear(), b.keepNear()),
                min(a.farDistance(), b.farDistance()),
                a.blockBursts().ordinal() > b.blockBursts().ordinal() ? a.blockBursts() : b.blockBursts(),
                a.hideCracks() || b.hideCracks());
    }

    private static double min(double a, double b) {
        return a == 0 || b == 0 ? Math.max(a, b) : Math.min(a, b);
    }

    private static Distances merge(Distances a, Distances b) {
        if (a.equals(Distances.NONE)) return b;
        if (b.equals(Distances.NONE)) return a;
        Set<String> players = new HashSet<>(a.keepPlayers());
        players.addAll(b.keepPlayers());
        Set<Integer> ids = new HashSet<>(a.keepIds());
        ids.addAll(b.keepIds());
        return new Distances(min(a.players(), b.players()), min(a.mobs(), b.mobs()),
                min(a.stands(), b.stands()), min(a.frames(), b.frames()), min(a.items(), b.items()), players, ids);
    }

    private static OtherHooks merge(OtherHooks a, OtherHooks b) {
        if (a.equals(OtherHooks.NONE)) return b;
        if (b.equals(OtherHooks.NONE)) return a;
        Set<String> owners = new HashSet<>(a.keepOwners());
        owners.addAll(b.keepOwners());
        Set<String> ids = new HashSet<>(a.particles());
        ids.addAll(b.particles());
        return new OtherHooks(a.watch() || b.watch(), owners, Math.max(a.particleRadius(), b.particleRadius()), ids);
    }

    private static FishingFocus merge(FishingFocus a, FishingFocus b) {
        if (a.equals(FishingFocus.NONE)) return b;
        if (b.equals(FishingFocus.NONE)) return a;
        Set<String> particles = new HashSet<>(a.particles());
        particles.addAll(b.particles());
        Set<String> sounds = new HashSet<>(a.sounds());
        sounds.addAll(b.sounds());
        double radius = a.radius() == 0 || b.radius() == 0
                ? Math.max(a.radius(), b.radius()) : Math.min(a.radius(), b.radius());
        return new FishingFocus(particles, radius, sounds, Math.max(a.soundGapMs(), b.soundGapMs()),
                a.hideOwnChum() || b.hideOwnChum());
    }

    /** The smaller limit, where 0 means none. */
    private static int min(int a, int b) {
        if (a == 0) {
            return b;
        }
        if (b == 0) {
            return a;
        }
        return Math.min(a, b);
    }

    private final class Entry implements Handle {
        private Limits limits;
        private boolean closed;

        Entry(Limits limits) {
            this.limits = limits;
        }

        @Override
        public void set(Limits next) {
            thread.check("RenderLimits.set");
            if (!closed) {
                limits = Objects.requireNonNull(next);
                changed = true;
            }
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                entries.remove(this);
                changed = true;
            }
        }
    }
}
