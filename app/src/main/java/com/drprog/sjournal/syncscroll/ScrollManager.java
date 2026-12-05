package com.drprog.sjournal.syncscroll;

import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Keeps horizontal scroll views side by side: scrolling one sideways scrolls the others. */
public class ScrollManager implements ScrollListener {

    private final List<ScrollNotifier> clients = new ArrayList<ScrollNotifier>();
    private boolean isSyncing = false;

    public void addScrollClient(ScrollNotifier client) {
        clients.add(client);
        client.setScrollListener(this);
    }

    @Override
    public void onScrollChanged(View sender, int l, int t, int oldl, int oldt) {
        // the scrolls it makes notify too: ignore them
        if (isSyncing || l == oldl) return;
        isSyncing = true;
        for (ScrollNotifier client : clients) {
            View view = (View) client;
            if (view != sender) view.scrollTo(l, view.getScrollY());
        }
        isSyncing = false;
    }
}
