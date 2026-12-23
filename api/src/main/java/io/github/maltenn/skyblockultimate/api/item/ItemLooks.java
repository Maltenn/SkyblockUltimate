package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Map;

/** Client-thread display overrides for individual SkyBlock stacks. Never changes item facts. */
@Experimental
public interface ItemLooks {
    int LIMIT = 200;

    @Experimental
    enum Glint { NORMAL, ON, OFF }

    /** A negative colour inherits the real name's rarity colour. */
    @Experimental
    record Span(String text, int rgb, boolean bold, boolean italic, boolean underline, boolean strike) {
        public Span {
            if (text.isEmpty() || text.length() > 96 || rgb < -1 || rgb > 0xffffff
                    || text.indexOf('\u00a7') >= 0 || text.codePoints().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Invalid name");
            }
        }
    }

    /** Empty name or model means keep the original. */
    @Experimental
    record Look(List<Span> name, Glint glint, String model) {
        public static final Look ORIGINAL = new Look(List.of(), Glint.NORMAL, "");

        public Look {
            name = List.copyOf(name);
            if (glint == null || model.length() > 128 || name.size() > 48
                    || name.stream().mapToInt(s -> s.text().codePointCount(0, s.text().length())).sum() > 48
                    || !name.isEmpty() && name.stream().allMatch(s -> s.text().isBlank())) {
                throw new IllegalArgumentException("Use 1 to 48 visible characters.");
            }
        }
    }

    /** Saved overrides on this account, least recently seen first. */
    Map<String, Look> saved();

    @Experimental
    interface Handle extends AutoCloseable {
        /** Replace and persist a snapshot. Closing only withdraws it from drawing. */
        void set(Map<String, Look> looks);
        @Override void close();
    }

    Handle show();
    boolean available();
    boolean drawable(String model);
    List<String> suggestModels(String prefix);
}
