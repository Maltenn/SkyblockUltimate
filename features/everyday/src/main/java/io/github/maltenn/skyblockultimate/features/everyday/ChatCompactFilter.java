package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter;
import io.github.maltenn.skyblockultimate.api.text.ChatFilter.Decision;
import java.util.List;
import java.util.function.Consumer;

final class ChatCompactFilter implements ChatFilter.Filter {
    private final CompactLines lines;
    private final Settings settings;
    private final BestiaryBlock block;
    private final Consumer<String> count;
    private final PayoutFold payouts;
    private String closedBorder;
    private boolean recordedTitle;

    ChatCompactFilter(CompactLines lines, Settings settings, BestiaryBlock block, Consumer<String> count, PayoutFold payouts) {
        this.payouts = payouts;
        this.lines = lines;
        this.settings = settings;
        this.block = block;
        this.count = count;
    }

    @Override
    public Decision decide(String line) {
        return decide(line, List.of());
    }

    @Override
    public Decision decide(String line, List<String> hover) {
        if (!settings.get(ChatCompact.ENABLED)) return Decision.KEEP;
        expire();
        if (block.open()) {
            if (!lines.border(line)) return block.collect(line);
            closedBorder = line;
            return block.close("border");
        }
        var payout = payouts.accept(line);
        if (!payout.keeps()) return payout;
        boolean details = settings.get(ChatCompact.HOVER);
        if (settings.get(ChatCompact.BESTIARY)) {
            var title = lines.bestiaryTitle(line);
            if (title.isPresent()) {
                block.start(title.get(), details);
                return Decision.HIDE;
            }
        }
        if (settings.get(ChatCompact.POTIONS)) {
            var potion = lines.potion(line, settings.get(ChatCompact.POTION_BY));
            if (potion.isPresent()) {
                count.accept("potion");
                return Decision.styled(potion.get(), details ? line + "\nOpen /effects for exact times" : "");
            }
        }
        if (settings.get(ChatCompact.COINS)) {
            var coins = lines.coins(line, settings.get(ChatCompact.COINS_MIN));
            if (coins.isPresent()) {
                count.accept("coins");
                return Decision.styled(coins.get(), details ? line : "");
            }
        }
        return Decision.KEEP;
    }

    // Raw facts can arrive a tick later, including the identical opening separator.
    void recordedTitle() {
        recordedTitle = block.open();
    }

    void recordedBorder(String text) {
        if (recordedTitle && !text.equals(closedBorder)) block.close("other_filter");
        recordedTitle = false;
        closedBorder = null;
    }

    void expire() {
        block.expire();
    }

    void clear() {
        payouts.clear();
        recordedTitle = false;
        closedBorder = null;
        block.close("limit");
    }
}
