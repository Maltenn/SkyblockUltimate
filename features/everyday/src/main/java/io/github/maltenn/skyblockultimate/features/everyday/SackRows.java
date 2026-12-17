package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.ChatReceived;
import io.github.maltenn.skyblockultimate.api.skyblock.SackPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

record SackRows(List<Row> rows, boolean incomplete) {
    record Row(String name, long delta) {}

    static SackRows parse(ChatReceived chat, Function<TextPattern, Pattern> compiled) {
        if (!compiled.apply(SackPatterns.SUMMARY).matcher(chat.text()).matches()) {
            return new SackRows(List.of(), false);
        }
        List<Row> rows = new ArrayList<>();
        boolean incomplete = false;
        for (String part : chat.hover()) {
            for (String line : part.split("\n")) {
                var match = compiled.apply(SackPatterns.ROW).matcher(line);
                if (match.matches()) {
                    rows.add(new Row(match.group("item"), Long.parseLong(match.group("delta").replace(",", ""))));
                } else if (compiled.apply(SackPatterns.MORE).matcher(line).matches()
                        || !line.isBlank() && !compiled.apply(SackPatterns.HEADER).matcher(line).matches()) {
                    incomplete = true;
                }
            }
        }
        return new SackRows(List.copyOf(rows), incomplete || rows.isEmpty());
    }
}
