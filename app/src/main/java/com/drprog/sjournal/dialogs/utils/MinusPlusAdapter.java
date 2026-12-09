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

    private OnRemovedListener onRemovedListener;

    public MinusPlusAdapter(Context context, int itemRes, List<T> itemList, Integer itemMoreRes,
            Integer itemAddRes) {
        super(context, itemRes, itemList, itemMoreRes, itemAddRes);
    }

    public void setOnRemovedListener(OnRemovedListener listener) {
        this.onRemovedListener = listener;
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
                    if (itemList != null && listPosition >= 0 && listPosition < itemList.size()) {
                        Object item = itemList.remove(listPosition);
                        notifyDataSetChanged();
                        if (onRemovedListener != null) onRemovedListener.onRemoved(item);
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
