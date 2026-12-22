package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.FireSalePatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

record FireSaleRead(OptionalLong count, List<Stock> stocks, Optional<Starts> starts, long unread) {
    record Stock(String item, OptionalLong left, long total) {}
    record Starts(long seconds, int step) {}

    static FireSaleRead read(TabWidget widget) {
        var header = HEADER.compiled().matcher(widget.header());
        OptionalLong count = OptionalLong.empty();
        if (header.matches()) {
            try {
                count = OptionalLong.of(Long.parseLong(header.group("count")));
            } catch (NumberFormatException ignored) {
                // A broken header still leaves usable rows.
            }
        }
        var stocks = new ArrayList<Stock>();
        Optional<Starts> starts = Optional.empty();
        long unread = 0;
        for (String line : widget.lines()) {
            try {
                var stock = STOCK.compiled().matcher(line);
                if (stock.matches()) {
                    var total = new BigDecimal(stock.group("total"))
                            .movePointRight(stock.group("k").isEmpty() ? 0 : 3).longValueExact();
                    String left = stock.group("left").replace(",", "");
                    if (total > 0) {
                        stocks.add(new Stock(stock.group("item"), left.isEmpty() ? OptionalLong.empty()
                                : OptionalLong.of(Long.parseLong(left)), total));
                        continue;
                    }
                }
                var start = STARTS.compiled().matcher(line);
                if (start.matches()) {
                    var time = TIME.compiled().matcher(start.group("time"));
                    if (time.matches()) {
                        long seconds = 0;
                        int step = 0;
                        for (String unit : List.of("days", "hours", "minutes", "seconds")) {
                            String amount = time.group(unit);
                            if (amount == null) continue;
                            step = switch (unit) {
                                case "days" -> 86400;
                                case "hours" -> 3600;
                                case "minutes" -> 60;
                                default -> 1;
                            };
                            seconds = Math.addExact(seconds, Math.multiplyExact(Long.parseLong(amount), step));
                        }
                        if (step > 0) {
                            starts = Optional.of(new Starts(seconds, step));
                            continue;
                        }
                    }
                }
            } catch (NumberFormatException | ArithmeticException ignored) {
                // Invalid amounts are unread, never zero stock.
            }
            unread++;
        }
        return new FireSaleRead(count, List.copyOf(stocks), stocks.isEmpty() ? starts : Optional.empty(), unread);
    }
}
