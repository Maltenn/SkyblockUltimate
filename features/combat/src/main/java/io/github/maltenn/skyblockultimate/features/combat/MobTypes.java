package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.hud.Hud;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.hud.Placement;
import io.github.maltenn.skyblockultimate.api.hud.Show;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.MobsUpdated;
import io.github.maltenn.skyblockultimate.api.world.NameTagText;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Display only. The entity and every reader keep the original text. The icon table is
 * inferred from resource pack order with reference anchors (see {@link MobType}).
 */
@RegisterFeature(id = "combat.mob_types")
public final class MobTypes implements Feature {
    private static final String PREFIX = "combat.mob_types.";
    /** Off (Marc, 2026-12-30): the names keep Hypixel's own symbols. */
    public static final Setting<Boolean> TAGS = Setting.toggle(PREFIX + "tags", false);
    public static final Setting<String> NAMES = Setting.choice(PREFIX + "names", "long", "long", "short").onlyIf(TAGS);
    public static final Setting<Boolean> KEEP_ICON = Setting.toggle(PREFIX + "keep_icon", false).onlyIf(TAGS);
    public static final Setting<String> COLORS = Setting.text(PREFIX + "colors", "").more();
    public static final Setting<Boolean> DUNGEONS = Setting.toggle(PREFIX + "dungeons", false);
    public static final Setting<Boolean> VALUES = Setting.toggle(PREFIX + "values", true).more();
    public static final Setting<Long> RANGE = Setting.wholeNumber(PREFIX + "range", 8, 2, 32).more().onlyIf(VALUES);

    public static final ValueKey<String> TARGET_TYPES = ValueKey.of("combat.target_types", String.class);
    public static final ValueKey<String> TARGET_TYPE_IDS = ValueKey.of("combat.target_type_ids", String.class);
    public static final ValueKey<String> TARGET_ENCHANT = ValueKey.of("combat.target_enchant", String.class);
    public static final ValueKey<String> UNKNOWN = ValueKey.of("combat.mob_types_unknown", String.class);
    public static final ValueKey<Long> BAD_COLORS = ValueKey.of("combat.mob_types_bad_colors", Long.class);

