package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;

/**
 * Groups entities into SkyBlock mobs. Hypixel names a mob with invisible armor stands floating
 * above its body ({@code [Lv90] Zombie 2,000/2,000❤}, and for slayer bosses
 * {@code ☠ Voidgloom Seraph 15M❤} with {@code Spawned by: Player} and a timer). A name tag belongs
 * to the body right under it; a tag with a name pattern but no visible body still makes a mob,
 * without a box.
 *
 * <p>See the catalogue for evidence per tag.
 */
public final class MobReader {
    /** Divan keepers can be standalone tags without a level or health. Source: Skyblocker MetalDetector.java; OBSERVED */
    private static final TextPattern KEEPER = TextPattern.of("mob.keeper",
            "Keeper of (?:Diamond|Lapis|Emerald|Gold)", "Keeper of Diamond", "Keeper of Lapis",
            "Keeper of Emerald", "Keeper of Gold");

    /**
     * A mob's name tag: level, icons, name, then health with a heart (or Hypixel's heart glyph). Prefixes such as
     * "Corrupted" or dungeon attributes ("Flaming") stay part of the name. Source: SkyHanni MobFilter.kt; OBSERVED
     */
    public static final TextPattern NAME = TextPattern.of("mob.name",
            // The F5 intro animation is a label, not a living boss (SkyHanni MobFilter.kt).
            "(?!﴾ +Livid +7M[❤\\x{e010}] *﴿$)(?<bracket>﴾ )?(?:\\[Lv(?<level>\\d{1,9})] +)?"
                    + "(?<icons>(?<skull>(?=[^\\p{L}\\p{N}]*☠))?(?:[^\\p{L}\\p{N}\\[\\s]+ )*)"
                    + "(?:a(?=Mage Outlawa ))?(?<name>[\\p{L}][^❤]*?)(?:(?<=Mage Outlaw)a)?"
                    + "(?: ᛤ)?(?:(?:(?<=Horror|Broodfather|Packmaster|Seraph|Demonlord|Bloodfiend) [IV]+)?"
                    + " (?:[0-9]+ Hits?|█+|(?<health>[\\d.,]+[kKmMbB]?)(?:/(?<max>[\\d.,]+[kKmMbB]?))?"
                    + "[❤\\x{e000}-\\x{f8ff}](?: ҉)?))?(?: ﴿)?",
            "[Lv90] Zombie 2,000/2,000❤", "☠ Voidgloom Seraph 15M❤", "[Lv1] Yeti 1.5M/2M❤", "Revenant Horror",
            "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", "[Lv655] ☠ Voidgloom Seraph IV 143.2M/210M❤",
            "[Lv396] ☠ Tarantula Broodfather V 6.3M/10M❤", "[Lv377] ☠ Atoned Horror 4.1M/10M❤",
            "[Lv396] ☠ Conjoined Brood 12.4M/20M❤", "Bloodfiend III 312/1,800❤ ҉",
            "Wither Husk 500M", "[Lv10] ⚓♃ Sea Guardian 4,250/5,000", "﴾ Storm ﴿",
            "﴾ [Lv200] aMage Outlawa 70M/70M ﴿", "﴾ [Lv500] Magma Boss █████████████████████████ ﴿",
            "﴾ [Lv200] Bladesoul 50M/50M ﴿", "﴾ [Lv300] Arachne 20,000/20,000 ﴿",
            "﴾ [Lv500] Arachne 100k/100k ﴿", "﴾ [Lv200] Barbarian Duke X 70M/70M ﴿",
            "﴾ [Lv100] Endstone Protector 4.6M/5M ﴿", "﴾ [Lv400] Thunder 29M/35M ﴿",
            "[Lv1] Zombie ᛤ 2.1K/3k❤", "[Lv1]  Graveyard Zombie 100/100❤", "[Lv30]  Crypt Ghoul 2,000/2,000❤",
            "[Lv183] ☠ Voidling Fanatic 750k/750k❤", "[Lv1]  Throwpo's Green Jerry 3 Hits", "SHINY PIG");
    /**
     * The owner line under a slayer boss or summon. Source: SkyHanni MobFilter.kt ("'s SLAYER BOSS"), feesh
     * DeployablesTimer.kt and Skyblocker SlayerManager.java (the "Spawned by:" stand); OBSERVED
     */
    public static final TextPattern SPAWNED_BY = TextPattern.of("mob.spawned_by",
            "(?:Spawned by: (?=\\w{1,16}$)|(?=(?<owner>\\w{1,16})'s? SLAYER BOSS$))(?<player>\\w{1,16})(?:'s? SLAYER BOSS)?",
            "Ernor's SLAYER BOSS", "cutelybarks' SLAYER BOSS", "Spawned by: Player", "Spawned by: Some_Name12");

