package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.ArrayList;

/**
 * Where the most SkyBlock XP is still open (roadmap 4.6): one list over all categories beside Ways to Level Up,
 * where the game shows it in seven long tooltips. Only Hypixel's own numbers, no advice.
 */
@RegisterFeature(id = "everyday.level_tasks")
public final class LevelTasks implements Feature {
    private static final String ID = "everyday.level_tasks";
    public static final Setting<Long> ROWS = Setting.wholeNumber(ID + ".rows", 8, 3, 20);

    private Settings settings;
    private MenuPanels panels;
    private String title;
    private Element panel = Element.EMPTY;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        panels = context.service(MenuPanels.class);
        var state = context.service(SkyblockState.class);
        context.own(panels.add(context.featureId(), contents ->
                contents.menu().filter(menu -> menu.title().equals(title)).isPresent() ? panel : Element.EMPTY));
        context.on(MenuChanged.class, event -> {
            if (event.menu().isEmpty()) title = null;
            else if (event.contentsArrived()) read(event.menu().get());
        });
        context.own(settings.onChange(ROWS, ignored -> state.menu().ifPresent(this::read)));
        state.menu().ifPresent(this::read);
    }

    private void read(Menu menu) {
        title = null;
        if (!LevelTasksPatterns.TITLE.compiled().matcher(menu.title()).matches()) return;
        var read = LevelTasksRead.read(menu);
        if (read.need() == 0) return;
        title = menu.title();
        var rows = new ArrayList<Element>();
        int max = Ui.shown(read.tasks().size(), settings.get(ROWS).intValue());
        read.tasks().stream().limit(max).forEach(task ->
                rows.add(Ui.row(task.name(), Format.signed(task.left()))));
        if (read.tasks().size() > max) rows.add(Ui.hint("+" + (read.tasks().size() - max) + " more"));
        panel = Ui.card(Ui.header("XP left", Ui.value(Format.signed(read.need() - read.have()).substring(1))), rows);
        panels.refresh();
    }
}
