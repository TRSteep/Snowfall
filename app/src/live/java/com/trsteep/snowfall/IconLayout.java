package com.trsteep.snowfall;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONException;

final class IconLayout {
    // Screenshot coordinates include system bars, the overlay may start below a cutout.
    private static final class Screen {
        final float w,h,left,top;
        Screen(SnowView view) {
            int[] pos=new int[2];
            view.getLocationOnScreen(pos);
            android.util.DisplayMetrics metrics=new android.util.DisplayMetrics();
            view.getDisplay().getRealMetrics(metrics);
            w=metrics.widthPixels/view.d;
            h=metrics.heightPixels/view.d;
            left=pos[0]/view.d;
            top=pos[1]/view.d;
        }
    }
    private static final String KEY="icons";
    static String read(Context context) {
        return context.getSharedPreferences("layout",Context.MODE_PRIVATE).getString(KEY,"[]");
    }

    static void save(Context context,JSONArray marks) {
        context.getSharedPreferences("layout",Context.MODE_PRIVATE).edit()
                .putString(KEY,marks.toString()).apply();
    }

    static void append(JSONArray marks,float x,float y,float size,float w,float h,boolean square) {
        try {
            marks.put(new JSONArray().put(x/w).put(y/h).put(size/w).put(square));
        } catch (JSONException e) { throw new IllegalArgumentException(e); }
    }

    static void restore(SnowView view) {
        if (view.snow==null || view.getDisplay()==null) return;
        Screen screen=new Screen(view);
        view.snow.caps.clear();
        try {
            JSONArray marks=new JSONArray(read(view.getContext()));
            for (int i=0;i<marks.length();i++) {
                JSONArray mark=marks.getJSONArray(i);
                view.addMark((float)mark.getDouble(0)*screen.w-screen.left,
                        (float)mark.getDouble(1)*screen.h-screen.top,
                        (float)mark.getDouble(2)*screen.w,mark.optBoolean(3,false));
            }
        } catch (JSONException e) { view.snow.caps.clear(); }
    }

    static void saveEdits(SnowView view) {
        if (view.snow==null || view.getDisplay()==null) return;
        Screen screen=new Screen(view);
        JSONArray marks=new JSONArray();
        for (Snow.Cap cap:view.snow.caps)
            append(marks,cap.centerX()+screen.left,cap.centerY()+screen.top,cap.size(),screen.w,screen.h,cap.roundedSquare);
        save(view.getContext(),marks);
    }
}
