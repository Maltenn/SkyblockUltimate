package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** @param plots every unlocked or named plot of the page, with or without pests */
record DeskPestRead(List<Plot> infested, List<Plot> tabOnly, boolean mismatch, List<Plot> plots) {
    record Plot(int slot, String number, String name, int pests, boolean pasting) {}

    static Optional<DeskPestRead> read(Menu menu, Set<String> tabPlots) {
        if (!PestFinder.CONFIGURE_MENU.test(menu.title())) return Optional.empty();
        var infested = new ArrayList<Plot>();
        var tabOnly = new ArrayList<Plot>();
        var plots = new ArrayList<Plot>();
        var plotName = new LineMatcher(SprayPatterns.MENU_PLOT);
        var pestLine = new LineMatcher(PestFinder.LORE);
        var pasteLine = new LineMatcher(PlotBook.PASTING);
        for (var item : menu.items()) {
            int slot = item.slot();
            var number = PlotGrid.number(new PlotGrid.Cell(slot % 9 - 2, slot / 9));
            if (number.isEmpty()) continue;
            var name = plotName.of(item.name());
            if (name == null) continue;
            int pests = 0;
            boolean pasting = false;
            for (String line : item.lore()) {
                String text = line.strip();
                var lore = pestLine.of(text);
                if (lore != null && pests == 0) pests = (int) Math.min(8, GardenTab.number(lore.group("count")).orElse(0));
                pasting |= pasteLine.matches(text);
            }
            Plot plot = new Plot(slot, number.get(), name.group("plot").strip(), pests, pasting);
            plots.add(plot);
            if (pests > 0) infested.add(plot);
            else if (tabPlots.contains(plot.number())) tabOnly.add(plot);
        }
        if (plots.isEmpty()) return Optional.empty();
        infested.sort(Comparator.comparingInt(Plot::pests).reversed()
                .thenComparingInt(p -> Integer.parseInt(p.number())));
        boolean mismatch = !tabPlots.isEmpty() && (infested.size() != tabPlots.size()
                || infested.stream().anyMatch(p -> !tabPlots.contains(p.number())));
        return Optional.of(new DeskPestRead(List.copyOf(infested), List.copyOf(tabOnly), mismatch, List.copyOf(plots)));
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
