package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * The shape of the caves of one lobby: the open space the player walked through or looked across, three
 * squares to a map cell. No block is read, only where the crosshair's line ends, so nothing hidden can show.
 */
final class HollowsTerrain {
    /** Squares per map cell and per side. */
    static final int PART = 3, SIDE = HollowsGrid.SIDE * PART, TOTAL = SIDE * SIDE;
    static final int REACH = 32;
    static final HollowsTerrain NONE = new HollowsTerrain();
    private static final double STEP = (ZoneMap.HIGH - ZoneMap.LOW) / SIDE, EYES = 1.62;
    /** Low two bits: how high the cave lies, 1 to 3. */
    private static final int LEVEL = 3, MAGMA = 4;

    private final byte[] squares = new byte[TOTAL];
    private long version;
    private String written;

    long version() { return version; }

    static int index(double x, double z) { return part(z) * SIDE + part(x); }

    private static int part(double coordinate) {
        return Math.clamp((int) Math.floor((coordinate - ZoneMap.LOW) / STEP), 0, SIDE - 1);
    }

    /** 0 for ground not seen, else 1 (low) to 3 (high). */
    int level(int i) { return squares[i] & LEVEL; }

    boolean magma(int i) { return (squares[i] & MAGMA) != 0; }

    /** The square underfoot and those along the look, up to the block it ends at or {@link #REACH}. */
    void see(Vec3 feet, Look look, Vec3 hit, double floor) {
        int band = feet.y() < floor ? 0 : band(feet.y());
        mark(feet.x(), feet.y(), feet.z(), band, floor);
        if (look == null) return;
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        double dx = -Math.sin(yaw) * Math.cos(pitch), dy = -Math.sin(pitch), dz = Math.cos(yaw) * Math.cos(pitch);
        // Half a block short of what it ends at, which is a wall.
        double far = hit == null ? REACH : Math.min(REACH, hit.distanceTo(feet.add(0, EYES, 0)) - .5);
        for (double d = 3; d <= far; d += 3) {
            mark(feet.x() + dx * d, feet.y() + EYES + dy * d, feet.z() + dz * d, band, floor);
        }
    }

    private static int band(double y) { return y < 105 ? 1 : y < 147 ? 2 : 3; }

    private void mark(double x, double y, double z, int band, double floor) {
        if (!ZoneMap.inside(new Vec3(x, y, z))) return;
        int i = index(x, z);
        // One look keeps the player's own level, which gives calm areas instead of speckles.
        put(i, y < floor ? squares[i] | MAGMA : squares[i] & MAGMA | (band == 0 ? band(y) : band));
    }

    private void put(int i, int value) {
        if (squares[i] == value) return;
        squares[i] = (byte) value;
        version++;
        written = null;
    }

    /** What the other one saw wins. */
    void add(HollowsTerrain newer) {
        for (int i = 0; i < TOTAL; i++) {
            int level = newer.level(i) == 0 ? level(i) : newer.level(i);
            put(i, (squares[i] | newer.squares[i]) & MAGMA | level);
        }
    }

    HollowsTerrain copy() {
        var copy = new HollowsTerrain();
        System.arraycopy(squares, 0, copy.squares, 0, TOTAL);
        copy.version = version;
        return copy;
    }

    /** Empty while nothing was seen. */
    String write() {
        if (written != null) return written;
        if (version == 0) return "";
        var bytes = new ByteArrayOutputStream();
        try (var out = new DeflaterOutputStream(bytes)) {
            out.write(squares);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        written = Base64.getEncoder().withoutPadding().encodeToString(bytes.toByteArray());
        return written;
    }

    /** @throws IllegalArgumentException for anything but a whole picture */
    static HollowsTerrain read(String text) {
        if (text.length() > 16384) throw new IllegalArgumentException("Too long");
        var terrain = new HollowsTerrain();
        try (var in = new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))) {
            byte[] squares = in.readNBytes(TOTAL + 1);
            if (squares.length != TOTAL) throw new IllegalArgumentException("Not a picture");
            for (int i = 0; i < TOTAL; i++) {
                if ((squares[i] & ~(LEVEL | MAGMA)) != 0) throw new IllegalArgumentException("Not a picture");
                terrain.put(i, squares[i]);
            }
        } catch (IOException damaged) {
            throw new IllegalArgumentException("Damaged");
        }
        return terrain;
    }
}
