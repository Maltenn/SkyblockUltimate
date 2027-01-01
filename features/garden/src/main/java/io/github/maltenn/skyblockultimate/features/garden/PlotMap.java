package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.ItemTip;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.State;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PanelPart;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Align;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.PlotMapCard.Tile;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The Garden's plots beside the player's own inventory. It only draws what the other plot features know
 * (names, icons and locks from Configure Plots, pests from the tab list, running sprays). One click asks
 * the platform for one teleport.
 */
@RegisterFeature(id = "garden.plot_map", islands = {"garden"}, ownOnly = true)
public final class PlotMap implements Feature {
    public static final Setting<Boolean> CLICK = Setting.toggle("garden.plot_map.click", true);
    /** Desk, spawn and set spawn below the map, and Phillip while a full vacuum waits for him. */
    public static final Setting<Boolean> BUTTONS = Setting.toggle("garden.plot_map.buttons", true);
    private static final long SURE_MILLIS = 3_000;
    /** Skysoft PestHelper.kt sends the same command and the same word for the Barn. */
    private static final String COMMAND = "tptoplot ";

    private final Map<Element, Tile> parts = new IdentityHashMap<>();
    private final Map<Element, PanelPart> buttons = new IdentityHashMap<>();
    private MenuPanels panels;
    /** Until when the next click sets the spawn. The first one only asks. */
    private long sure;
    private Values values;
    private Settings settings;
    private InstantSource clock;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.PLOTS.join(context);
        GardenReadings.PESTS.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        panels = context.service(MenuPanels.class);
        context.own(settings.onChange(BUTTONS, ignored -> panels.refresh()));
        context.own(panels.add(context.featureId(), this::panel, this::part));
    }

    private Element panel(MenuContents contents) {
        parts.clear();
        buttons.clear();
        if (contents.menu().isPresent()) return Element.EMPTY;
        var tiles = PlotMapCard.tiles(
                values.get(PlotBorders.PLOTS).orElseGet(() -> new PlotBook().plots()),
                values.get(PestFinder.ROUTE).map(PestFinder.Route::plots).orElse(null),
                PlotCounts.parse(values.get(Pests.PLOTS).orElse("")),
                values.get(Sprays.RUNNING).map(Sprays.Running::plots).orElse(Map.of()),
                here(values), clock.instant());
        return PlotMapCard.build(tiles, values.get(Pests.ALIVE).orElse(0L), parts, buttons());
    }

    private List<Element> buttons() {
        if (!settings.get(BUTTONS) || !settings.get(CLICK)) return List.of();
        var rows = new ArrayList<Element>();
        // Commands as in Skyblocker GardenPlotsWidget.java and SkyHanni HypixelCommands.kt.
        rows.add(new Element.Flow(true, List.of(
                button("desk", "Desk", "desk", Tone.NEUTRAL, "Open the Configure Plots desk"),
                button("spawn", "Spawn", "warp garden", Tone.NEUTRAL, "Warp to your Garden spawn")), 2, Align.CENTER));
        rows.add(clock.millis() < sure ? button("set_spawn", "Click again", "setspawn", Tone.WARNING, "Spawn here from now on")
                : ask());
        if (values.get(VacuumTracker.READY).orElse(false)) {
            rows.add(button("phillip", "Call Phillip", "call phillip", Tone.SUCCESS, "Your vacuum is full enough to hand in"));
        }
        return rows;
    }

    private Element button(String id, String label, String command, Tone tone, String tip) {
        var chip = Ui.chip(label, tone);
        buttons.put(chip, new PanelPart(tip(label, tip), Optional.of(new MenuButton("garden_" + id, label,
                "minecraft:paper", command, State.NORMAL, false))));
        return chip;
    }

    private Element ask() {
        var chip = Ui.chip("Set spawn", Tone.NEUTRAL);
        buttons.put(chip, new PanelPart(tip("Set spawn", "Spawn where you stand now"), Optional.empty(), Optional.of(() -> {
            sure = clock.millis() + SURE_MILLIS;
            panels.refresh();
        })));
        return chip;
    }

    private static Optional<ItemTip> tip(String name, String line) {
        return Optional.of(new ItemTip("minecraft:paper", name, List.of("§7" + line)));
    }

    /** The plot the sidebar names, else the one the position lies in, else {@code barn} or nothing. */
    static String here(Values values) {
        String area = values.get(SkyblockValues.AREA).orElse("");
        var match = SprayPatterns.PLOT.compiled().matcher(area);
        if (match.matches()) return match.group("plot").strip();
        if (PestWarpChoice.normalize(area).equals("barn")) return "barn";
        return values.get(PlotBorders.NAME).orElse("");
    }

    private Optional<PanelPart> part(Element element) {
        var button = buttons.get(element);
        if (button != null) return Optional.of(button);
        var tile = parts.get(element);
        if (tile == null) return Optional.empty();
        return Optional.of(new PanelPart(Optional.of(new ItemTip(tile.icon(), tile.title(), tile.lore())),
                settings.get(CLICK) ? button(tile) : Optional.empty()));
    }

    static Optional<MenuButton> button(Tile tile) {
        if (tile.locked() || !PestWarpChoice.usable(tile.name())) return Optional.empty();
        return Optional.of(new MenuButton("plot_" + tile.number(), "Teleport", tile.icon(), COMMAND + tile.name(),
                State.NORMAL, false));
    }
}
