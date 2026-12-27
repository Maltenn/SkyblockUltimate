package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidgetChanged;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.everyday.profile.SkillXp;

/**
 * The level and XP of every skill, kept per profile, with {@code skill.mining.level} and {@code skill.hunting.level}
 * as soon as they are known. Reforge advice, attributes, shards, the profile viewer and the level tasks ask for them,
 * so they do not depend on the skill tracker's switch.
 */
public final class SkillReading implements Feature {
    public static final SharedReading<SkillReading> READING = new SharedReading<>(SkillReading::new);
    static final Id LEVELS = Id.of("skill_levels");

    private SkillBook book;
    private SkillXpGained last;
    private ValuePublisher<Long> mining, hunting;

    @Override
    public void activate(FeatureContext context) {
        Values values = context.service(Values.class);
        book = new SkillBook(context.service(Trackers.class).tracker(LEVELS));
        mining = context.own(values.publish(SkillTracker.MINING_LEVEL));
        hunting = context.own(values.publish(SkillTracker.HUNTING_LEVEL));
        context.on(SkillXpGained.class, this::gained);
        context.on(MenuChanged.class, e -> e.menu().filter(menu -> menu.type().equals("your_skills")).ifPresent(menu -> {
            for (var item : menu.items()) SkillXp.menu(item).ifPresent(book::read);
            publish();
        }));
        context.on(TabWidgetChanged.class, e -> e.widget().filter(widget -> widget.name().equals("Skills")).ifPresent(widget -> {
            for (String line : widget.lines()) SkillXp.tab(line).ifPresent(book::read);
            publish();
        }));
        context.scheduler().every(100, this::publish);
        publish(); // what an earlier session or island already read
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
        level(mining, "Mining");
        level(hunting, "Hunting");
    }

    private void level(ValuePublisher<Long> publisher, String skill) {
        int level = book.level(skill);
        if (level < 0) publisher.clear();
        else publisher.set((long) level);
    }
}
