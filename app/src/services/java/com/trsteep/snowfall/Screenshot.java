package com.trsteep.snowfall;

import android.graphics.Bitmap;
import java.util.List;

final class Screenshot {
    static List<IconFinder.Circle> detect(Bitmap image,int w,int h) {
        Bitmap small=Bitmap.createScaledBitmap(image,w,h,true);
        int[] pixels=new int[w*h];
        small.getPixels(pixels,0,w,0,0,w,h);
        if (small!=image) small.recycle();
        return IconFinder.find(pixels,w,h);
    }
}
