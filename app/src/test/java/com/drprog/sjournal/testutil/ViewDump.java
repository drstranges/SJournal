package com.drprog.sjournal.testutil;

import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.drprog.sjournal.blank.BlankTagHandler;

import java.util.Arrays;

/** A text description of a view tree: what is drawn, how it looks and what it does on click. */
public final class ViewDump {

    private ViewDump() {
    }

    public static String dump(View view) {
        StringBuilder out = new StringBuilder();
        dump(view, 0, out);
        return out.toString();
    }

    private static void dump(View view, int depth, StringBuilder out) {
        char[] indent = new char[depth * 2];
        Arrays.fill(indent, ' ');
        out.append(indent).append(view.getClass().getSimpleName());
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params != null) {
            out.append(" lp=").append(params.width).append('x').append(params.height);
            if (params instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams margins = (ViewGroup.MarginLayoutParams) params;
                out.append(" margins=").append(margins.leftMargin).append(',')
                        .append(margins.topMargin).append(',').append(margins.rightMargin)
                        .append(',').append(margins.bottomMargin);
            }
        }
        out.append(" padding=").append(view.getPaddingLeft()).append(',')
                .append(view.getPaddingTop()).append(',').append(view.getPaddingRight())
                .append(',').append(view.getPaddingBottom());
        out.append(" bg=").append(describe(view.getBackground()));
        if (view.isClickable()) out.append(" clickable");
        if (view.isLongClickable()) out.append(" longClickable");
        if (view.hasOnClickListeners()) out.append(" onClick");
        Object tag = view.getTag();
        if (tag instanceof BlankTagHandler) {
            BlankTagHandler handler = (BlankTagHandler) tag;
            out.append(" tag=[").append(handler.getCeilType())
                    .append(" viewId=").append(idName(view, handler.getViewId()))
                    .append(" class=").append(handler.getClassId())
                    .append(" student=").append(handler.getStudentId())
                    .append(" text=").append(escape(handler.getText()))
                    .append(" value=").append(handler.getValue())
                    .append(" ownView=").append(handler.getTextView() == view).append(']');
        } else if (tag != null) {
            out.append(" tag=").append(tag);
        }
        if (view instanceof LinearLayout) {
            LinearLayout layout = (LinearLayout) view;
            out.append(" orientation=").append(layout.getOrientation())
                    .append(" gravity=").append(layout.getGravity());
        }
        if (view instanceof TextView) {
            TextView text = (TextView) view;
            Typeface typeface = text.getTypeface();
            out.append(" text=").append(escape(String.valueOf(text.getText())))
                    .append(" size=").append(text.getTextSize())
                    .append(" color=").append(Integer.toHexString(text.getCurrentTextColor()))
                    .append(" style=").append(typeface != null ? typeface.getStyle() : -1)
                    .append(" width=").append(text.getMinWidth()).append('-')
                    .append(text.getMaxWidth())
                    .append(" gravity=").append(text.getGravity())
                    .append(" ellipsize=").append(text.getEllipsize())
                    .append(" maxLines=").append(text.getMaxLines())
                    .append(" fontPadding=").append(text.getIncludeFontPadding());
        }
        out.append('\n');
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                dump(group.getChildAt(i), depth + 1, out);
            }
        }
    }

    private static String describe(Drawable drawable) {
        if (drawable == null) return "none";
        if (drawable instanceof ColorDrawable) {
            return Integer.toHexString(((ColorDrawable) drawable).getColor());
        }
        if (drawable instanceof GradientDrawable) {
            GradientDrawable gradient = (GradientDrawable) drawable;
            return "gradient(" + (gradient.getColor() != null
                    ? Integer.toHexString(gradient.getColor().getDefaultColor()) : "none") + ")";
        }
        if (drawable instanceof StateListDrawable) {
            StateListDrawable states = (StateListDrawable) drawable;
            StringBuilder out = new StringBuilder("states(");
            for (int i = 0; i < states.getStateCount(); i++) {
                if (i > 0) out.append(';');
                out.append(Arrays.toString(states.getStateSet(i))).append(':')
                        .append(describe(states.getStateDrawable(i)));
            }
            return out.append(')').toString();
        }
        return drawable.getClass().getSimpleName();
    }

    private static String idName(View view, int id) {
        try {
            return view.getResources().getResourceEntryName(id);
        } catch (android.content.res.Resources.NotFoundException e) {
            return String.valueOf(id);
        }
    }

    private static String escape(String text) {
        return text == null ? "null" : '"' + text.replace("\n", "\\n") + '"';
    }
}
