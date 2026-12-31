package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;
import java.util.HashMap;
import java.util.Map;

/**
 * The level and XP of every skill, kept per profile, with the levels others ask for ({@code skill.mining.level} and the
 * like) as soon as they are known. Reforge advice, attributes, shards, the profile viewer and the level tasks ask for them,
 * so they do not depend on the skill tracker's switch.
 */
public final class SkillReading implements Feature {
    public static final SharedReading<SkillReading> READING = new SharedReading<>(SkillReading::new);
    static final Id LEVELS = Id.of("skill_levels");
    private static final String WIDGET = "Skills";

    private SkillBook book;
    private SkillXpGained last;
    /** What fights and what other modules look up. */
    private static final Map<String, ValueKey<Long>> SHARED = Map.of("Mining", ValueKey.of("skill.mining.level", Long.class),
            "Hunting", ValueKey.of("skill.hunting.level", Long.class), "Combat", ValueKey.of("skill.combat.level", Long.class),
            "Foraging", ValueKey.of("skill.foraging.level", Long.class), "Enchanting", ValueKey.of("skill.enchanting.level", Long.class),
            "Alchemy", ValueKey.of("skill.alchemy.level", Long.class), "Fishing", ValueKey.of("skill.fishing.level", Long.class));
    private final Map<String, ValuePublisher<Long>> levels = new HashMap<>();

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        book = new SkillBook(context.service(Trackers.class).tracker(LEVELS));
        SHARED.forEach((skill, key) -> levels.put(skill, context.own(values.publish(key))));
        context.on(SkillXpGained.class, this::gained);
        context.on(MenuChanged.class, e -> e.menu().filter(menu -> menu.type().equals("your_skills")).ifPresent(menu -> {
            for (var item : menu.items()) SkillXp.menu(item).ifPresent(book::read);
            publish();
        }));
        context.on(TabWidgetChanged.class, e -> e.widget().filter(widget -> widget.name().equals(WIDGET)).ifPresent(this::tab));
        // The tab list comes before the id of a new profile and does not repeat itself.
        SkyblockState state = context.service(SkyblockState.class);
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> id.ifPresent(ignored ->
                state.tabList().widget(WIDGET).ifPresentOrElse(this::tab, this::publish))));
        context.scheduler().every(100, this::publish);
        publish(); // what an earlier session or island already read
    }

    private void tab(TabWidget widget) {
        for (String line : widget.lines()) SkillXp.tab(line).ifPresent(book::read);
        publish();
    }

    /** Counts a gain once, whoever hears of it first: the skill tracker needs it in the book before it goes on. */
    void gained(SkillXpGained event) {
        if (event == last) return;
        last = event;
        if (!SkillBook.covers(event.skill())) return;
        book.gained(event);
        publish();
    }

    private void publish() {
        levels.forEach((skill, publisher) -> level(publisher, skill));
    }

    private void level(ValuePublisher<Long> publisher, String skill) {
        int level = book.level(skill);
        if (level < 0) publisher.clear();
        else publisher.set((long) level);
    }
}
