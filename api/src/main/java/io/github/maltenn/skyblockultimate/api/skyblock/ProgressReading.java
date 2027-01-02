package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress.Collection;
import io.github.maltenn.skyblockultimate.api.text.ChatPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextMatch;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.TreeMap;
import java.util.TreeSet;

/** Reads {@link PlayerProgress} from the Collections and Slayer menus and from chat, and remembers it per profile. */
@Experimental
public final class ProgressReading implements Feature {
    public static final SharedReading<ProgressReading> READING = new SharedReading<>(ProgressReading::new);

    private final TreeMap<String, Collection> collections = new TreeMap<>();
    private final TreeSet<String> categories = new TreeSet<>();
    private final TreeMap<String, Integer> slayers = new TreeMap<>();
    private ValuePublisher<PlayerProgress> value;
    private Tracker tracker;
    private String profile;

    @Override
    public void activate(FeatureContext context) {
        var values = context.service(Values.class);
        value = context.own(values.publish(PlayerProgress.VALUE));
        tracker = context.service(Trackers.class).tracker(Id.of("skyblock.progress"));
        identify(values.get(SkyblockValues.PROFILE_ID).orElse(null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> identify(id.orElse(null))));
        context.on(MenuChanged.class, event -> {
            if (event.contentsArrived()) event.menu().ifPresent(this::read);
        });
        var chat = context.service(ChatPatterns.class);
        context.own(chat.on(context.featureId(), SlayerLevelPatterns.LEVEL, this::slayer));
        context.own(chat.on(context.featureId(), SlayerLevelPatterns.UP, this::slayer));
        // The recipe is open from this line on, long before anybody looks at the menu again.
        context.own(chat.on(context.featureId(), PayoutPatterns.COLLECTION_UP, match -> risen(match.group("what"))));
        context.service(SkyblockState.class).menu().ifPresent(this::read);
    }

    private void identify(String id) {
        if (id != null && id.equals(profile)) return;
        profile = id;
        collections.clear();
        categories.clear();
        slayers.clear();
        if (id == null) {
            value.clear();
            return;
        }
        for (String row : tracker.label("collections").orElse("").split("\n")) {
            String[] part = row.split("\t");
            if (part.length == 3) collections.put(part[0], new Collection((int) number(part[1]), number(part[2])));
        }
        for (String category : tracker.label("categories").orElse("").split("\n")) if (!category.isBlank()) categories.add(category);
        for (String row : tracker.label("slayers").orElse("").split("\n")) {
            String[] part = row.split("\t");
            if (part.length == 2) slayers.put(part[0], (int) number(part[1]));
        }
        publish();
    }

    private static long number(String text) {
        try {
            return Math.max(0, Long.parseLong(text));
        } catch (NumberFormatException damaged) {
            return 0; // The next look at the menu brings it back.
        }
    }

    private void read(Menu menu) {
        if (profile == null) return;
        boolean changed = false;
        if (menu.type().equals("slayer")) {
            for (MenuItem item : menu.items()) {
                for (String line : item.lore()) {
                    var match = SlayerLevelPatterns.MENU.compiled().matcher(line.strip());
                    if (match.matches()) changed |= level(match.group("word"), Integer.parseInt(match.group("level")));
                }
            }
        } else {
            for (var entry : CollectionMenus.read(menu, 0)) {
                var now = new Collection(entry.tier(), Math.round(entry.have()));
                changed |= !now.equals(collections.put(entry.name(), now));
            }
            for (var tier : CollectionMenus.tiers(menu).entrySet()) {
                var known = collections.get(tier.getKey());
                if (known != null && known.tier() >= tier.getValue()) continue;
                collections.put(tier.getKey(), new Collection(tier.getValue(), known == null ? 0 : known.amount()));
                changed = true;
            }
            // Slot by slot, a page can still be without its last items. A menu is only believed whole with its last row.
            if (menu.type().equals("collection_category") && menu.item(menu.slots() - 5).isPresent()) {
                changed |= categories.add(menu.titleDetail().orElse(""));
            }
        }
        if (changed) save();
    }

    private void risen(String what) {
        var step = PayoutPatterns.LEVEL_STEP.compiled().matcher(what);
        if (profile == null || !step.matches()) return;
        String to = step.group("to");
        int tier = Character.isDigit(to.charAt(0)) ? (int) number(to) : CollectionProgress.number(to);
        var known = collections.get(step.group("name"));
        if (known != null && known.tier() >= tier) return;
        collections.put(step.group("name"), new Collection(tier, known == null ? 0 : known.amount()));
        save();
    }

    private void slayer(TextMatch match) {
        if (profile != null && level(match.group("word"), (int) match.number("level"))) save();
    }

    private boolean level(String word, int level) {
        return !Integer.valueOf(level).equals(slayers.put(word, level));
    }

    private void save() {
        var rows = new StringBuilder();
        collections.forEach((name, now) -> rows.append(name).append('\t').append(now.tier()).append('\t').append(now.amount()).append('\n'));
        tracker.setLabel("collections", rows.toString());
        tracker.setLabel("categories", String.join("\n", categories));
        var levels = new StringBuilder();
        slayers.forEach((word, level) -> levels.append(word).append('\t').append(level).append('\n'));
        tracker.setLabel("slayers", levels.toString());
        publish();
    }

    private void publish() {
        value.set(new PlayerProgress(collections, categories, slayers));
    }
}
