package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Less clutter while farming towards a slayer boss: no names over unhurt quest mobs. */
@RegisterFeature(id = "combat.quest_cleanup", islands = {"hub", "spiders_den", "combat_1", "crimson_isle",
        "the_park", "foraging_1", "the_end", "combat_3", "the_rift", "rift"}, enabledByDefault = false)
public final class SlayerQuestCleanup implements Feature {
    private static final String PREFIX = "combat.quest_cleanup.";
    public static final Setting<Boolean> FULL_NAMES = Setting.toggle(PREFIX + "full_names", true);

    private Settings settings;
    private Values values;
    private Mobs mobs;
    private PlayerPosition player;
    private MobLines lines;
    private NameTagText.Handle tags;
    private Map<Integer, String> hidden = Map.of();
    private final Map<String, Boolean> known = new HashMap<>();
    private SlayerLevels knownFor;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        mobs = context.service(Mobs.class);
        player = context.service(PlayerPosition.class);
        lines = new MobLines(context.service(Trackers.class).tracker(Id.of("slayer_mobs"))::label);
        hidden = Map.of();
        known.clear();
        context.own(mobs.need());
        tags = context.own(context.service(NameTagText.class).add(context.featureId(), tag -> MobTags.hide(hidden, tag)));
        context.on(MobsUpdated.class, event -> update());
        // Your own kills teach which mobs count for a quest.
        context.on(KillCredited.class, event -> known.clear());
        context.own(values.observe(SlayerTracker.BOSS, ignored -> update()));
        context.own(settings.onChange(FULL_NAMES, ignored -> update()));
        update();
    }

    private void update() {
        names(SlayerAreas.quest(values.get(SlayerTracker.BOSS).orElse(""), values.get(SkyblockValues.ISLAND).orElse("")),
                mobs.nearby());
    }

    private void names(SlayerLevels quest, List<Mob> near) {
        Map<Integer, String> next = Map.of();
        if (quest != null && settings.get(FULL_NAMES)) {
            int aimed = MobTags.aimed(player, near);
            next = MobTags.of(near, mobs.nameTags(), mob -> mob.id() != aimed && unhurt(mob)
                    && ofQuest(quest, mob.name()));
        }
        if (next.equals(hidden)) return;
        hidden = next;
        tags.refresh();
    }

    /** A crowd has few names, and reading one is the costly part: each is read once until a kill teaches more. */
    private boolean ofQuest(SlayerLevels quest, String name) {
        if (quest != knownFor || known.size() > 256) {
            known.clear();
            knownFor = quest;
        }
        Boolean is = known.get(name);
        if (is == null) {
            is = lines.lines(name).contains(quest);
            known.put(name, is);
        }
        return is;
    }

    private static boolean unhurt(Mob mob) {
        return !mob.boss() && mob.spawnedBy().isEmpty() && mob.health().isPresent() && mob.maxHealth().isPresent()
                && mob.health().getAsLong() == mob.maxHealth().getAsLong();
    }
}
