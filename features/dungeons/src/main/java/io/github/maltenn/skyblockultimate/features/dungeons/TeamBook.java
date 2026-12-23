package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.features.dungeons.LeapRoster.Member;
import io.github.maltenn.skyblockultimate.features.dungeons.TeamSidebar.Row;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

/** Run history survives partial snapshots. Only names in the latest tab or sidebar are displayed. */
final class TeamBook {
    static final int MIN_SAMPLES = 3;
    static final int HYSTERESIS = 10;
    static final long OFFLINE_MILLIS = 5_000;
    /** How long the tab and sidebar may still show a teammate alive after the death line. */
    static final long LAG_MILLIS = 3_000;
    private static final List<DungeonClass> ORDER = LeapRoster.order(LeapRoster.DEFAULT_ORDER);

    enum State { ALIVE, LOW, DEAD, OFFLINE, UNKNOWN }
    enum Sort { CLASS, HEALTH, TAB }

    record Mate(String name, Optional<DungeonClass> cls, OptionalInt level, boolean self, State state,
                OptionalLong health, OptionalLong peak, OptionalInt percent, OptionalLong deadSince,
                int deaths, int revives, Optional<String> ult, OptionalInt reviveStones) {
        boolean living() {
            return state == State.ALIVE || state == State.LOW;
        }

        String classId() {
            return cls.map(c -> c.id).orElse("unknown");
        }
    }

    sealed interface Change {
        Mate mate();
    }
    record Low(Mate mate) implements Change {}
    record Recovered(Mate mate) implements Change {}
    record Died(Mate mate) implements Change {}
    record Revived(Mate mate, Optional<String> by, long deadSeconds) implements Change {}

    private final Map<String, Player> history = new HashMap<>();
    private final Map<String, Player> active = new LinkedHashMap<>();
    private final Map<String, Member> tab = new LinkedHashMap<>();
    private final Map<String, Row> side = new LinkedHashMap<>();
    private Player me;
    private OptionalLong health = OptionalLong.empty();
    private OptionalLong max = OptionalLong.empty();
    private int size;
    private int threshold = 35;
    private long cooldown = 8000;
    private boolean seenHealth;

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    void reset() {
        history.clear();
        active.clear();
        tab.clear();
        side.clear();
        me = null;
        size = 0;
        seenHealth = false;
        self(OptionalLong.empty(), OptionalLong.empty());
    }

    List<Change> configure(int percent, long seconds, long now) {
        threshold = percent;
        cooldown = seconds * 1000;
        var changes = new ArrayList<Change>();
        for (var p : active.values()) p.checkLow(now, changes);
        return changes;
    }

    List<Change> tab(List<Member> members, long now) {
        return tab(members, members.size(), List.of(), now);
    }

    List<Change> tab(List<Member> members, int partySize, List<String> lines, long now) {
        size = partySize;
        tab.clear();
        for (var member : members) tab.put(key(member.name()), member);
        merge(now);
        var changes = new ArrayList<Change>();
        for (var member : members) {
            var p = active.get(key(member.name()));
            p.name = member.name();
            if (member.cls().isPresent()) p.cls = member.cls();
            if (member.level().isPresent()) p.level = member.level();
            // Already a ghost when we (re)joined: that is no news.
            if (member.dead() && !p.tabDead) p.die(now, false, p.seen ? changes : new ArrayList<>());
            p.seen = true;
            // A class still present in a lagging tab must not undo a sidebar ghost.
            if (!member.dead() && member.cls().isPresent() && (p.tabDead || !p.sideDead) && !p.lagging(now)) {
                p.revive(now, Optional.empty(), changes);
            }
            p.tabDead = member.dead();
        }
        extras(lines);
        return changes;
    }

    private void extras(List<String> lines) {
        active.values().forEach(p -> {
            p.ult = Optional.empty();
            p.stones = OptionalInt.empty();
        });
        Player owner = null;
        var member = LeapPatterns.TEAMMATE.compiled().matcher("");
        var ults = new LineMatcher(TeamPatterns.ULT);
        var revives = new LineMatcher(TeamPatterns.STONES);
        for (String line : lines) {
            if (member.reset(line).matches()) {
                owner = member.group("role").equals("EMPTY") ? null : active.get(key(member.group("name")));
            } else if (owner != null) {
                var ult = ults.of(line);
                var stones = revives.of(line);
                if (ult != null && owner.ult.isEmpty()) owner.ult = Optional.of(ult.group("value"));
                else if (stones != null && owner.stones.isEmpty()) {
                    owner.stones = OptionalInt.of(Integer.parseInt(stones.group("count")));
                } else owner = null;
            }
        }
    }

