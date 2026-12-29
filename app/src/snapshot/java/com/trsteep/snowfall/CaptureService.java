package com.trsteep.snowfall;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.Toast;

public class CaptureService extends SnowService {
    static boolean running;
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private final Handler handler=new Handler(Looper.getMainLooper());

    @Override public int onStartCommand(Intent i,int flags,int startId) {
        if ("stop".equals(i.getAction())) { stopSelf(); return START_NOT_STICKY; }
        running=true;
        try {
            foreground(21,"Снимок рабочего стола");
            Intent grant=i.getParcelableExtra("grant");
            projection=getSystemService(MediaProjectionManager.class)
                    .getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(new MediaProjection.Callback(){
                @Override public void onStop() { stopSelf(); }
            },handler);
            handler.postDelayed(this::capture,2000);
            handler.postDelayed(this::failure,6500);
        } catch (RuntimeException ex) { failure(); }
        return START_NOT_STICKY;
    }

    private void capture() {
        try {
            DisplayMetrics metrics=new DisplayMetrics();
            getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(metrics);
            int w=metrics.widthPixels,h=metrics.heightPixels;
            reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
            reader.setOnImageAvailableListener(source->{
                if (display==null || MainActivity.snapshot!=null) return;
                try (Image frame=source.acquireLatestImage()) {
                    if (frame==null) return;
                    Image.Plane plane=frame.getPlanes()[0];
                    int stride=plane.getRowStride()/plane.getPixelStride();
                    Bitmap raw=Bitmap.createBitmap(stride,h,Bitmap.Config.ARGB_8888);
                    raw.copyPixelsFromBuffer(plane.getBuffer());
                    MainActivity.snapshot=Bitmap.createBitmap(raw,0,0,w,h);
                    if (raw!=MainActivity.snapshot) raw.recycle();
                    Toast.makeText(this,"Снимок готов. Вернитесь в Snowfall Copy",Toast.LENGTH_LONG).show();
                    stopSelf();
                } catch (RuntimeException ex) { failure(); }
            },handler);
            display=projection.createVirtualDisplay("Snowfall",w,h,metrics.densityDpi,
                    DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
        } catch (RuntimeException ex) { failure(); }
    }
    private void failure() {
        Toast.makeText(this,"Не удалось получить снимок",Toast.LENGTH_LONG).show();
        stopSelf();
    }
    @Override public void onDestroy() {
        running=false;
        handler.removeCallbacksAndMessages(null);
        if (display!=null) display.release();
        display=null;
        if (reader!=null) reader.close();
        if (projection!=null) projection.stop();
        super.onDestroy();
    }
}
