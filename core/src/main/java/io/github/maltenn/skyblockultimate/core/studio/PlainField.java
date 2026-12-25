package io.github.maltenn.skyblockultimate.core.studio;

import io.github.maltenn.skyblockultimate.core.ui.widget.TextEditState;
import io.github.maltenn.skyblockultimate.core.ui.widget.TextField;
import java.util.function.Consumer;

/** A text field that says when the player leaves it. */
final class PlainField extends TextField {
    private final String label;
    private final Runnable left;

    /** @param example shown while the field is empty */
    PlainField(String label, String example, String text, int most, Consumer<String> onChange, Runnable left) {
        super(example, state(text, most), onChange);
        this.label = label;
        this.left = left;
    }

    PlainField numbers(boolean value) {
        if (value) number();
        return this;
    }

    private static TextEditState state(String text, int most) {
        var state = new TextEditState(most, cp -> cp >= 32 && cp != 127);
        state.setText(text);
        return state;
    }

    @Override
    public String label() {
        return label;
    }

    @Override
    protected void onBlur() {
        left.run();
    }
}