    List<Change> sidebar(List<Row> rows, long now) {
        side.clear();
        for (var row : rows) side.put(key(row.name()), row);
        merge(now);
        var changes = new ArrayList<Change>();
        side.forEach((id, row) -> {
            var p = active.get(id);
            var member = tab.get(id);
            if (member == null || member.cls().isEmpty()) p.cls = row.cls();
            if (row.level().isPresent() && (member == null || member.level().isEmpty())) p.level = row.level();
            if (row.dead() && !p.sideDead) p.die(now, false, p.seen ? changes : new ArrayList<>());
            p.seen = true;
            p.sideDead = row.dead();
            if (row.health().isPresent()) {
                seenHealth = true;
                if (!p.lagging(now)) p.revive(now, Optional.empty(), changes);
                p.current = row.health();
                p.peak = Math.max(p.peak, p.current.orElseThrow());
                p.samples++;
                p.checkLow(now, changes);
            } else if (!row.dead()) {
                p.current = OptionalLong.empty();
            }
        });
        return changes;
    }

    private void merge(long now) {
        active.clear();
        tab.forEach((id, member) -> active.put(id, history.computeIfAbsent(id, k -> new Player(member.name()))));
        side.forEach((id, row) -> active.putIfAbsent(id, history.computeIfAbsent(id, k -> new Player(row.name()))));
        if (me != null && (!tab.containsKey(key(me.name)) || side.containsKey(key(me.name)))) {
            me.low = false;
            me = null;
        }
        if (size > 0 && tab.size() == size && side.size() == size - 1 && tab.keySet().containsAll(side.keySet())) {
            for (var id : tab.keySet()) if (!side.containsKey(id)) me = active.get(id);
        }
        if (me != null) me.checkSelf();
        active.forEach((id, p) -> {
            if (p == me || side.isEmpty() || side.containsKey(id)) {
                p.missingSince = -1;
                p.offline = false;
            } else if (p.missingSince < 0) p.missingSince = now;
        });
        tick(now);
    }

    void tick(long now) {
        for (var p : active.values()) {
            if (p.missingSince >= 0 && now - p.missingSince > OFFLINE_MILLIS) p.offline = true;
        }
    }

    boolean pending() {
        for (var p : active.values()) {
            if (p.dead >= 0 || p.missingSince >= 0 && !p.offline) return true;
        }
        return false;
    }

    void self(OptionalLong health, OptionalLong max) {
        this.health = health;
        this.max = max;
        if (me != null) me.checkSelf();
    }

    private Player player(String name) {
        return name.equalsIgnoreCase("You") ? me : active.get(key(name));
    }

    List<Change> died(String name, long now) {
        var changes = new ArrayList<Change>();
        var p = player(name);
        if (p != null) p.die(now, true, changes);
        return changes;
    }

    List<Change> revived(String name, Optional<String> by, long now) {
        var changes = new ArrayList<Change>();
        var p = player(name);
        if (p != null) p.revive(now, by, changes);
        return changes;
    }

    List<Mate> mates(Sort sort) {
        var mates = new ArrayList<Mate>();
        for (var p : active.values()) mates.add(p.snapshot());
        return sorted(mates, sort);
    }

    static List<Mate> sorted(List<Mate> mates, Sort sort) {
        if (sort != Sort.TAB) mates = new ArrayList<>(mates);
        switch (sort) {
            case CLASS -> mates.sort(Comparator.comparingInt((Mate m) -> m.cls().isPresent()
                    ? ORDER.indexOf(m.cls().get()) : ORDER.size()).thenComparing(Mate::name, String.CASE_INSENSITIVE_ORDER));
            case HEALTH -> mates.sort(Comparator.comparingInt(m -> m.state() == State.DEAD
                    ? 102 : m.percent().orElse(101)));
            case TAB -> { }
        }
        return List.copyOf(mates);
    }

