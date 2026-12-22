package io.github.maltenn.skyblockultimate.features.items;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.Bid;
import io.github.maltenn.skyblockultimate.features.items.DarkAuctionBook.History;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

final class DarkAuctionCodec {
    private DarkAuctionCodec() {}

    static String encode(History history) {
        var out = new StringJoiner("\n").add("da1");
        history.rows.forEach((item, row) -> {
            var fields = new StringJoiner("\t").add(URLEncoder.encode(item, UTF_8))
                    .add(Long.toString(row.unsold())).add(Integer.toString(row.bids().size()));
            for (Bid bid : row.bids()) fields.add(Long.toString(bid.at())).add(Long.toString(bid.coins()));
            out.add(fields.toString());
        });
        return out.toString();
    }

    static History decode(String label) {
        var history = new History();
        String[] lines = label.split("\n");
        if (lines.length == 0 || !lines[0].equals("da1")) return history;
        for (int i = 1; i < lines.length; i++) {
            String[] fields = lines[i].split("\t", -1);
            if (fields.length < 3) continue;
            try {
                String item = URLDecoder.decode(fields[0], UTF_8);
                long unsold = Long.parseLong(fields[1]);
                int size = Integer.parseInt(fields[2]);
                if (item.isBlank() || unsold < 0 || size < 0 || size > 20 || fields.length != 3 + size * 2) continue;
                var bids = new ArrayList<Bid>();
                for (int j = 3; j < fields.length; j += 2) {
                    long time = Long.parseLong(fields[j]);
                    long coins = Long.parseLong(fields[j + 1]);
                    if (time < 0 || coins <= 0) throw new IllegalArgumentException();
                    bids.add(new Bid(time, coins));
                }
                history.put(item, new History.Row(unsold, List.copyOf(bids)));
            } catch (IllegalArgumentException damaged) {
                // A damaged name or amount only invalidates this item.
            }
        }
        return history;
    }
}
