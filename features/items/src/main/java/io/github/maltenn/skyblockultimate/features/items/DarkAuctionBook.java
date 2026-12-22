package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One visit. A zero bid means no bids, and a null lot means we missed its name. */
final class DarkAuctionBook {
    record Lot(String item, String key, Long start, Long purse) {}
    record Result(String item, long bid, long at, boolean mine) {
        String display() { return item == null ? "Unknown item" : item; }
    }
    record Bid(long at, long coins) {}

    static final class History {
        record Row(long unsold, List<Bid> bids) {}
        final Map<String, Row> rows = new LinkedHashMap<>();

        void put(String item, Row row) {
            rows.remove(item);
            rows.put(item, row);
            if (rows.size() > 60) rows.remove(rows.keySet().iterator().next());
        }

        void record(Result result) {
            if (result.item == null) return;
            Row row = rows.getOrDefault(result.item, new Row(0, List.of()));
            var bids = new ArrayList<>(row.bids);
            if (result.bid > 0) {
                bids.add(new Bid(result.at, result.bid));
                if (bids.size() > 20) bids.removeFirst();
            }
            put(result.item, new Row(row.unsold + (result.bid == 0 ? 1 : 0), List.copyOf(bids)));
        }

        Long usual(String item) {
            Row row = rows.get(item);
            if (row == null || row.bids.size() < 3) return null;
            long[] bids = row.bids.stream().mapToLong(Bid::coins).sorted().toArray();
            int mid = bids.length / 2;
            return bids.length % 2 == 1 ? bids[mid] : bids[mid - 1] + (bids[mid] - bids[mid - 1]) / 2;
        }
    }

    private Lot current;
    private String stale;
    private final List<Result> results = new ArrayList<>();
    private record Proof(int index, Lot lot) {}
    private final List<Proof> awaiting = new ArrayList<>();

    Lot current() { return current; }
    List<Result> results() { return List.copyOf(results); }
    Result last() { return results.isEmpty() ? null : results.getLast(); }
    String chatItem() { return current != null ? current.item : last() == null ? null : last().item; }

    void announce(boolean first, String item, String key, long start, Long purse) {
        if (first) {
            results.clear();
            awaiting.clear();
        }
        current = new Lot(item, key, start, purse);
    }

    boolean sidebar(String item, String key, Long purse) {
        if (item != null && item.equals(stale)) return false;
        stale = null;
        if (item == null || current != null) return false;
        current = new Lot(item, key, null, purse);
        return true;
    }

    Result close(long bid, long now) {
        if (current == null && last() != null && last().bid == bid) return null;
        stale = current == null ? null : current.item;
        Result result = new Result(stale, bid, now, false);
        if (current != null && bid > 0) awaiting.add(new Proof(results.size(), current));
        results.add(result);
        current = null;
        return result;
    }

    Result gained(String name, String key, long now) {
        return prove(now, (lot, bid) -> lot.item.equalsIgnoreCase(name) || lot.key != null && lot.key.equals(key));
    }

    Result purse(long balance, long now) {
        return prove(now, (lot, bid) -> lot.purse != null && lot.purse - balance == bid);
    }

    private Result prove(long now, java.util.function.BiPredicate<Lot, Long> matches) {
        awaiting.removeIf(p -> now - results.get(p.index).at > 10_000);
        Proof found = null;
        for (Proof proof : awaiting) {
            if (now < results.get(proof.index).at || !matches.test(proof.lot, results.get(proof.index).bid)) continue;
            if (found != null) return null; // One signal cannot identify two lots.
            found = proof;
        }
        if (found == null) return null;
        awaiting.remove(found);
        Result old = results.get(found.index);
        Result won = new Result(old.item, old.bid, old.at, true);
        results.set(found.index, won);
        return won;
    }
}
