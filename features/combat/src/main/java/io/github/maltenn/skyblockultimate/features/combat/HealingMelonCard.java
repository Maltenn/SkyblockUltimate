package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.HealingMelon.*;

import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

final class HealingMelonCard {
    private HealingMelonCard() {}

    static Element content(ValueReader values) {
        if (!values.get(LOW).orElse(false)) return Element.EMPTY;
        double hearts = values.get(HEARTS).orElse(0.0);
        double max = values.get(MAX).orElse(0.0);
        if (max <= 0) return Element.EMPTY;
        long count = values.get(MELONS).orElse(0L);
        String amount = values.get(HEAL).map(h -> "+" + h + "❤" + (count > 1 ? " ×" + count : "")).orElse("None");
        return Ui.card(Ui.header("Hearts", Ui.chip(number(hearts) + "/" + number(max), Tone.DANGER)),
                List.of(Ui.meter((float) (hearts / max), Tone.DANGER),
                        Ui.row("Melon", amount, count > 0 ? Tone.SUCCESS : Tone.WARNING)));
    }

    private static String number(double hearts) {
        return BigDecimal.valueOf(hearts).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }
}
