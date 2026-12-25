package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.CritterPatterns;
import io.github.maltenn.skyblockultimate.api.world.DeployablePatterns;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.skyblock.DojoPatterns;
import io.github.maltenn.skyblockultimate.api.world.DungeonTags;
import io.github.maltenn.skyblockultimate.api.world.SlayerTags;
import io.github.maltenn.skyblockultimate.api.world.TreePatterns;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * Groups entities into SkyBlock mobs. Hypixel names a mob with invisible armor stands floating
 * above its body ({@code [Lv90] Zombie 2,000/2,000❤}, and for slayer bosses
 * {@code [Lv393] <icon> Voidgloom Seraph II 12M/12M❤} with {@code Player's SLAYER BOSS} and a timer). A name
 * tag belongs to the body right under it; a tag with a name pattern but no visible body still makes a mob,
 * without a box.
 *
 * <p>Live tags carry Hypixel's private-use icons, no {@code ☠} (recordings of 2026-12-14 and 2026-12-17). A boss is
 * known by its own lines: the owner line, a slayer boss name with its tier, or {@code BOSS} under Arachne. The older
 * {@code ☠} and {@code ﴾ ﴿} forms still count. {@code SLAYER MINIBOSS} is no boss, nor is an Alpha Chief.
 *
 * <p>See the catalogue for evidence per tag.
 */
public final class MobReader {
    /** Divan keepers can be standalone tags without a level or health. Source: Skyblocker MetalDetector.java; OBSERVED */
    private static final TextPattern KEEPER = TextPattern.of("mob.keeper",
            "Keeper of (?:Diamond|Lapis|Emerald|Gold)", "Keeper of Diamond", "Keeper of Lapis",
            "Keeper of Emerald", "Keeper of Gold");

    /** Status icons after the health or hits. Source: Feesh EntityUtils.kt, SBO OverlayExamples.kt; OBSERVED */
    private static final String STATUS = "(?: [\\p{S}\\p{P}\\p{M}\\p{Co}Ж&&[^﴿]]+)*";
    /**
     * A mob's name tag: level, icons, name, then health with a heart (or Hypixel's heart glyph). Prefixes such as
     * "Corrupted" or dungeon attributes ("Flaming") stay part of the name. The Demonlord's demons are written in circled
     * letters, which are no letters to a regex. Source: SkyHanni MobFilter.kt, MobFinder.kt; OBSERVED
     */
    public static final TextPattern NAME = TextPattern.of("mob.name",
            // The F5 intro animation is a label, not a living boss (SkyHanni MobFilter.kt).
            "(?!﴾ +Livid +7M[❤\\x{e010}] *﴿$)(?<bracket>﴾ )?(?:\\[Lv(?<level>\\d{1,9})] +)?"
                    + "(?<icons>(?<skull>(?=[^\\p{L}\\p{N}]*☠))?(?:[^\\p{L}\\p{N}\\[\\s\\x{24b6}-\\x{24e9}]+ )*)"
                    + "(?:a(?=Mage Outlawa ))?(?<name>[\\p{L}\\x{24b6}-\\x{24e9}][^❤]*?)(?:(?<=Mage Outlaw)a)?"
                    + "(?: ᛤ)?(?:(?:(?<=Horror|Broodfather|Packmaster|Packmaster Soul|Seraph|Demonlord|Bloodfiend) (?<tier>[IV]+))?"
                    + " (?:[0-9]+ Hits?" + STATUS + "|█+|(?<health>[\\d.,]+[kKmMbB]?)(?:/(?<max>[\\d.,]+[kKmMbB]?))?"
                    + "[❤\\x{e000}-\\x{f8ff}]" + STATUS + "))?(?: ﴿)?",
            "[Lv90] Zombie 2,000/2,000❤", "☠ Voidgloom Seraph 15M❤", "[Lv1] Yeti 1.5M/2M❤", "Revenant Horror",
            "[Lv655] ☠ Voidgloom Seraph IV 94 Hits", "[Lv655] ☠ Voidgloom Seraph IV 143.2M/210M❤",
            "[Lv396] ☠ Tarantula Broodfather V 6.3M/10M❤", "[Lv377] ☠ Atoned Horror 4.1M/10M❤",
            "[Lv396] ☠ Conjoined Brood 12.4M/20M❤", "[Lv487]  ☠ Packmaster Soul 28.4M/40M❤",
            "Bloodfiend III 312/1,800❤ ҉", "ⓆⓊⒶⓏⒾⒾ 10M❤", "ⓉⓎⓅⒽⓄⒺⓊⓈ 5M❤",
            "Wither Husk 500M", "[Lv10] ⚓♃ Sea Guardian 4,250/5,000", "﴾ Storm ﴿",
            "﴾ [Lv200] aMage Outlawa 70M/70M ﴿", "﴾ [Lv500] Magma Boss █████████████████████████ ﴿",
            "﴾ [Lv200] Bladesoul 50M/50M ﴿", "﴾ [Lv300] Arachne 20,000/20,000 ﴿",
            "﴾ [Lv500] Arachne 100k/100k ﴿", "﴾ [Lv200] Barbarian Duke X 70M/70M ﴿",
            "﴾ [Lv100] Endstone Protector 4.6M/5M ﴿", "﴾ [Lv400] Thunder 29M/35M ﴿",
            "[Lv1] Zombie ᛤ 2.1K/3k❤", "[Lv1]  Graveyard Zombie 100/100❤", "[Lv30]  Crypt Ghoul 2,000/2,000❤",
            "[Lv183] ☠ Voidling Fanatic 750k/750k❤", "[Lv1]  Throwpo's Green Jerry 3 Hits", "SHINY PIG",
            "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯", "[Lv600] ♆⚙♣ Lord Jawbus 6.3M/100M❤ ✯✯Ж",
            "[Lv1250] \uE07E\uE07B\uE077 Empyrean King Minos 100M/100M❤ \uE01A",
            "[Lv393] \uE078 Voidgloom Seraph II 12M/12M❤", "[Lv393] \uE078 Voidgloom Seraph II 30 Hits");
    /**
     * The owner line under a slayer boss or summon. Source: SkyHanni MobFilter.kt ("'s SLAYER BOSS"), feesh
     * DeployablesTimer.kt and Skyblocker SlayerManager.java (the "Spawned by:" stand); OBSERVED
     */
    public static final TextPattern SPAWNED_BY = TextPattern.of("mob.spawned_by",
            "(?:Spawned by: (?=\\w{1,16}$)|(?=(?<owner>\\w{1,16})'s? SLAYER BOSS$))(?<player>\\w{1,16})(?:'s? SLAYER BOSS)?",
            "Ernor's SLAYER BOSS", "cutelybarks' SLAYER BOSS", "Spawned by: Player", "Spawned by: Some_Name12");

    /** The line under Arachne's name. Source: live recording 2026-12-17; OBSERVED */
    static final TextPattern BOSS_LINE = TextPattern.of("mob.boss_line", "BOSS", "BOSS");

    /** Source: SkyHanni MobFilter.kt jerryPattern after level, icons and hits are removed; OBSERVED */
    public static final TextPattern JERRY_OWNER = TextPattern.of("mob.jerry_owner",
            "(?:a(?=.* Jerrya$))?(?<owner>\\w{1,16})'s (?:Green|Blue|Purple|Golden) Jerrya?",
            "Throwpo's Green Jerry", "RecluseFang's Green Jerry",
            "aThunderblade73's Green Jerrya", "aThunderblade73's Golden Jerrya");

    /** How far a tag may sit from the middle of a body, sideways, beyond half its width. */
    private static final double SIDEWAYS = 0.4;
    /** How far above the top of a body its tags may float. */
    private static final double ABOVE = 3.5;

    private final PatternCatalog patterns;
    /** Name tags barely change between two reads, so each text is matched once while it shows. */
    private final TextMemo<Label> labels = new TextMemo<>(this::label);
    private final TextMemo<Optional<String>> owners = new TextMemo<>(this::jerryOwner);

    private Optional<String> jerryOwner(String name) {
        Matcher match = patterns.compiled(JERRY_OWNER).matcher(name);
        return match.matches() ? Optional.of(match.group("owner")) : Optional.empty();
    }

    /** What one tag says: the owner line, or a mob's name; {@link #NONE} for anything else. */
    private record Label(String spawnedBy, String name, OptionalInt level, OptionalLong health, OptionalLong max,
            boolean boss, boolean bracket, boolean hasHealth, boolean chief) {
        static final Label NONE = new Label(null, null, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                false, false, false, false);

        /** A line with health or a level beats a bare name such as a timer-less label. */
        boolean detailed() {
            return hasHealth || level.isPresent();
        }
    }

    private Label label(String line) {
        Matcher by = patterns.compiled(SPAWNED_BY).matcher(line);
        if (by.matches()) {
            return new Label(by.group("player"), null, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                    by.group("owner") != null, false, false, false);
        }
        if (patterns.compiled(BOSS_LINE).matcher(line).matches()) {
            return new Label(null, null, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                    true, false, false, false);
        }
        Matcher m = patterns.compiled(NAME).matcher(line);
        if (!m.matches()) {
            return Label.NONE;
        }
        String level = m.group("level");
        String health = m.group("health");
        String name = m.group("name").strip();
        boolean chief = name.endsWith(" Wolf") && patterns.compiled(SlayerTags.CHIEF).matcher(name).matches();
        return new Label(null, name,
                level == null ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(level)),
                number(health), number(m.group("max")),
                !chief && (m.group("skull") != null || m.group("tier") != null || m.group("bracket") != null),
                m.group("bracket") != null, health != null, chief);
    }

    public MobReader(PatternCatalog patterns) {
        this.patterns = Objects.requireNonNull(patterns);
    }

    public static void register(PatternCatalog catalog) {
        catalog.observed("SkyHanni MobFilter.kt filter.dojo", DojoPatterns.TAG);
        catalog.observed("SkyHanni Deployable.kt, Feesh DeployablesTimer.kt", DeployablePatterns.TIMER);
        catalog.observed("SkyHanni DungeonHideItems.kt", DungeonTags.SUPERBOOM, DungeonTags.BLESSING,
                DungeonTags.STONE, DungeonTags.FLESH);
        catalog.unverified(DungeonTags.ORB); // SkyHanni gives only prefixes. Tails need recording.
        catalog.observed("SkyHanni ShulkerFinder.kt, BirriesHighlighter.kt, ModernIslandExceptions.kt, "
                + "Skysoft LotumHelper.kt, SkyBlockMobEntityMatcher.kt, Skyblocker en_us.json hunting.moongladeMobs",
                CritterPatterns.NAME);
        catalog.observed("SkyHanni TreeProgressDisplay.kt", TreePatterns.PROGRESS);
        catalog.observed("Skyblocker MetalDetector.java", KEEPER);
        catalog.observed("SkyHanni MobFilter.kt, MobFinder.kt, Feesh EntityUtils.kt, SBO OverlayExamples.kt", NAME);
        catalog.observed("SkyHanni MobFilter.kt jerryPattern", JERRY_OWNER);
        catalog.observed("SkyHanni WolfSlayerFeatures.kt", SlayerTags.CHIEF);
        catalog.observed("live recording 2026-12-17", BOSS_LINE);
        catalog.observed("SkyHanni MobFilter.kt / feesh DeployablesTimer.kt", SPAWNED_BY);
        catalog.observed("Skyblocker TreeBreakProgressHud.java", TreePatterns.CUTTERS);
        catalog.observed("Feesh DeployablesTimer.kt, live capture 2026-12-17", DeployablePatterns.OWNER);
        catalog.observed("Skyblocker AbilityFilter.java, SkyHanni DungeonChatFilter.kt", DeployablePatterns.REFUSED);
    }

    /** The mobs in one read, nearest first. */
    public List<Mob> read(Facts.Entities seen) {
        return read(seen, new HashMap<>());
    }

    /** Adds available top-line colours to colors under the resulting mob ids. */
    public List<Mob> read(Facts.Entities seen, Map<Integer, Integer> colors) {
        labels.begin(patterns.compiled(SPAWNED_BY), patterns.compiled(BOSS_LINE), patterns.compiled(NAME),
                patterns.compiled(JERRY_OWNER), patterns.compiled(SlayerTags.CHIEF));
        owners.begin(patterns.compiled(JERRY_OWNER));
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
        dropBlackHoles(tags);
        Map<Integer, List<SeenEntity>> tagsOf = new HashMap<>();
        List<SeenEntity> loose = new ArrayList<>();
        for (SeenEntity tag : tags) {
            SeenEntity body = bodyUnder(tag, bodies);
            // A decorated boss label alone cannot identify a nearby player as its body.
            // Keep the tag available for text edits without drawing a box around that player.
            if (body != null && SeenEntity.PLAYER.equals(body.kind())) {
                Label label = labels.get(tag.name().strip());
                if (label.bracket() && label.level().isEmpty()) {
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
        Set<SeenEntity> used = new HashSet<>();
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

    /** A Black Hole pulls mobs right under it. Its timer and "Spawned by" line are not theirs. */
    private void dropBlackHoles(List<SeenEntity> tags) {
        List<SeenEntity> holes = null;
        for (SeenEntity tag : tags) {
            String name = tag.name().strip();
            if (name.startsWith("Black Hole") && patterns.compiled(DeployablePatterns.TIMER).matcher(name).matches()) {
                holes = holes == null ? new ArrayList<>() : holes;
                holes.add(tag);
            }
        }
        if (holes == null) {
            return;
        }
        tags.removeAll(holes);
        for (SeenEntity hole : holes) {
            Vec3 timer = new Vec3(hole.x(), hole.y(), hole.z());
            SeenEntity line = null;
            double best = Double.POSITIVE_INFINITY;
            for (SeenEntity tag : tags) {
                double gap = DeployablePatterns.ownerGap(timer, new Vec3(tag.x(), tag.y(), tag.z()));
                if (gap < best && patterns.compiled(DeployablePatterns.OWNER).matcher(tag.name().strip()).matches()) {
                    best = gap;
                    line = tag;
                }
            }
            tags.remove(line);
        }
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
            double top = body.y() + body.height();
            double above = tag.y() - top;
            double reach = body.width() / 2 + SIDEWAYS;
            double dx = tag.x() - body.x();
            double dz = tag.z() - body.z();
            // Most bodies are nowhere near: rule them out before the slow, exact distance.
            if (above < -0.6 || above > ABOVE || Math.abs(dx) > reach || Math.abs(dz) > reach) {
                continue;
            }
            double sideways = Math.hypot(dx, dz);
            if (sideways > reach) {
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
        Label name = null;
        boolean boss = false;
        for (String line : lines) {
            Label label = labels.get(line);
            boss |= label.boss();
            if (label.spawnedBy() != null) {
                spawnedBy = Optional.of(label.spawnedBy());
            } else if (label.name() != null && (name == null || !name.detailed() && label.detailed()
                    // A Packmaster Soul inside a chief floats its own tags over the wolf's.
                    || name.chief() && !label.chief() && label.detailed())) {
                name = label;
            }
        }
        // Force zombies may have only a numeric tag. Never promote a loose score to a mob.
        if (name == null && box.isPresent()) {
            for (String line : lines) {
                if (line.endsWith(" pts") && patterns.compiled(DojoPatterns.TAG).matcher(line).matches()) {
                    name = new Label(null, line, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                            false, false, false, false);
                    break;
                }
            }
        }
        if (name == null) {
            return Optional.empty();
        }
        if (spawnedBy.isEmpty() && name.name().contains("Jerry")) {
            spawnedBy = owners.get(name.name());
        }
        boolean own = spawnedBy.isPresent() && spawnedBy.get().equalsIgnoreCase(self);
        return Optional.of(new Mob(id, name.name(), name.level(), name.health(), name.max(),
                // An Alpha Chief has the owner line of its Packmaster, but it is not the boss.
                boss && !name.chief(), spawnedBy, own, lines, feet, box));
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
