package com.trsteep.snowfall;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.hardware.*;
import android.os.Bundle;
import android.view.*;
import android.widget.Toast;
import java.util.*;
import java.text.SimpleDateFormat;

public class MainActivity extends Activity {
    static Bitmap snapshot;
    private Scene scene;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        if (snapshot==null) { finish(); return; }
        scene=new Scene(this,snapshot);
        setContentView(scene);
        Toast.makeText(this,"Проверьте найденные значки. Коснитесь центра, чтобы добавить или снять отметку.",Toast.LENGTH_LONG).show();
    }
    @Override protected void onResume() {
        super.onResume();
        if (scene!=null) scene.start();
    }
    @Override protected void onPause() {
        if (scene!=null) scene.stop();
        super.onPause();
    }
    @Override protected void onDestroy() {
        if (isFinishing() && scene!=null && scene.photo!=null) snapshot=null;
        super.onDestroy();
    }

    static final class Scene extends SnowView {
        final Bitmap photo;
        Scene(Context context,Bitmap photo) {
            super(context);
            this.photo=photo;
        }
        final Rect statusStrip=new Rect();
        int statusHeight;
        @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            statusHeight=insets.getSystemWindowInsetTop();
            return super.onApplyWindowInsets(insets);
        }
        @Override void layoutScene() {
            super.layoutScene();
            detectIcons(snow,Math.round(w),Math.round(h));
        }
        void detectIcons(Snow target,int width,int height) {
            new Thread(()->{
                Bitmap small=Bitmap.createScaledBitmap(photo,width,height,true);
                int[] pixels=new int[width*height];
                small.getPixels(pixels,0,width,0,0,width,height);
                if (small!=photo) small.recycle();
                List<IconFinder.Circle> circles=IconFinder.find(pixels,width,height);
                post(()->{
                    if (snow!=target) return;
                    for (IconFinder.Circle circle:circles)
                        if (near(circle.x,circle.y)==null) addMark(circle.x,circle.y,circle.r*2);
                });
            },"IconFinder").start();
        }

        @Override void background(Canvas canvas) {
            rect.set(0,0,getWidth(),getHeight());
            canvas.drawBitmap(photo,null,rect,null);
            // Leave the live status bar visible, without a stale capture timer underneath.
            int y=Math.round(statusHeight*(float)photo.getHeight()/getHeight());
            if (y>0 && y<photo.getHeight()) {
                statusStrip.set(0,y,photo.getWidth(),y+1);
                rect.bottom=statusHeight;
                canvas.drawBitmap(photo,statusStrip,rect,null);
            }
        }
    }
}
