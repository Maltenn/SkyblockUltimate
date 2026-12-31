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
                    + "(?: ᛤ)?(?:(?:(?<=Horror|Broodfather|Conjoined Brood|Packmaster|Packmaster Soul|Seraph|Demonlord|Bloodfiend) (?<tier>[IV]+))?"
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
    /** How far from its boss an owner line may float when another body stands closer to it. */
    private static final double STRAY = 1;

    private final PatternCatalog patterns;
    /** Name tags barely change between two reads, so each text is matched once while it shows. */
    private final TextMemo<Label> labels = new TextMemo<>(this::label);
    private final TextMemo<Optional<String>> owners = new TextMemo<>(this::jerryOwner);

    private Optional<String> jerryOwner(String name) {
        Matcher match = patterns.match(JERRY_OWNER, name);
        return match != null ? Optional.of(match.group("owner")) : Optional.empty();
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
        Matcher by = patterns.match(SPAWNED_BY, line);
        if (by != null) {
            return new Label(by.group("player"), null, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                    by.group("owner") != null, false, false, false);
        }
        if (patterns.compiled(BOSS_LINE).matcher(line).matches()) {
            return new Label(null, null, OptionalInt.empty(), OptionalLong.empty(), OptionalLong.empty(),
                    true, false, false, false);
        }
        Matcher m = patterns.match(NAME, line);
        if (m == null) {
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
        catalog.observed("Foraging Planner TreeWarnings.java", TreePatterns.PROTECTED);
        catalog.observed("Feesh DeployablesTimer.kt, live capture 2026-12-17", DeployablePatterns.OWNER);
        catalog.observed("Skyblocker AbilityFilter.java, SkyHanni DungeonChatFilter.kt", DeployablePatterns.REFUSED);
    }

    private static final Comparator<SeenEntity> TOP_FIRST = Comparator.comparingDouble(SeenEntity::y).reversed();

    /** A mob of the last read. Most stand still or only walk, so what its tags say is kept while they say the same. */
    private static final class Known {
        Mob mob;
        double width;
        double height;
        int read;
    }

    private final Map<Integer, Known> known = new HashMap<>();
    /** What a known mob depends on besides its tags. */
    private List<Object> knownBasis = List.of();
    private int read;
    /** How many of the known mobs are in this read. */
    private int recognised;

    // Lists for one read, kept empty between reads.
    private final List<SeenEntity> bodies = new ArrayList<>();
    private final List<SeenEntity> tags = new ArrayList<>();
    private final List<SeenEntity> loose = new ArrayList<>();
    private final List<SeenEntity> stack = new ArrayList<>();
    /** Owner lines that ended up under no named mob. */
    private final List<SeenEntity> strays = new ArrayList<>();
    /** The tags of the body at the same index. May be longer than the bodies. */
    private final List<List<SeenEntity>> tagsOf = new ArrayList<>();

    /** The mobs in one read, nearest first. */
    public List<Mob> read(Facts.Entities seen) {
        return read(seen, new HashMap<>());
    }

    /** Adds the available colours of the name lines to colors under the resulting mob ids. */
    public List<Mob> read(Facts.Entities seen, Map<Integer, Integer> colors) {
        begin(seen.self());
        forgetEntities(); // a read that failed half-way leaves some
        try {
            return mobs(seen, colors);
        } finally {
            forgetEntities();
            if (recognised < known.size()) {
                known.values().removeIf(mob -> mob.read != read);
            }
        }
    }

    private void begin(String self) {
        labels.begin(patterns.compiled(SPAWNED_BY), patterns.compiled(BOSS_LINE), patterns.compiled(NAME),
                patterns.compiled(JERRY_OWNER), patterns.compiled(SlayerTags.CHIEF));
        owners.begin(patterns.compiled(JERRY_OWNER));
        List<Object> basis = List.of(self, patterns.compiled(SPAWNED_BY), patterns.compiled(BOSS_LINE), patterns.compiled(NAME),
                patterns.compiled(JERRY_OWNER), patterns.compiled(DojoPatterns.TAG), patterns.compiled(SlayerTags.CHIEF));
        if (!basis.equals(knownBasis)) {
            knownBasis = basis;
            known.clear();
        }
        read++;
        recognised = 0;
    }

    private void forgetEntities() {
        bodies.clear();
        tags.clear();
        loose.clear();
        stack.clear();
        strays.clear();
        for (int i = 0; i < tagsOf.size(); i++) {
            tagsOf.get(i).clear();
        }
    }

    private List<Mob> mobs(Facts.Entities seen, Map<Integer, Integer> colors) {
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
        while (tagsOf.size() < bodies.size()) {
            tagsOf.add(new ArrayList<>());
        }
        for (SeenEntity tag : tags) {
            int body = bodyUnder(tag, bodies);
            // A decorated boss label alone cannot identify a nearby player as its body.
            // Keep the tag available for text edits without drawing a box around that player.
            if (body >= 0 && SeenEntity.PLAYER.equals(bodies.get(body).kind())) {
                Label label = labels.get(tag.name().strip());
                if (label.bracket() && label.level().isEmpty()) {
                    continue; // MobState still publishes the raw tag.
                }
            }
            (body < 0 ? loose : tagsOf.get(body)).add(tag);
        }
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < bodies.size(); i++) {
            List<SeenEntity> own = tagsOf.get(i);
            if (!own.isEmpty()) {
                SeenEntity body = bodies.get(i);
                Mob mob = mob(body.id(), own, body, true, seen.self());
                if (mob != null) {
                    mobs.add(mob);
                    captureColor(mob.id(), nameLine(own), colors);
                } else {
                    keepOwnerLines(own);
                }
            }
        }
        // Tags with no body under them: stack the ones above each other, and keep stacks with a name.
        loose.sort(TOP_FIRST);
        boolean[] used = new boolean[loose.size()];
        for (int i = 0; i < used.length; i++) {
            if (used[i]) {
                continue;
            }
            SeenEntity top = loose.get(i);
            stack.clear();
            for (int j = 0; j < used.length; j++) {
                SeenEntity other = loose.get(j);
                if (!used[j] && Math.abs(other.x() - top.x()) <= SIDEWAYS
                        && Math.abs(other.z() - top.z()) <= SIDEWAYS && top.y() - other.y() <= ABOVE
                        && other.y() <= top.y()) {
                    stack.add(other);
                    used[j] = true;
                }
            }
            Mob mob = mob(top.id(), stack, stack.getLast(), false, seen.self());
            if (mob != null && (mob.health().isPresent() || mob.level().isPresent() || mob.boss()
                    || patterns.match(KEEPER, mob.name()) != null)) {
                mobs.add(mob);
                captureColor(mob.id(), nameLine(stack), colors);
            } else {
                keepOwnerLines(stack);
            }
        }
        if (!strays.isEmpty()) {
            giveOwners(mobs, seen.self());
        }
        Vec3 player = new Vec3(seen.x(), seen.y(), seen.z());
        mobs.sort(Comparator.comparingDouble(m -> m.position().distanceTo(player)));
        return mobs;
    }

    private void keepOwnerLines(List<SeenEntity> tags) {
        for (SeenEntity tag : tags) {
            if (labels.get(tag.name().strip()).spawnedBy() != null) {
                strays.add(tag);
            }
        }
    }

    /**
     * A player inside a slayer boss can be closer to its owner line than the boss is. Such a line belongs to the boss
     * next to it that has none, unless it is the line of a deployable.
     */
    private void giveOwners(List<Mob> mobs, String self) {
        for (int i = 0; i < mobs.size(); i++) {
            Mob mob = mobs.get(i);
            if (!slayer(mob) || mob.spawnedBy().isPresent()) {
                continue;
            }
            SeenEntity line = null;
            double best = STRAY;
            for (SeenEntity tag : strays) {
                double gap = Math.hypot(tag.x() - mob.position().x(), tag.z() - mob.position().z());
                double up = tag.y() - mob.position().y();
                if (gap <= best && up >= 0 && up <= mob.box().map(box -> box.max().y() - box.min().y()).orElse(0d) + ABOVE
                        && !deployable(tag)) {
                    best = gap;
                    line = tag;
                }
            }
            if (line == null) {
                continue;
            }
            strays.remove(line);
            mobs.set(i, owned(mob, labels.get(line.name().strip()).spawnedBy(), self));
        }
    }

    /** The owner line can be missing for a read, but a boss does not change hands. Looks at the read before this one. */
    static void keepOwners(List<Mob> mobs, List<Mob> previous, String self) {
        for (Mob old : previous) {
            if (!slayer(old) || old.spawnedBy().isEmpty()) {
                continue;
            }
            for (int i = 0; i < mobs.size(); i++) {
                Mob mob = mobs.get(i);
                if (mob.id() == old.id() && mob.spawnedBy().isEmpty() && mob.name().equals(old.name())) {
                    mobs.set(i, owned(mob, old.spawnedBy().get(), self));
                }
            }
        }
    }

    /**
     * Arachne and the bosses with a framed name belong to nobody. The line of a Black Hole can hang over them for a
     * read in which its timer is missing.
     */
    private static boolean slayer(Mob mob) {
        if (!mob.boss()) {
            return false;
        }
        for (String line : mob.lines()) {
            if (line.equals("BOSS") || line.startsWith("﴾")) {
                return false;
            }
        }
        return true;
    }

    private boolean deployable(SeenEntity line) {
        Vec3 at = new Vec3(line.x(), line.y(), line.z());
        for (SeenEntity tag : tags) {
            if (DeployablePatterns.ownerGap(new Vec3(tag.x(), tag.y(), tag.z()), at) != Double.POSITIVE_INFINITY
                    && patterns.compiled(DeployablePatterns.TIMER).matcher(tag.name().strip()).matches()) {
                return true;
            }
        }
        return false;
    }

    /** This slayer boss with its owner. */
    private static Mob owned(Mob mob, String owner, String self) {
        return new Mob(mob.id(), mob.name(), mob.level(), mob.health(), mob.maxHealth(), true, Optional.of(owner),
                owner.equalsIgnoreCase(self), mob.lines(), mob.position(), mob.box());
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

    /** The tag that names the mob. What floats over it ("BOSS", a speech bubble) has a color of its own. */
    private SeenEntity nameLine(List<SeenEntity> tags) {
        SeenEntity line = tags.getFirst();
        if (tags.size() == 1) {
            return line;
        }
        Label name = null;
        for (SeenEntity tag : tags) {
            Label label = labels.get(tag.name().strip());
            if (names(label, name)) {
                name = label;
                line = tag;
            }
        }
        return line;
    }

    /** Whether this line names the mob better than the best one above it. */
    private static boolean names(Label label, Label best) {
        return label.spawnedBy() == null && label.name() != null && (best == null || !best.detailed() && label.detailed()
                // A Packmaster Soul inside a chief floats its own tags over the wolf's.
                || best.chief() && !label.chief() && label.detailed());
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

    /** The index of the body this tag floats above, or -1. */
    private static int bodyUnder(SeenEntity tag, List<SeenEntity> bodies) {
        int best = -1;
        double bestScore = Double.MAX_VALUE;
        for (int i = 0; i < bodies.size(); i++) {
            SeenEntity body = bodies.get(i);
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
                best = i;
            }
        }
        return best;
    }

    /** The mob these tags name, standing at {@code place}, or null when they name none. Sorts the tags, top first. */
    private Mob mob(int id, List<SeenEntity> tags, SeenEntity place, boolean body, String self) {
        tags.sort(TOP_FIRST);
        Known last = known.get(id);
        if (last != null && last.mob.box().isPresent() == body && says(tags, last.mob.lines())) {
            if (last.read != read) {
                last.read = read;
                recognised++;
            }
            Mob old = last.mob;
            for (int i = 0; i < old.lines().size(); i++) {
                labels.get(old.lines().get(i)); // still showing: the next mob with this tag need not read it
            }
            Vec3 feet = old.position();
            if (feet.x() != place.x() || feet.y() != place.y() || feet.z() != place.z()
                    || body && (last.width != place.width() || last.height != place.height())) {
                Vec3 moved = new Vec3(place.x(), place.y(), place.z());
                last.mob = new Mob(id, old.name(), old.level(), old.health(), old.maxHealth(), old.boss(),
                        old.spawnedBy(), old.ownedByPlayer(), old.lines(), moved, box(body, moved, place));
                last.width = place.width();
                last.height = place.height();
            }
            return last.mob;
        }
        Vec3 feet = new Vec3(place.x(), place.y(), place.z());
        Mob mob = named(id, tags, feet, box(body, feet, place), self);
        if (mob != null) {
            Known now = last != null ? last : new Known();
            if (now.read != read) {
                now.read = read;
                recognised++;
            }
            now.mob = mob;
            now.width = place.width();
            now.height = place.height();
            known.put(id, now);
        }
        return mob;
    }

    private static Optional<Box> box(boolean body, Vec3 feet, SeenEntity place) {
        return body ? Optional.of(Box.around(feet, place.width(), place.height())) : Optional.empty();
    }

    private static boolean says(List<SeenEntity> tags, List<String> lines) {
        if (tags.size() != lines.size()) {
            return false;
        }
        for (int i = 0; i < lines.size(); i++) {
            if (!tags.get(i).name().strip().equals(lines.get(i))) {
                return false;
            }
        }
        return true;
    }

    private Mob named(int id, List<SeenEntity> tags, Vec3 feet, Optional<Box> box, String self) {
        List<String> lines = tags.stream().map(t -> t.name().strip()).toList();
        Optional<String> spawnedBy = Optional.empty();
        Label name = null;
        boolean boss = false;
        for (String line : lines) {
            Label label = labels.get(line);
            boss |= label.boss();
            if (label.spawnedBy() != null) {
                spawnedBy = Optional.of(label.spawnedBy());
            } else if (names(label, name)) {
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
            return null;
        }
        if (spawnedBy.isEmpty() && name.name().contains("Jerry")) {
            spawnedBy = owners.get(name.name());
        }
        boolean own = spawnedBy.isPresent() && spawnedBy.get().equalsIgnoreCase(self);
        return new Mob(id, name.name(), name.level(), name.health(), name.max(),
                // An Alpha Chief has the owner line of its Packmaster, but it is not the boss.
                boss && !name.chief(), spawnedBy, own, lines, feet, box);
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