    boolean seenHealth() {
        return seenHealth;
    }

    long deaths() {
        long total = 0;
        for (var p : history.values()) total += p.deaths;
        return total;
    }

    long count(DungeonClass cls) {
        long total = 0;
        for (var p : active.values()) if (p.cls.orElse(null) == cls) total++;
        return total;
    }

    List<DungeonClass> missingClasses() {
        if (size == 0 || tab.size() != size || active.size() != size) return List.of();
        var absent = EnumSet.allOf(DungeonClass.class);
        for (var p : active.values()) {
            if (p.cls.isEmpty()) return List.of();
            absent.remove(p.cls.get());
        }
        return absent.isEmpty() ? List.of() : List.copyOf(absent);
    }

    List<DungeonClass> duplicateClasses() {
        return Arrays.stream(DungeonClass.values()).filter(cls -> count(cls) >= 2).toList();
    }

    private final class Player {
        String name;
        Optional<DungeonClass> cls = Optional.empty();
        OptionalInt level = OptionalInt.empty();
        Optional<String> ult = Optional.empty();
        OptionalInt stones = OptionalInt.empty();
        OptionalLong current = OptionalLong.empty();
        long peak;
        int samples;
        long dead = -1;
        long missingSince = -1;
        long lastLow = -1;
        int deaths;
        int revives;
        boolean seen;
        boolean tabDead;
        boolean sideDead;
        boolean deathLine;
        boolean deathShown;
        boolean offline;
        boolean low;

        Player(String name) {
            this.name = name;
        }

        void die(long now, boolean chat, List<Change> changes) {
            if (!chat) deathShown = true;
            if (dead >= 0) {
                if (chat && !deathLine) dead = now;
                deathLine |= chat;
                return;
            }
            dead = now;
            deathLine = chat;
            deathShown = !chat;
            deaths++;
            low = false;
            changes.add(new Died(snapshot()));
        }

        /** Only the death line is in: the lists still show the state from before it. */
        boolean lagging(long now) {
            return dead >= 0 && !deathShown && now - dead < LAG_MILLIS;
        }

        void revive(long now, Optional<String> by, List<Change> changes) {
            if (dead < 0) return;
            long age = Math.max(0, now - dead) / 1000;
            dead = -1;
            revives++;
            peak = samples = 0;
            current = OptionalLong.empty();
            changes.add(new Revived(snapshot(), by, age));
        }

        OptionalInt percent() {
            OptionalLong value = this == me ? health : current;
            long divisor = this == me ? max.orElse(0) : peak;
            if (value.isEmpty() || divisor <= 0 || (this != me && samples < MIN_SAMPLES && peak < 1000)) {
                return OptionalInt.empty();
            }
            return OptionalInt.of((int) Math.round(100.0 * value.getAsLong() / divisor));
        }

        void checkSelf() {
            low = dead < 0 && percent().orElse(101) < threshold + (low ? HYSTERESIS : 0);
        }

        void checkLow(long now, List<Change> changes) {
            if (this == me) {
                checkSelf();
                return;
            }
            if (dead >= 0 || offline || percent().isEmpty()) return;
            int pct = percent().getAsInt();
            if (low && pct >= threshold + HYSTERESIS) {
                low = false;
                changes.add(new Recovered(snapshot()));
            } else if (!low && pct < threshold) {
                low = true;
                if (lastLow < 0 || now - lastLow >= cooldown) {
                    lastLow = now;
                    changes.add(new Low(snapshot()));
                }
            }
        }

        Mate snapshot() {
            boolean self = this == me;
            State state = dead >= 0 ? State.DEAD : offline ? State.OFFLINE : low && percent().isPresent() ? State.LOW
                    : cls.isPresent() || current.isPresent() || self ? State.ALIVE : State.UNKNOWN;
            boolean live = dead < 0 && !offline;
            return new Mate(name, cls, level, self, state, live ? (self ? health : current) : OptionalLong.empty(),
                    self ? max : samples == 0 ? OptionalLong.empty() : OptionalLong.of(peak),
                    live ? percent() : OptionalInt.empty(), dead < 0 ? OptionalLong.empty() : OptionalLong.of(dead),
                    deaths, revives, ult, stones);
        }
    }
}