    private final LinkedHashMap<String, Optional<Edit>> cache = new LinkedHashMap<>();
    private final TreeSet<Integer> unknown = new TreeSet<>();
    /** Reading a line also notes its unknown glyphs, so forget the lines when those are forgotten. */
    private final TextMemo<Optional<List<MobType>>> lines = new TextMemo<>(line -> TypeTag.read(line, unknown));
    private Settings settings;
    private Values values;
    private Mobs mobs;
    private Subscription need;
    private NameTagText.Handle handle;
    private TypeTag.Options options;
    private Set<MobType> open = Set.of();
    private boolean quiet;
    private ValuePublisher<String> types;
    private ValuePublisher<String> ids;
    private ValuePublisher<String> enchant;
    private ValuePublisher<String> glyphs;
    private ValuePublisher<Long> badColors;
    private String target;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        types = context.own(values.publish(TARGET_TYPES));
        ids = context.own(values.publish(TARGET_TYPE_IDS));
        enchant = context.own(values.publish(TARGET_ENCHANT));
        glyphs = context.own(values.publish(UNKNOWN));
        badColors = context.own(values.publish(BAD_COLORS));
        handle = context.own(context.service(NameTagText.class).add(context.featureId(), this::rewrite));
        context.own((Subscription) this::release);
        for (Setting<?> setting : List.of(TAGS, NAMES, KEEP_ICON, COLORS, DUNGEONS, VALUES, RANGE)) {
            context.own(settings.onChange(setting, ignored -> configure()));
        }
        context.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> {
            clear();
            unknown.clear();
            lines.clear();
            glyphs.clear();
            refresh();
        }));
        context.own(values.observe(SkyblockValues.SERVER, ignored -> clear()));
        context.own(values.observe(SkyblockValues.ISLAND, ignored -> {
            clear();
            if (quiet != quietIsland()) refresh();
        }));
        context.on(MobsUpdated.class, event -> update(event.mobs()));
        open = open(values);
        context.own(values.observe(NewMobTypes.OPEN, ignored -> {
            open = open(values);
            configure();
        }));
        configure();
        context.own(context.service(Hud.class).add(HudWidget.builder("combat.mob_types")
                .name("hud.combat.mob_types").hiddenByDefault()
                .placement(Placement.below(Id.of("combat.health"), 4))
                .show(Show.WHEN_ACTIVE).happening(v -> v.get(TARGET_TYPES).isPresent())
                .content(v -> content(v, target)).activity(TARGET_TYPES, TARGET_ENCHANT)
                .preview(MobHealth.TARGET_NAME, "Graveyard Zombie")
                .preview(TARGET_TYPES, "Undead, Skeletal").preview(TARGET_TYPE_IDS, "undead,skeletal")
                .preview(TARGET_ENCHANT, "Smite").build()));
    }

    private void configure() {
        var colours = new EnumMap<MobType, Integer>(MobType.class);
        long bad = 0;
        String input = settings.get(COLORS);
        if (!input.isBlank()) {
            for (String entry : input.split(",", -1)) {
                int split = entry.indexOf('=');
                var color = ColorCode.parse(entry.substring(split + 1));
                if (split < 1 || color.isEmpty()) {
                    bad++;
                    continue;
                }
                try {
                    var type = MobType.valueOf(entry.substring(0, split).strip().toUpperCase(Locale.ROOT));
                    colours.put(type, color.getAsInt() & 0xFFFFFF);
                } catch (IllegalArgumentException invalidId) {
                    bad++;
                }
            }
        }
        badColors.set(bad);
        options = new TypeTag.Options(settings.get(NAMES).equals("short"), settings.get(KEEP_ICON), colours, open);
        refresh();
        if (!settings.get(VALUES)) {
            release();
            clear();
        } else if (need == null) {
            need = mobs.need();
        }
    }

    private static Set<MobType> open(ValueReader values) {
        return values.get(NewMobTypes.OPEN).map(TypeBook::types).orElse(Set.of());
    }

    private void release() {
        if (need != null) {
            need.close();
            need = null;
        }
    }

    private boolean quietIsland() {
        return !settings.get(DUNGEONS) && Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("dungeon");
    }

    private void refresh() {
        quiet = quietIsland();
        if (quiet) clear();
        cache.clear();
        handle.refresh();
    }

    private Optional<Edit> rewrite(Tag tag) {
        if (quiet || !settings.get(TAGS) || SlayerCleanup.hides(tag.entityId())) return Optional.empty();
        try {
            StringBuilder key = new StringBuilder(tag.plain()).append('\0');
            for (var span : tag.spans()) {
                key.append(span.text().length()).append(':').append(span.rgb()).append(span.bold() ? 'b' : 'n');
            }
            String signature = key.toString();
            var cached = cache.get(signature);
            if (cached != null) return cached;
            int before = unknown.size();
            var result = TypeTag.rewrite(tag, options, unknown);
            reportUnknown(before);
            if (cache.size() >= 256) cache.pollFirstEntry();
            cache.put(signature, result);
            return result;
        } catch (RuntimeException malformedTag) {
            return Optional.empty();
        }
    }

    private void reportUnknown(int before) {
        if (unknown.size() == before) return;
        while (unknown.size() > 32) unknown.pollLast();
        glyphs.set(unknown.stream().map(cp -> String.format(Locale.ROOT, "U+%04X", cp)).collect(Collectors.joining(", ")));
    }

    private void update(List<Mob> nearby) {
        if (quiet || need == null) return;
        var name = values.get(MobHealth.TARGET_NAME);
        var level = values.get(MobHealth.TARGET_LEVEL);
        var player = mobs.player().orElse(null);
        if (player == null) {
            clear();
            return;
        }
        lines.begin(MobTypePatterns.TAG.compiled());
        int before = unknown.size();
        Mob selected = null;
        List<MobType> selectedTypes = List.of();
        boolean matched = false;
        long range = settings.get(RANGE);
        // Mobs.nearby() is nearest first. Keep reading after a match for unknown glyphs.
        for (Mob mob : nearby) {
            // "MINIBOSS", "BOSS" or a speech bubble can float above the name.
            Optional<List<MobType>> found = Optional.empty();
            for (int i = 0; i < mob.lines().size() && found.isEmpty(); i++) found = lines.get(mob.lines().get(i));
            if (matched) continue;
            boolean exact = mob.name().equals(name.orElse(null))
                    && (level.isEmpty() || mob.level().orElse(-1) == level.get());
            if (!exact && (selected != null || found.isEmpty() || player.distanceTo(mob.position()) > range)) {
                continue;
            }
            selected = mob;
            selectedTypes = found.orElse(List.of());
            matched = exact;
        }
        reportUnknown(before);
        if (selected == null || selectedTypes.isEmpty()) {
            clear();
            return;
        }
        // Invalidate the card even when two consecutive fallback targets share all types.
        if (target != null && !target.equals(selected.name())) types.clear();
        target = selected.name();
        types.set(selectedTypes.stream().map(MobType::longName).collect(Collectors.joining(", ")));
        ids.set(selectedTypes.stream().map(MobType::id).collect(Collectors.joining(",")));
        var advice = selectedTypes.stream().flatMap(type -> type.enchant().stream()).distinct().toList();
        if (advice.isEmpty()) enchant.clear();
        else enchant.set(advice.size() == 1 ? advice.getFirst() : "Mixed");
    }

    private void clear() {
        target = null;
        types.clear();
        ids.clear();
        enchant.clear();
    }

    static Element content(ValueReader values) {
        return content(values, null);
    }

    private static Element content(ValueReader values, String target) {
        var names = values.get(TARGET_TYPES);
        if (names.isEmpty()) return Ui.hint("Look at a mob with type icons");
        var open = open(values);
        List<Element> rows = new ArrayList<>();
        for (String name : names.get().split(", ")) {
            var type = MobType.valueOf(name.toUpperCase(Locale.ROOT));
            String advice = type.enchant().orElse("No enchantment");
            rows.add(open.contains(type) ? Ui.row(name, advice + " · new") : Ui.row(name, advice));
        }
        return Ui.card(Ui.header(target == null ? values.get(MobHealth.TARGET_NAME).orElse("Mob types") : target), rows);
    }
}
