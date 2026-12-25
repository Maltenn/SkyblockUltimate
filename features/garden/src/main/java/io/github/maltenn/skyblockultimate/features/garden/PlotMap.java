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
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.PlotMapCard.Tile;
import java.time.InstantSource;
import java.util.IdentityHashMap;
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
    /** Skysoft PestHelper.kt sends the same command and the same word for the Barn. */
    private static final String COMMAND = "tptoplot ";

    private final Map<Element, Tile> parts = new IdentityHashMap<>();
    private Values values;
    private Settings settings;
    private InstantSource clock;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.PESTS.join(context);
        values = context.service(Values.class);
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::panel, this::part));
    }

    private Element panel(MenuContents contents) {
        parts.clear();
        if (contents.menu().isPresent()) return Element.EMPTY;
        var tiles = PlotMapCard.tiles(
                values.get(PlotBorders.PLOTS).orElseGet(() -> new PlotBook().plots()),
                values.get(PestFinder.ROUTE).map(PestFinder.Route::plots).orElse(null),
                PlotCounts.parse(values.get(Pests.PLOTS).orElse("")),
                values.get(Sprays.RUNNING).map(Sprays.Running::plots).orElse(Map.of()),
                here(), clock.instant());
        return PlotMapCard.build(tiles, values.get(Pests.ALIVE).orElse(0L), parts);
    }

    /** The plot the sidebar names, else the one the position lies in, else {@code barn} or nothing. */
    private String here() {
        String area = values.get(SkyblockValues.AREA).orElse("");
        var match = SprayPatterns.PLOT.compiled().matcher(area);
        if (match.matches()) return match.group("plot").strip();
        if (PestWarpChoice.normalize(area).equals("barn")) return "barn";
        return values.get(PlotBorders.NAME).orElse("");
    }

    private Optional<PanelPart> part(Element element) {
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
