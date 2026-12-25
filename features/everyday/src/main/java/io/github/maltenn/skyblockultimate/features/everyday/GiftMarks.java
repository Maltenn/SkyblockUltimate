package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Who already got a gift from you, on the game's own name plates and only while a gift is in your hand. Names come
 * from the unique gift line and from Hypixel's own green or red sign over a player, and stay with the profile.
 */
final class GiftMarks {
    static final Set<String> GIFTS = Set.of("WHITE_GIFT", "GREEN_GIFT", "RED_GIFT");
    static final int MAX = 3000;
    /** A sign must stay over the same player this many reads: in a crowd it can float over a neighbour. */
    static final int SURE_READS = 3;
    private static final String LABEL = "given_to";
    private static final int GREEN = 0x55FF55, RED = 0xFF5555;
    private static final Span DONE = new Span(" ✓", GREEN, true);
    private static final Span OPEN = new Span(" ✦", 0xFFD75E, true);
    /** Our own saved form, not game text. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    private record Sign(boolean given, int reads) {}

    private final FeatureContext context;
    private final Setting<String> mode;
    private final Settings settings;
    private final Values values;
    private final Tracker tracker;
    private final Mobs mobs;
    private final LinkedHashSet<String> given = new LinkedHashSet<>();
    /** Given while this feature runs. The game said so, which a neighbour's green sign in a crowd does not undo. */
    private final Set<String> told = new HashSet<>();
    private Map<Integer, Sign> signs = new HashMap<>();
    private String profile = "";
    private boolean holding;
    private NameTagText.Handle marks;
    private Subscription need, watch;

    GiftMarks(FeatureContext context, Setting<String> mode, Tracker tracker) {
        this.context = context;
        this.mode = mode;
        this.tracker = tracker;
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        context.own((Subscription) this::close);
        profile(values.get(SkyblockValues.PROFILE_ID));
        context.own(values.observe(SkyblockValues.PROFILE_ID, this::profile));
        held(values.get(SkyblockValues.HELD_ITEM).map(item -> item.id()).orElse(""));
        context.own(values.observe(SkyblockValues.HELD_ITEM, item -> held(item.map(i -> i.id()).orElse(""))));
        context.own(settings.onChange(mode, ignored -> sync()));
        context.on(MobsUpdated.class, event -> {
            if (watch != null) read(event);
        });
    }

    /** A warp hides the profile for a moment: only another id changes the names. */
    private void profile(Optional<String> id) {
        if (id.isEmpty() || id.get().equals(profile)) return;
        var early = profile.isEmpty() ? List.copyOf(given) : List.<String>of();
        if (!profile.isEmpty()) told.clear();
        profile = id.get();
        given.clear();
        for (String name : tracker.label(LABEL).orElse("").split(" ")) {
            if (NAME.matcher(name).matches()) add(name);
        }
        if (!early.isEmpty()) {
            early.forEach(this::add);
            save();
        }
        refresh();
    }

    void gave(String player) {
        if (!NAME.matcher(player).matches()) return;
        told.add(player);
        if (!add(player)) return;
        save();
        refresh();
    }

    private boolean add(String name) {
        boolean news = given.add(name);
        if (given.size() > MAX) given.remove(given.getFirst());
        return news;
    }

    private void save() {
        if (!profile.isEmpty()) tracker.setLabel(LABEL, String.join(" ", given));
    }

    private void held(String id) {
        boolean now = GIFTS.contains(id);
        if (now == holding) return;
        holding = now;
        sync();
    }

    private void sync() {
        if (!holding || settings.get(mode).equals("off")) {
            close();
        } else if (marks == null) {
            marks = context.service(NameTagText.class).addPlayers(context.featureId(), this::mark);
            need = mobs.need();
            watch = mobs.watchBodies(Set.of("minecraft:player"));
        } else {
            marks.refresh();
        }
    }

    private void close() {
        if (marks == null) return;
        marks.close();
        watch.close();
        need.close();
        marks = null;
        watch = null;
        need = null;
        signs.clear();
    }

    private void refresh() {
        if (marks != null) marks.refresh();
    }

    private void read(MobsUpdated event) {
        var next = new HashMap<Integer, Sign>();
        boolean changed = false;
        for (Mob mob : event.mobs()) {
            // A player with nothing but the sign overhead reads as a mob of that name, with the player's id.
            if (!GiftPatterns.SIGN.compiled().matcher(mob.name()).matches() || mob.lines().size() != 1) continue;
            int colour = mobs.tagColor(mob.id()).orElse(0);
            if (colour != GREEN && colour != RED) continue;
            var player = mobs.profile(mob.id());
            if (player.isEmpty()) continue;
            boolean done = colour == RED;
            Sign before = signs.get(mob.id());
            int reads = before != null && before.given() == done ? before.reads() + 1 : 1;
            next.put(mob.id(), new Sign(done, reads));
            if (reads == SURE_READS) {
                String name = player.get().name();
                changed |= done ? add(name) : !told.contains(name) && given.remove(name);
            }
        }
        signs = next;
        if (changed) {
            save();
            refresh();
        }
    }

    private Optional<Edit> mark(PlayerTag tag) {
        boolean done = given.contains(tag.name());
        boolean open = settings.get(mode).equals("new");
        if (done == open || open && !tradesWithYou(tag.plain())) return Optional.empty();
        Span sign = open ? OPEN : DONE;
        if (tag.spans().size() >= 16 || tag.plain().length() + sign.text().length() > 64) return Optional.empty();
        var spans = new ArrayList<>(tag.spans());
        spans.add(sign);
        return Optional.of(Edit.text(spans));
    }

    /** Ironman and Bingo players show their sign at the end of the name plate and take no gifts from other profiles. */
    private boolean tradesWithYou(String plate) {
        String own = values.get(SkyblockValues.PROFILE_MODE).orElse("");
        for (ProfileMode other : List.of(ProfileMode.IRONMAN, ProfileMode.BINGO)) {
            if (plate.stripTrailing().endsWith(other.icon) && !own.equals(other.label)) return false;
        }
        return true;
    }
}