    /** How far a tag may sit from the middle of a body, sideways, beyond half its width. */
    private static final double SIDEWAYS = 0.4;
    /** How far above the top of a body its tags may float. */
    private static final double ABOVE = 3.5;

    private final PatternCatalog patterns;

    public MobReader(PatternCatalog patterns) {
        this.patterns = Objects.requireNonNull(patterns);
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni Deployable.kt, Feesh DeployablesTimer.kt", DeployablePatterns.TIMER);
        catalog.observed("SkyHanni TreeProgressDisplay.kt", TreePatterns.PROGRESS);
        catalog.observed("Skyblocker MetalDetector.java", KEEPER);
        catalog.observed("SkyHanni MobFilter.kt", NAME);
        catalog.observed("SkyHanni MobFilter.kt / feesh DeployablesTimer.kt", SPAWNED_BY);
        catalog.observed("Skyblocker TreeBreakProgressHud.java", TreePatterns.CUTTERS);
        catalog.unverified(DeployablePatterns.OWNER);
    }

    /** The mobs in one read, nearest first. */
    public List<Mob> read(Facts.Entities seen) {
        return read(seen, new HashMap<>());
    }

    /** Adds available top-line colours to colors under the resulting mob ids. */
    public List<Mob> read(Facts.Entities seen, Map<Integer, Integer> colors) {
        List<SeenEntity> bodies = new ArrayList<>();
        List<SeenEntity> tags = new ArrayList<>();
        for (SeenEntity e : seen.entities()) {
            if (SeenEntity.NAME_TAG.equals(e.kind())) {
                if (e.name() != null && !e.name().isBlank()) {
                    tags.add(e);
                }
            } else if (SeenEntity.MOB.equals(e.kind()) || SeenEntity.PLAYER.equals(e.kind())) {
                bodies.add(e);
            }
        }
        Map<Integer, List<SeenEntity>> tagsOf = new HashMap<>();
        List<SeenEntity> loose = new ArrayList<>();
        for (SeenEntity tag : tags) {
            SeenEntity body = bodyUnder(tag, bodies);
            // A decorated boss label alone cannot identify a nearby player as its body.
            // Keep the tag available for text edits without drawing a box around that player.
            if (body != null && SeenEntity.PLAYER.equals(body.kind())) {
                Matcher label = patterns.compiled(NAME).matcher(tag.name().strip());
                if (label.matches() && label.group("bracket") != null && label.group("level") == null) {
                    continue; // MobState still publishes the raw tag.
                }
            }
            if (body == null) {
                loose.add(tag);
            } else {
                tagsOf.computeIfAbsent(body.id(), k -> new ArrayList<>()).add(tag);
            }
        }
        List<Mob> mobs = new ArrayList<>();
        for (SeenEntity body : bodies) {
            List<SeenEntity> own = tagsOf.get(body.id());
            if (own != null) {
                Vec3 feet = new Vec3(body.x(), body.y(), body.z());
                mob(body.id(), own, feet, Optional.of(Box.around(feet, body.width(), body.height())), seen.self())
                        .ifPresent(m -> {
                            mobs.add(m);
                            captureColor(m.id(), own.getFirst(), colors);
                        });
            }
        }
        // Tags with no body under them: stack the ones above each other, and keep stacks with a name.
        loose.sort(Comparator.comparingDouble(SeenEntity::y).reversed());
        List<SeenEntity> used = new ArrayList<>();
        for (SeenEntity top : loose) {
            if (used.contains(top)) {
                continue;
            }
            List<SeenEntity> stack = new ArrayList<>();
            for (SeenEntity other : loose) {
                if (!used.contains(other) && Math.abs(other.x() - top.x()) <= SIDEWAYS
                        && Math.abs(other.z() - top.z()) <= SIDEWAYS && top.y() - other.y() <= ABOVE
                        && other.y() <= top.y()) {
                    stack.add(other);
                }
            }
            used.addAll(stack);
            SeenEntity lowest = stack.getLast();
            Vec3 feet = new Vec3(lowest.x(), lowest.y(), lowest.z());
            mob(top.id(), stack, feet, Optional.empty(), seen.self())
                    .filter(m -> m.health().isPresent() || m.level().isPresent() || m.boss()
                            || patterns.compiled(KEEPER).matcher(m.name()).matches())
                    .ifPresent(m -> {
                        mobs.add(m);
                        captureColor(m.id(), top, colors);
                    });
        }
        Vec3 player = new Vec3(seen.x(), seen.y(), seen.z());
        mobs.sort(Comparator.comparingDouble(m -> m.position().distanceTo(player)));
        return mobs;
    }

