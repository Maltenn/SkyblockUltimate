package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.util.ArrayList;
import java.util.StringJoiner;
import java.util.stream.Collectors;

final class PartyFinderPanel {
    static Element render(PartyListing party, PartyVerdict verdict, OwnClasses own, Settings settings,
            ValueReader values) {
        var rows = new ArrayList<Element>();
        long minimum = settings.get(PartyFinder.MIN_LEVEL);
        // The game's own tooltip beside this names everybody: only who is too low or known gets a line here.
        for (var member : party.members()) {
            var role = member.role();
            String known = PlayedBefore.known(values, member.player());
            if (member.level() < minimum || !known.isEmpty()) rows.add(Ui.row(member.player(), Span.of(role.display, ColorRef.rgb(role.tint & 0xFFFFFF)),
                    Span.of(" " + member.level(), (member.level() < minimum ? Tone.WARNING : Tone.NEUTRAL).text())));
            if (!known.isEmpty()) rows.add(Ui.line(known));
        }
        if (verdict.copies() > 0) {
            rows.add(Ui.chip((verdict.copies() + 1) + "× " + own.selected().orElseThrow().display + " with you", Tone.WARNING));
        }
        if (!verdict.missing().isEmpty() && !party.members().isEmpty()) {
            rows.add(Ui.chip("Missing " + verdict.missing().stream()
                    .map(cls -> cls.display).collect(Collectors.joining(" · ")), Tone.NEUTRAL));
        }
        var requirements = new StringJoiner(" · ");
        if (party.classMinimum() > 0) {
            String check = verdict.ownLevel() < 0 ? "" : verdict.ownLevel() >= party.classMinimum() ? " ✓" : " ✗";
            requirements.add("Class " + party.classMinimum() + check);
        }
        if (party.dungeonMinimum() > 0) {
            requirements.add("Catacombs " + party.dungeonMinimum() + (own.catacombs() < 0 ? ""
                    : own.catacombs() >= party.dungeonMinimum() ? " ✓" : " ✗"));
        }
        if (requirements.length() > 0) rows.add(Ui.line(requirements.toString()));
        if (!party.blocked().isEmpty()) rows.add(Ui.chip(party.blocked(), Tone.DANGER));
        String missing = NextFloor.locked(party, values);
        if (!missing.isEmpty()) rows.add(Ui.line(missing));
        String gear = settings.get(NextFloor.GEAR) ? values.get(GearNotes.KEY).map(notes -> notes.of(party.floor())).orElse("") : "";
        if (!gear.isEmpty()) rows.add(Ui.chip(gear, Tone.WARNING));
        if (party.carry() && settings.get(PartyFinder.CARRIES)) rows.add(Ui.chip("Carry", Tone.WARNING));
        if (party.nonPug() && settings.get(PartyFinder.NON_PUG)) rows.add(Ui.chip("Fixed group", Tone.NEUTRAL));
        // The leader is one of the rows, so the title is the floor; a listing without its members keeps the name.
        boolean listed = party.members().stream().anyMatch(member -> member.player().equalsIgnoreCase(party.leader()));
        return Ui.card(listed ? Ui.header(party.floor(), Ui.value(party.members().size() + "/5"))
                : Ui.header(party.leader(), Ui.value(party.floor())), rows);
    }
}
