package com.drprog.sjournal.dialogs;

import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DialogFragment;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.TypedArray;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.util.TypedValue;

import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.RunUtils;

/**
 * "How it works": the steps from an empty app to marks and averages, and the video. The text
 * shows the toolbar icons themselves (`<img src="...">`): on a phone the toolbar has no labels.
 */
public class HelpDialog extends DialogFragment {
    private static final String VIDEO_URL = "https://youtu.be/-w-cBqfNT-I";

    public static HelpDialog newInstance() {
        return new HelpDialog();
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(getActivity());
        return builder
                .setTitle(R.string.help_title)
                .setMessage(fromHtml(builder.getContext(), getString(R.string.help_text)))
                .setPositiveButton(R.string.close, null)
                .setNeutralButton(R.string.help_video, (d, which) -> openVideo())
                .create();
    }

    private static CharSequence fromHtml(Context context, String html) {
        int size = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 22,
                                                   context.getResources().getDisplayMetrics());
        int color = textColor(context);
        Html.ImageGetter icons = source -> {
            Drawable icon = context.getDrawable(iconRes(source)).mutate();
            // The toolbar icons are light; in the dialog they take the colour of the text
            icon.setTint(color);
            icon.setBounds(0, 0, size, size);
            return icon;
        };
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY, icons, null);
        }
        //noinspection deprecation
        return Html.fromHtml(html, icons, null);
    }

    private static int iconRes(String source) {
        switch (source) {
            case "roll_call": return R.drawable.ic_menu_roll_call;
            case "summary": return R.drawable.ic_menu_summary;
            case "sheet": return R.drawable.ic_menu_sheet;
            default: throw new IllegalArgumentException("No help icon " + source);
        }
    }

    private static int textColor(Context context) {
        TypedArray a = context.obtainStyledAttributes(new int[]{android.R.attr.textColorPrimary});
        try {
            return a.getColor(0, 0xFF000000);
        } finally {
            a.recycle();
        }
    }

    private void openVideo() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(VIDEO_URL)));
        } catch (ActivityNotFoundException e) {
            RunUtils.showToast(getActivity(), R.string.error);
        }
    }
}
