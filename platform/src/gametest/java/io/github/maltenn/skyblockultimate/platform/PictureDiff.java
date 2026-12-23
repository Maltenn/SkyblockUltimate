package io.github.maltenn.skyblockultimate.platform;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Compares two settings from two pictures each, taken in the order a, b, b, a. A pixel counts only when both
 * pictures of one setting are brighter (or darker) in a colour than both of the other by more than {@code STEP}.
 * The same test on the pairs a+b against b+a, which hold each setting once, says how much of that is chance or drift.
 */
final class PictureDiff {
    /** Steps of 255. */
    static final int STEP = 8;

    /** Connected pixels that differ, with the corner and size of the box around them. */
    record Area(int pixels, int x, int y, int width, int height) {
        @Override
        public String toString() {
            return pixels + " px at " + x + "," + y + " (" + width + "x" + height + ")";
        }
    }

    /** What differs, the largest area first. */
    record Changes(int pixels, int strongest, List<Area> areas, boolean[] where) {
        int largest() {
            return areas.isEmpty() ? 0 : areas.getFirst().pixels();
        }

        @Override
        public String toString() {
            return pixels + " px in " + areas.size() + " areas" + (areas.isEmpty() ? ""
                    : ", strongest " + strongest + ", largest " + areas.subList(0, Math.min(5, areas.size())));
        }
    }

    /** @param sameA pixels that differ at all between the two pictures of setting a, and by how much at most */
    record Result(Changes changes, Changes chance, String sameA, String sameB) {
        /** An edge dot of a smaller model grows to a few pixels when a pack smooths and sharpens the picture. */
        private static final int DOT = 12;
        private static final int DOTS = 20;

        private static boolean small(Changes changes) {
            return changes.largest() <= DOT && changes.areas().size() <= DOTS;
        }

        /** False when pictures of the same settings differ as much as a fault would: then nothing can be said. */
        boolean possible() {
            return small(chance);
        }

        boolean same() {
            return small(changes);
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "changed %s; by chance %s; same setting twice: %s and %s",
                    changes, chance, sameA, sameB);
        }
    }

    private PictureDiff() {
    }

    static Result between(BufferedImage a1, BufferedImage b1, BufferedImage b2, BufferedImage a2) {
        int width = a1.getWidth();
        int[][] pixels = {read(a1), read(b1), read(b2), read(a2)};
        return new Result(changes(pixels[0], pixels[3], pixels[1], pixels[2], width),
                changes(pixels[0], pixels[1], pixels[3], pixels[2], width), same(pixels[0], pixels[3]),
                same(pixels[1], pixels[2]));
    }

    /** The share of pixels that differ between two pictures, for scenes that must look nothing alike. */
    static double share(BufferedImage a, BufferedImage b) {
        int[] one = read(a);
        int[] two = read(b);
        int changed = 0;
        for (int i = 0; i < one.length; i++) if (step(one[i], two[i]) > STEP) changed++;
        return changed / (double) one.length;
    }

    /** The first picture darkened, with what changed in red and a yellow box around each of the largest areas. */
    static BufferedImage picture(BufferedImage of, Changes changes) {
        int width = of.getWidth();
        int height = of.getHeight();
        BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = read(of);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = changes.where()[i] ? 0xFF2020 : pixels[i] >> 2 & 0x3F3F3F;
        }
        picture.setRGB(0, 0, width, height, pixels, 0, width);
        var graphics = picture.createGraphics();
        graphics.setColor(java.awt.Color.YELLOW);
        for (Area area : changes.areas().subList(0, Math.min(20, changes.areas().size()))) {
            graphics.drawRect(area.x() - 4, area.y() - 4, area.width() + 7, area.height() + 7);
        }
        graphics.dispose();
        return picture;
    }

    private static int[] read(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static int step(int a, int b) {
        int most = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            most = Math.max(most, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        }
        return most;
    }

    private static String same(int[] one, int[] two) {
        int changed = 0;
        int most = 0;
        for (int i = 0; i < one.length; i++) {
            int step = step(one[i], two[i]);
            if (step > 0) changed++;
            most = Math.max(most, step);
        }
        return changed + " px by up to " + most;
    }

    private static Changes changes(int[] a1, int[] a2, int[] b1, int[] b2, int width) {
        boolean[] where = new boolean[a1.length];
        int count = 0;
        int strongest = 0;
        for (int i = 0; i < a1.length; i++) {
            int gap = 0;
            for (int shift = 0; shift < 24; shift += 8) {
                int one = a1[i] >> shift & 255;
                int two = a2[i] >> shift & 255;
                int three = b1[i] >> shift & 255;
                int four = b2[i] >> shift & 255;
                gap = Math.max(gap, Math.max(Math.min(one, two) - Math.max(three, four),
                        Math.min(three, four) - Math.max(one, two)));
            }
            if (gap <= STEP) continue;
            where[i] = true;
            count++;
            strongest = Math.max(strongest, gap);
        }
        return new Changes(count, strongest, areas(where, width), where);
    }

    private static List<Area> areas(boolean[] where, int width) {
        boolean[] open = where.clone();
        int[] todo = new int[where.length];
        List<Area> areas = new ArrayList<>();
        for (int start = 0; start < open.length; start++) {
            if (!open[start]) continue;
            open[start] = false;
            int size = 0;
            int end = 0;
            todo[end++] = start;
            int left = width;
            int right = 0;
            int top = Integer.MAX_VALUE;
            int bottom = 0;
            while (size < end) {
                int at = todo[size++];
                int x = at % width;
                int y = at / width;
                left = Math.min(left, x);
                right = Math.max(right, x);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
                for (int ny = Math.max(0, y - 1); ny <= y + 1 && ny * width < open.length; ny++) {
                    for (int nx = Math.max(0, x - 1); nx <= Math.min(width - 1, x + 1); nx++) {
                        int next = ny * width + nx;
                        if (!open[next]) continue;
                        open[next] = false;
                        todo[end++] = next;
                    }
                }
            }
            areas.add(new Area(size, left, top, right - left + 1, bottom - top + 1));
        }
        areas.sort(Comparator.comparingInt(Area::pixels).reversed());
        return areas;
    }
}
