package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/** Only complete bursts from this player's observations go into settings. */
final class BerberisBook {
    static final int FIELDS = 8;
    static final int SPOTS = 40;

    record Order(List<Vec3> spots, boolean confirmed) {
        Order {
            spots = List.copyOf(spots);
        }
    }

    private BerberisBook() {}

    static String encode(List<Order> orders) {
        var text = new StringJoiner("|");
        int count = 0;
        for (var order : orders) {
            if (order.spots().size() < 3 || order.spots().size() > SPOTS) continue;
            if (++count > FIELDS) break;
            var field = new StringJoiner(";");
            for (var p : order.spots()) {
                field.add((int) p.x() + "," + (int) p.y() + "," + (int) p.z());
            }
            text.add(field.toString() + (order.confirmed() ? "!" : ""));
        }
        return text.toString();
    }

    static List<Order> decode(String text) {
        var orders = new ArrayList<Order>();
        for (String entry : text.split("[|]")) {
            if (orders.size() == FIELDS) break;
            boolean confirmed = entry.endsWith("!");
            String body = confirmed ? entry.substring(0, entry.length() - 1) : entry;
            String[] points = body.split(";", SPOTS + 1);
            if (points.length < 3 || points.length > SPOTS) continue;
            var spots = new ArrayList<Vec3>();
            try {
                for (String point : points) {
                    String[] xyz = point.split(",", 4);
                    if (xyz.length != 3) break;
                    var corner = new Vec3(Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]), Integer.parseInt(xyz[2]));
                    if (spots.contains(corner)) break;
                    spots.add(corner);
                }
                if (spots.size() == points.length) orders.add(new Order(spots, confirmed));
            } catch (NumberFormatException ignored) {
                // A damaged entry does not discard other fields.
            }
        }
        return orders;
    }
}
