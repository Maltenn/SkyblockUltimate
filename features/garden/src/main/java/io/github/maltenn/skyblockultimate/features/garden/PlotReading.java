package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SidebarChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/** Keep Configure Plots and learned names in the original save, whoever needs them. */
final class PlotReading implements Feature {
    private Tracker tracker;
    private ValuePublisher<PlotBook.Plots> plots;
    private ValuePublisher<Long> unlocked;
    private PlayerPosition position;
    private Mobs mobs;
    private PlotBook book;

    PlotBook book() {
        return book;
    }

    @Override
    public void activate(FeatureContext ctx) {
        var values = ctx.service(Values.class);
        tracker = ctx.service(Trackers.class).tracker(Id.of("garden.plots"));
        position = ctx.service(PlayerPosition.class);
        mobs = ctx.service(Mobs.class);
        unlocked = ctx.own(values.publish(PlotBorders.UNLOCKED));
        plots = ctx.own(values.publish(PlotBorders.PLOTS));
        profile();
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> profile()));
        ctx.on(MenuChanged.class, e -> e.menu().ifPresent(menu -> {
            if (!values.get(SkyblockValues.GUEST).orElse(false) && book.readMenu(menu.title(), menu.items())) save();
        }));
        ctx.on(SidebarChanged.class, e -> {
            // On another player's Garden the sidebar has that player's plot names.
            if (values.get(SkyblockValues.GUEST).orElse(false)) return;
            var match = SprayPatterns.PLOT.compiled().matcher(values.get(SkyblockValues.AREA).orElse(""));
            if (!match.matches()) return;
            Vec3 player = feet();
            if (player == null) return;
            long before = book.version();
            book.learnHere(match.group("plot").strip(), player.x(), player.z());
            if (book.version() != before) save();
        });
    }

    private void profile() {
        book = new PlotBook();
        book.load(tracker::label);
        updateCount();
        plots.set(book.plots());
    }

    private void save() {
        book.save(tracker::setLabel, tracker::removeLabel);
        updateCount();
        plots.set(book.plots());
    }

    private void updateCount() {
        long count = book.open();
        if (count < 0) unlocked.clear();
        else unlocked.set(count);
    }

    private Vec3 feet() {
        var feet = position.feet();
        return feet.isPresent() ? feet.get() : mobs.player().orElse(null);
    }

}
