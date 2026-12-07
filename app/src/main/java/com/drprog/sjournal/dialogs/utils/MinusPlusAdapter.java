package com.drprog.sjournal.dialogs.utils;

import android.content.Context;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;

import java.util.List;

/**
 * Created by Romka on 17.07.2014.
 */
public class MinusPlusAdapter<T> extends BaseChoiceAdapter {

    /** Told about an item taken off with its minus. */
    public interface OnRemovedListener {
        void onRemoved(Object item);
    }

    /** Asked before an item is taken off: call {@code remove} to take it off. */
    public interface OnRemoveRequestListener {
        void onRemoveRequest(Object item, Runnable remove);
    }

    private OnRemovedListener onRemovedListener;
    private OnRemoveRequestListener onRemoveRequestListener;

    public MinusPlusAdapter(Context context, int itemRes, List<T> itemList, Integer itemMoreRes,
            Integer itemAddRes) {
        super(context, itemRes, itemList, itemMoreRes, itemAddRes);
    }

    public void setOnRemovedListener(OnRemovedListener listener) {
        this.onRemovedListener = listener;
    }

    public void setOnRemoveRequestListener(OnRemoveRequestListener listener) {
        this.onRemoveRequestListener = listener;
    }

    /** Whether this item has a minus. */
    protected boolean isRemovable(Object item) {
        return true;
    }

    @Override
    protected ViewHolder createViewHolder() {
        return new ViewHolder();
    }

    private class ViewHolder implements BaseChoiceAdapter.ViewHolder {
        int listPosition = -1;
        TextView title;
        ImageButton minusBtn;

        @Override
        public void initFields(View v) {
            this.title = (TextView) v.findViewById(android.R.id.text1);
            minusBtn = (ImageButton) v.findViewById(android.R.id.button1);
            minusBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (itemList == null || listPosition < 0 || listPosition >= itemList.size()) {
                        return;
                    }
                    final Object item = itemList.get(listPosition);
                    Runnable remove = new Runnable() {
                        @Override
                        public void run() {
                            if (!itemList.remove(item)) return;
                            notifyDataSetChanged();
                            if (onRemovedListener != null) onRemovedListener.onRemoved(item);
                        }
                    };
                    if (onRemoveRequestListener != null) {
                        onRemoveRequestListener.onRemoveRequest(item, remove);
                    } else {
                        remove.run();
                    }
                }
            });
        }

        @Override
        public void setFields(int position) {
            Object item = itemList.get(position);
            this.title.setText(item.toString());
            this.listPosition = position;
            minusBtn.setVisibility(isRemovable(item) ? View.VISIBLE : View.INVISIBLE);
        }
    }




}
