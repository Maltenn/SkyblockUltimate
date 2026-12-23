package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

record DeskPestRead(List<Plot> infested, List<Plot> tabOnly, boolean mismatch) {
    record Plot(int slot, String number, String name, int pests) {}

    static Optional<DeskPestRead> read(Menu menu, Set<String> tabPlots) {
        if (!PestFinder.CONFIGURE_MENU.test(menu.title())) return Optional.empty();
        var infested = new ArrayList<Plot>();
        var tabOnly = new ArrayList<Plot>();
        boolean loaded = false;
        var plotName = new LineMatcher(SprayPatterns.MENU_PLOT);
        var pestLine = new LineMatcher(PestFinder.LORE);
        for (var item : menu.items()) {
            int slot = item.slot();
            var number = PlotGrid.number(new PlotGrid.Cell(slot % 9 - 2, slot / 9));
            if (number.isEmpty()) continue;
            var name = plotName.of(item.name());
            if (name == null) continue;
            loaded = true;
            int pests = 0;
            for (String line : item.lore()) {
                var lore = pestLine.of(line.strip());
                if (lore != null) {
                    pests = (int) Math.min(8, GardenTab.number(lore.group("count")).orElse(0));
                    break;
                }
            }
            Plot plot = new Plot(slot, number.get(), name.group("plot").strip(), pests);
            if (pests > 0) infested.add(plot);
            else if (tabPlots.contains(plot.number())) tabOnly.add(plot);
        }
        if (!loaded) return Optional.empty();
        infested.sort(Comparator.comparingInt(Plot::pests).reversed()
                .thenComparingInt(p -> Integer.parseInt(p.number())));
        boolean mismatch = !tabPlots.isEmpty() && (infested.size() != tabPlots.size()
                || infested.stream().anyMatch(p -> !tabPlots.contains(p.number())));
        return Optional.of(new DeskPestRead(List.copyOf(infested), List.copyOf(tabOnly), mismatch));
    }

    int total() {
        return infested.stream().mapToInt(Plot::pests).sum();
    }

    Optional<Plot> top() {
        return infested.stream().findFirst();
    }

    static String label(Plot plot) {
        return plot.number().equals(plot.name()) ? plot.number() : plot.number() + " · " + plot.name();
    }
}
