package com.drprog.sjournal.dialogs.utils;

import android.os.Bundle;
import android.view.View;
import android.view.animation.OvershootInterpolator;
import android.widget.GridView;
import android.widget.ListAdapter;

/**
 * What the group, subject and class type panels share. Their Add tile opens the add dialog
 * for the panel itself: the panel stays and shows the new item, which is chosen like any other.
 */
public final class ChoicePanels {
    /** The request code of the add dialog a panel opens for itself. */
    public static final int CODE_ADD = 1;
    /** Saved state: the panel shows all items, not only those of this semester. */
    public static final String KEY_SHOW_ALL = "showAll";

    private ChoicePanels() {
    }

    /** @return the id of what the add dialog made, or null if it made nothing */
    public static Long addedId(int requestCode, DialogClickListener.DialogResultCode resultCode,
            Bundle bundle, String key) {
        if (requestCode != CODE_ADD || resultCode != DialogClickListener.DialogResultCode.RESULT_OK
                || bundle == null || !bundle.containsKey(key)) {
            return null;
        }
        return bundle.getLong(key);
    }

    /** @return whether the grid has a tile for {@code id} */
    public static boolean contains(GridView grid, long id) {
        return position(grid, id) >= 0;
    }

    /** Scrolls to the tile of {@code id} and makes it pop up, so that a new item is seen. */
    public static void showItem(final GridView grid, long id) {
        final int position = position(grid, id);
        if (position < 0) return;
        grid.setSelection(position);
        grid.post(() -> {
            View tile = grid.getChildAt(position - grid.getFirstVisiblePosition());
            if (tile == null) return;
            tile.setScaleX(0.5f);
            tile.setScaleY(0.5f);
            tile.animate().scaleX(1f).scaleY(1f).setDuration(400)
                    .setInterpolator(new OvershootInterpolator(3f)).start();
        });
    }

    private static int position(GridView grid, long id) {
        ListAdapter adapter = grid.getAdapter();
        if (adapter == null) return -1;
        for (int i = 0; i < adapter.getCount(); i++) {
            if (adapter.getItemId(i) == id) return i;
        }
        return -1;
    }
}
