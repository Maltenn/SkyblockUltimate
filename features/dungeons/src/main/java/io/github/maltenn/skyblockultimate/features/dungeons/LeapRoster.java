package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class LeapRoster {
    enum Status { READY, DEAD, OFFLINE }
    enum Sort { CLASS, READY_FIRST, MENU }

    record Member(String name, Optional<DungeonClass> cls, OptionalInt level, boolean dead) {}
    record Target(int slot, String name, Optional<DungeonClass> cls, OptionalInt level, Status status,
                  int witherKeys, boolean bloodKey, OptionalLong deadSeconds, boolean last) {}

    static final String DEFAULT_ORDER = "healer,tank,mage,archer,berserk";
    /** Formatting-code strip for head names, not game text. Source: no reference; UNVERIFIED */
    static final TextPattern COLOR = TextPattern.of("menu.dungeon.leap_format", "§.", "§a");
    /** Last word of the head name, after an optional rank. Source: Odin LeapMenu.kt, Skyblocker LeapOverlay.java; OBSERVED */
    static final TextPattern TOKEN = TextPattern.of("menu.dungeon.leap_name", "\\w{1,16}", "Player2");
    private final Map<String, Member> history = new HashMap<>();
    private final Map<String, Member> current = new LinkedHashMap<>();
    private final Map<String, Integer> wither = new LinkedHashMap<>();
    private final Map<String, Long> deaths = new HashMap<>();
    /** The two pickup lines of one key come together. Only one of them has a name. */
    private long named = Long.MIN_VALUE / 2, unnamed = Long.MIN_VALUE / 2;
    /** Wither keys in the team whose finder no line named. */
    private int loose;
    private String blood;
    private String last;

    static List<DungeonClass> order(String setting) {
        var result = new LinkedHashSet<DungeonClass>();
        for (String word : (setting + "," + DEFAULT_ORDER).split(",")) {
            DungeonClass.of(word.strip()).ifPresent(result::add);
        }
        return List.copyOf(result);
    }

    private static String id(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    void tab(List<String> lines) {
        current.clear();
        var match = LeapPatterns.TEAMMATE.compiled().matcher("");
        for (String line : lines) {
            if (!match.reset(line.strip()).matches() || match.group("role").equals("EMPTY")) continue;
            String name = match.group("name");
            String key = id(name);
            String role = match.group("role");
            var cls = DungeonClass.of(role);
            var level = Roman.parse(match.group("level"));
            Member prior = history.get(key);
            if (prior != null && (cls.isEmpty() || cls.equals(prior.cls()))) {
                cls = prior.cls();
                if (level.isEmpty()) level = prior.level();
            }
            boolean dead = role.equals("DEAD");
            // The tab can lag behind the death line, so only a shown death ends here.
            if (!dead && prior != null && prior.dead()) deaths.remove(key);
            var member = new Member(name, cls, level, dead);
            history.put(key, member);
            current.put(key, member);
        }
    }

    List<Member> members() {
        return List.copyOf(current.values());
    }

    Optional<DungeonClass> classOf(String player) {
        return Optional.ofNullable(current.get(id(player))).flatMap(Member::cls);
    }

    void key(String player, String key, long now) {
        if (key.equals("Wither")) {
            wither.merge(id(player), 1, Integer::sum);
            named = now;
            if (loose > 0 && now - unnamed <= KeyLedger.DEDUPE_MILLIS) {
                loose--;
                unnamed = Long.MIN_VALUE / 2;
            }
        }
        if (key.equals("Blood")) blood = id(player);
    }

    void unnamedWither(long now) {
        if (now - named <= KeyLedger.DEDUPE_MILLIS) return;
        loose++;
        unnamed = now;
    }

    /** Any teammate can use any key: without one of their own it was a key nobody was named for, else the oldest one. */
    void witherUsed(String player) {
        String holder = id(player);
        if (!wither.containsKey(holder)) {
            if (loose > 0) {
                loose--;
                return;
            }
            if (wither.isEmpty()) return;
            holder = wither.keySet().iterator().next();
        }
        wither.computeIfPresent(holder, (ignored, count) -> count > 1 ? count - 1 : null);
    }

    void bloodUsed() {
        blood = null;
    }

    void died(String player, long now) {
        deaths.put(id(player), now);
    }

    void leaped(String player, long now) {
        last = id(player);
    }

    void reset() {
        history.clear();
        current.clear();
        wither.clear();
        named = unnamed = Long.MIN_VALUE / 2;
        loose = 0;
        deaths.clear();
        blood = null;
        last = null;
    }

    /** Refresh chat details on a panel tick without parsing heads or reordering slots. */
    Target details(Target target, long now) {
        return target(target.slot(), target.name(), target.cls(), target.level(), target.status(), now);
    }

    private Target target(int slot, String name, Optional<DungeonClass> cls, OptionalInt level, Status status, long now) {
        String key = id(name);
        Long time = deaths.get(key);
        OptionalLong age = status == Status.DEAD && time != null
                ? OptionalLong.of(Math.max(0, now - time) / 1000) : OptionalLong.empty();
        return new Target(slot, name, cls, level, status, wither.getOrDefault(key, 0),
                key.equals(blood), age, key.equals(last));
    }

    List<Target> targets(Menu menu, Sort sort, List<DungeonClass> order, long now) {
        var result = new ArrayList<Target>();
        for (MenuItem item : menu.items()) {
            if (!item.itemId().endsWith("player_head") || item.name().isBlank()) continue;
            String plain = COLOR.compiled().matcher(item.name()).replaceAll("").strip();
            var tokens = TOKEN.compiled().matcher(plain);
            String name = plain;
            while (tokens.find()) name = tokens.group();
            String key = id(name);
            Member member = current.getOrDefault(key, new Member(name, Optional.empty(), OptionalInt.empty(), false));
            Status status = status(item, member);
            result.add(target(item.slot(), name, member.cls(), member.level(), status, now));
        }
        Comparator<Target> byClass = Comparator.comparingInt((Target t) -> t.cls().map(order::indexOf)
                .orElse(order.size())).thenComparing(Target::name, String.CASE_INSENSITIVE_ORDER);
        result.sort(switch (sort) {
            case MENU -> Comparator.comparingInt(Target::slot);
            case CLASS -> byClass;
            case READY_FIRST -> Comparator.comparing((Target t) -> t.status() != Status.READY).thenComparing(byClass);
        });
        return List.copyOf(result);
    }

    private static Status status(MenuItem item, Member member) {
        boolean dead = member.dead();
        for (String line : item.lore()) {
            var match = LeapPatterns.UNAVAILABLE.compiled().matcher(line.strip());
            if (!match.matches()) continue;
            if (match.group("status").equalsIgnoreCase("offline")) return Status.OFFLINE;
            dead = true;
        }
        return dead ? Status.DEAD : Status.READY;
    }
}
