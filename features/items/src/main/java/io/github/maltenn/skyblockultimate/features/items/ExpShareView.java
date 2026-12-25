package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.AttributeLevels;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.features.items.ExpShareReading.Pet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

record ExpShareView(List<Row> rows, List<String> missing, boolean kuudra) {
    enum State { EARNING, OFF, WAITING, ACTIVE, MAXED }
    record Row(Pet pet, State state, int tenths) {}

    static Optional<Integer> bonus(Optional<AttributeLevels> table) {
        return table.flatMap(levels -> {
            for (var level : levels.byShard().values()) {
                if (level.name().equalsIgnoreCase("Why Not More")) return Optional.of(level.enabled() ? level.level() : 0);
            }
            return levels.complete() ? Optional.of(0) : Optional.empty();
        });
    }

    static ExpShareView of(ExpShareReading data, Optional<Boolean> diana, Optional<Integer> attribute,
                           String name, long level, String rarity) {
        List<String> missing = new ArrayList<>();
        int base = 0;
        if (data.taming() < 0) missing.add("Open Your Skills to add Taming");
        else base += data.taming() * 2;
        if (diana.isEmpty()) missing.add("Mayor not known yet");
        else if (diana.get()) base += 100;
        if (attribute.isEmpty()) missing.add("Open Attributes to add Why Not More");
        else base += attribute.get() * 10;

        List<Pet> matches = data.pets().stream().filter(p -> p.name().equalsIgnoreCase(name)
                && p.level() == level && p.tier().filter(t -> t.name().equalsIgnoreCase(rarity)).isPresent()).toList();
        List<Row> rows = new ArrayList<>();
        for (Pet pet : data.pets()) {
            State state;
            if (pet.slot() > 30 && diana.isEmpty()) state = State.WAITING;
            else if (pet.slot() > 30 && !diana.orElseThrow()) state = State.OFF;
            else if (matches.size() == 1 && matches.getFirst() == pet) state = State.ACTIVE;
            else if (pet.maxed()) state = State.MAXED;
            else state = State.EARNING;
            rows.add(new Row(pet, state, base + (pet.boosted() ? 150 : 0)));
        }
        return new ExpShareView(List.copyOf(rows), List.copyOf(missing), data.kuudra());
    }

    String rate(int tenths) {
        if (tenths == 0 && !missing.isEmpty()) return "";
        return (missing.isEmpty() ? "" : "at least ") + (tenths % 10 == 0 ? Integer.toString(tenths / 10) : Double.toString(tenths / 10.0))
                + "%";
    }

    Element card(boolean menu, boolean details) {
        List<Element> lines = new ArrayList<>();
        boolean rates = false;
        for (Row row : rows) {
            if (!menu && row.state != State.EARNING && !details) continue;
            Pet pet = row.pet;
            String status = switch (row.state) {
                case OFF -> "Off until Diana";
                case WAITING -> "Mayor unknown";
                case ACTIVE -> "Active pet";
                case MAXED -> menu ? rate(row.tenths) : "Maxed";
                case EARNING -> rate(row.tenths);
            };
            lines.add(Ui.row(pet.name() + " " + pet.level(), status,
                    row.state == State.EARNING ? Tone.ACCENT : Tone.NEUTRAL));
            rates |= row.state == State.EARNING || menu && row.state == State.MAXED;
            if (!menu) continue;
            if (row.state == State.MAXED) lines.add(Ui.value(pet.name() + " is maxed, slot wasted", Tone.WARNING));
            if (row.state == State.EARNING && !pet.boosted()) {
                lines.add(Ui.value(pet.name() + " lacks Exp Share (+15%)"));
            }
        }
        if (rates && (menu || details)) missing.forEach(hint -> lines.add(Ui.value(hint)));
        if (menu && kuudra) lines.add(Ui.value("Kuudra shares on its own, Crimson Isle only"));
        return lines.isEmpty() ? Element.EMPTY : Ui.card(Ui.header("Exp Share"), lines);
    }
}
