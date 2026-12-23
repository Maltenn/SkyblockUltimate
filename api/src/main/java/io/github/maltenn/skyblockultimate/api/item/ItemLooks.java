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

    /** Milliseconds per complete trip, including the return for bounce. */
    @Experimental
    record Dye(List<Integer> colors, int millis, boolean bounce) {
        public Dye {
            colors = List.copyOf(colors);
            if (colors.isEmpty() || colors.size() > 6 || colors.stream().anyMatch(c -> c < 0 || c > 0xffffff)
                    || (colors.size() == 1 ? millis != 0 || bounce : millis < 100 || millis > 3600000)) {
                throw new IllegalArgumentException("Use 2-6 colours and 0.1-3600 seconds.");
            }
        }

        public int color(long timeMillis, boolean reducedMotion) {
            if (millis == 0 || reducedMotion) return colors.getFirst();
            int last = colors.size() - 1;
            int steps = bounce ? last * 2 : last + 1;
            long phase = (long) Math.floorMod(timeMillis, millis) * steps;
            int index = (int) (phase / millis);
            int a = colors.get(index > last ? steps - index : index);
            int b = colors.get(bounce && index >= last ? steps - index - 1 : (index + 1) % colors.size());
            int part = (int) (phase % millis);
            int result = 0;
            for (int shift = 0; shift <= 16; shift += 8) {
                int from = (a >> shift) & 255;
                int to = (b >> shift) & 255;
                result |= ((from * (millis - part) + to * part + millis / 2) / millis) << shift;
            }
            return result;
        }
    }

    @Experimental
    record Trim(String material, String pattern) {
        public Trim {
            if (material.isBlank() || pattern.isBlank() || material.length() > 128 || pattern.length() > 128) {
                throw new IllegalArgumentException("Use trim <material> <pattern>.");
            }
        }
    }

    /** Platform checks against the current equipment, registry and catalogue at edit time. */
    @Experimental
    interface Armor {
        boolean supports(String uuid, String slot, String kind);
        boolean trim(Trim trim);
        boolean head(String id);
        List<String> choices(String field, String prefix);
    }

    Armor armor();

    /** Empty name or model means keep the original. */
    @Experimental
    record Look(List<Span> name, Glint glint, String model, Dye dye, Trim trim, String head) {
        public Look(List<Span> name, Glint glint, String model) {
            this(name, glint, model, null, null, "");
        }

        public boolean hasArmor() { return dye != null || trim != null || !head.isEmpty(); }

        public static final Look ORIGINAL = new Look(List.of(), Glint.NORMAL, "");

        public Look {
            if (head == null) head = ""; // Version 1.
            if (head.length() > 128) throw new IllegalArgumentException("Invalid head.");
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
