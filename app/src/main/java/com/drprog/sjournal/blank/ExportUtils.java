package com.drprog.sjournal.blank;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.widget.LinearLayout;

import com.drprog.sjournal.R;
import com.drprog.sjournal.utils.BackgroundTasks;
import com.drprog.sjournal.utils.IOFiles;
import com.drprog.sjournal.utils.RunUtils;

/**
 * Created by Romka on 31.08.2014.
 */
public class ExportUtils {

    /**
     * Draws the blank into a bitmap on the main thread, then compresses and saves it in the
     * background.
     */
    public static void exportToBitmap(Context ctx, Uri destinationfileUri, LinearLayout data){
        final Context context = ctx.getApplicationContext();
        final Bitmap bitmap;
        try {
            bitmap = getBitmapFromView(data);
        } catch (OutOfMemoryError e) {
            RunUtils.showToast(context, R.string.toast_blank_export_too_big);
            return;
        }
        if (bitmap == null) {
            RunUtils.showToast(context, R.string.toast_blank_export_too_big);
            return;
        }
        BackgroundTasks.execute(() -> {
            try {
                return IOFiles.saveImage(context, bitmap, destinationfileUri);
            } finally {
                bitmap.recycle();
            }
        }, saved -> RunUtils.showToast(context, saved ? R.string.toast_blank_export_success
                : R.string.error), null);
    }

    /** @return null if the blank is too big for the memory left */
    private static Bitmap getBitmapFromView(LinearLayout view){

        view.measure(LinearLayout.LayoutParams.WRAP_CONTENT,
                     LinearLayout.LayoutParams.WRAP_CONTENT);

        //view.measure(LinearLayout.MeasureSpec.makeMeasureSpec(view.getMeasuredWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(view.getMeasuredHeight(), View.MeasureSpec.EXACTLY));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());

        Runtime runtime = Runtime.getRuntime();
        long availableBytes = runtime.maxMemory() - (runtime.totalMemory() - runtime.freeMemory());
        Bitmap.Config config = chooseBitmapConfig(view.getWidth(), view.getHeight(),
                                                  availableBytes);
        if (config == null) return null;
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(),
                                            view.getHeight(),
                                            config);
        Canvas c = new Canvas(bitmap);
        view.draw(c);
        return bitmap;
    }

    /**
     * A full-color bitmap if it takes at most half of the free memory, else a 16-bit one.
     *
     * @return null if the size is empty or even a 16-bit bitmap doesn't fit
     */
    static Bitmap.Config chooseBitmapConfig(int width, int height, long availableBytes) {
        if (width <= 0 || height <= 0) return null;
        long pixels = (long) width * height;
        long budget = availableBytes / 2;
        if (pixels * 4 <= budget) return Bitmap.Config.ARGB_8888;
        if (pixels * 2 <= budget) return Bitmap.Config.RGB_565;
        return null;
    }
}
