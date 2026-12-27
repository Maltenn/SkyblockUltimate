package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.item.ClientMenus;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page;
import java.util.*;
import java.util.function.LongSupplier;

final class ProfileMenu implements ClientMenus.Model {
    private final ProfileBook book;
    private final LongSupplier now;
    private final Runnable close, release;
    private final Deque<View> history = new ArrayDeque<>();
    private record View(String key, Page page) {}
    private NetWorthTracker net;

    void attach(NetWorthTracker tracker, boolean list) {
        net = tracker;
        if (!list) view = new View(view.key, first(view.key));
    }
    private View view;

    private boolean visible(String key) {
        return net != null && key.equals(book.current().key()) && net.visible();
    }

    private boolean available(Page page) {
        return page == Page.PROFILES || (page == Page.NETWORTH ? visible(view.key) : ProfilePages.known(sheet()).contains(page));
    }
    private long version;
    private boolean closed;

    ProfileMenu(ProfileBook book, String key, boolean list, LongSupplier now, Runnable close, Runnable release) {
        this.book = book;
        this.now = now;
        this.close = close;
        this.release = release;
        view = new View(key, list ? Page.PROFILES : first(key));
    }

    private Page first(String key) {
        return ProfilePages.known(book.own(key).orElseThrow()).stream().findFirst().orElse(visible(key) ? Page.NETWORTH : Page.PROFILES);
    }

    private ProfileSheet sheet() { return book.own(view.key).orElse(book.current()); }
    public int rows() { return 6; }
    public long version() { return version; }
    public String title() { return sheet().name() + book.others().getOrDefault(view.key, "") + " · " + ProfilePages.title(view.page); }
    public List<MenuItem> items() { return ProfilePages.render(sheet(), book.profiles(), view.page, now.getAsLong(), visible(view.key) ? net : null, book.others()); }

    void changed() {
        if (book.own(view.key).isEmpty()) view = new View(book.current().key(), first(book.current().key()));
        if (!available(view.page))
            view = new View(view.key, first(view.key));
        version++;
    }

    public void click(int slot, int button) {
        if (button != 0 || closed) return;
        if (slot == 49 || slot == 45 && history.isEmpty()) {
            close.run();
            return;
        }
        if (slot == 45) {
            view = history.pop();
            changed();
            return;
        }
        View next;
        var chosen = Page.at(slot);
        if (chosen.isPresent()) {
            Page tab = chosen.get();
            if (!available(tab)) return;
            next = new View(view.key, tab);
        } else if (view.page == Page.PROFILES && slot >= 9 && slot < 9 + book.profiles().size()) {
            String key = book.profiles().get(slot - 9).key();
            next = new View(key, first(key));
        } else return;
        if (view.equals(next)) return;
        if (history.size() == 64) history.removeLast();
        history.push(view);
        view = next;
        version++;
    }

    public void closed() {
        if (!closed) release.run();
        closed = true;
    }
}