    private static void captureColor(int id, SeenEntity top, Map<Integer, Integer> colors) {
        String key = top.texture();
        if (key == null || key.length() != 12 || !key.startsWith("color:")) return;
        try {
            colors.put(id, java.util.HexFormat.fromHexDigits(key, 6, 12));
        } catch (IllegalArgumentException ignored) {
            // Malformed optional detail in a recording.
        }
    }

    private static SeenEntity bodyUnder(SeenEntity tag, List<SeenEntity> bodies) {
        SeenEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (SeenEntity body : bodies) {
            double sideways = Math.hypot(tag.x() - body.x(), tag.z() - body.z());
            double top = body.y() + body.height();
            double above = tag.y() - top;
            if (sideways > body.width() / 2 + SIDEWAYS || above < -0.6 || above > ABOVE) {
                continue;
            }
            double score = sideways * 4 + Math.abs(above);
            if (score < bestScore) {
                bestScore = score;
                best = body;
            }
        }
        return best;
    }

    private Optional<Mob> mob(int id, List<SeenEntity> tags, Vec3 feet, Optional<Box> box, String self) {
        tags.sort(Comparator.comparingDouble(SeenEntity::y).reversed());
        List<String> lines = tags.stream().map(t -> t.name().strip()).toList();
        Optional<String> spawnedBy = Optional.empty();
        Matcher name = null;
        for (String line : lines) {
            Matcher by = patterns.compiled(SPAWNED_BY).matcher(line);
            if (by.matches()) {
                spawnedBy = Optional.of(by.group("player"));
                continue;
            }
            Matcher m = patterns.compiled(NAME).matcher(line);
            if (m.matches() && (name == null || betterName(m, name))) {
                name = m;
            }
        }
        if (name == null) {
            return Optional.empty();
        }
        OptionalInt level = name.group("level") == null ? OptionalInt.empty()
                : OptionalInt.of(Integer.parseInt(name.group("level")));
        boolean boss = name.group("skull") != null || name.group("bracket") != null;
        boolean own = spawnedBy.isPresent() && spawnedBy.get().equalsIgnoreCase(self);
        return Optional.of(new Mob(id, name.group("name").strip(), level, number(name.group("health")),
                number(name.group("max")), boss, spawnedBy, own, lines, feet, box));
    }

    /** A line with health or a level beats a bare name such as a timer-less label. */
    private static boolean betterName(Matcher candidate, Matcher current) {
        return current.group("health") == null && current.group("level") == null
                && (candidate.group("health") != null || candidate.group("level") != null);
    }

    /** Reads {@code 2,000}, {@code 1.5k}, {@code 15M} or {@code 2B}. */
    static OptionalLong number(String text) {
        if (text == null || text.isEmpty()) {
            return OptionalLong.empty();
        }
        try {
            return OptionalLong.of(Math.round(CleanText.amount(text)));
        } catch (NumberFormatException e) {
            return OptionalLong.empty();
        }
    }
}
