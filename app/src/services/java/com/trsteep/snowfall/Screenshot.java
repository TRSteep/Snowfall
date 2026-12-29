package com.trsteep.snowfall;

import android.graphics.Bitmap;
import java.util.List;

final class Screenshot {
    static List<IconFinder.Circle> detect(Bitmap image,int w,int h) {
        // Keep the spacing of miniatures independent of the phone's display scaling.
        int width=h>=w && w<=600 ? 480 : w;
        int height=Math.round((float)h*width/w);
        Bitmap small=Bitmap.createScaledBitmap(image,width,height,true);
        int[] pixels=new int[width*height];
        small.getPixels(pixels,0,width,0,0,width,height);
        if (small!=image) small.recycle();
        List<IconFinder.Circle> icons=IconFinder.find(pixels,width,height);
        float scale=(float)w/width;
        for (int i=0;i<icons.size();i++) {
            IconFinder.Circle c=icons.get(i);
            icons.set(i,new IconFinder.Circle(Math.round(c.x*scale),Math.round(c.y*scale),
                    Math.round(c.r*scale),c.score,c.square));
        }
        return icons;
    }
}
