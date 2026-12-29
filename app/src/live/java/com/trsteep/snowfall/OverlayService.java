package com.trsteep.snowfall;

import android.content.*;
import android.graphics.PixelFormat;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import static android.view.WindowManager.LayoutParams.*;

public class OverlayService extends SnowService {
    static boolean running;
    private SnowView scene;
    private WindowManager windows;
    private WindowManager.LayoutParams params;
    private LinearLayout controls;
    private Button edit;
    private final BroadcastReceiver screen=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent event) {
            if (Intent.ACTION_SCREEN_OFF.equals(event.getAction())) scene.stop();
            else scene.start();
        }
    };

    @Override public int onStartCommand(Intent i,int flags,int id) {
        if ("stop".equals(i.getAction()) || !Settings.canDrawOverlays(this)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) {
            IconLayout.restore(scene);
            if (scene.editing) toggle();
            return START_NOT_STICKY;
        }
        foreground(22,"Снег поверх окон");
        windows=getSystemService(WindowManager.class);
        scene=new SnowView(this) {
            @Override void layoutScene() {
                super.layoutScene();
                IconLayout.restore(this);
            }
        };
        params=new WindowManager.LayoutParams(MATCH_PARENT,MATCH_PARENT,TYPE_APPLICATION_OVERLAY,
                FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCHABLE|FLAG_LAYOUT_IN_SCREEN|FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        params.alpha=.75f;
        if (android.os.Build.VERSION.SDK_INT>=30) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode=LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        controls=new LinearLayout(this);
        edit=new Button(this);
        edit.setText("❄ Разметка");
        edit.setOnClickListener(v->toggle());
        controls.addView(edit);
        Button close=new Button(this);
        close.setText("×");
        close.setContentDescription("Остановить снег");
        close.setMinWidth(0);
        close.setMinimumWidth(0);
        close.setOnClickListener(v->stopSelf());
        controls.addView(close);
        WindowManager.LayoutParams bar=new WindowManager.LayoutParams(WRAP_CONTENT,WRAP_CONTENT,
                TYPE_APPLICATION_OVERLAY,FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        bar.gravity=Gravity.TOP|Gravity.END;
        try {
            windows.addView(scene,params);
            windows.addView(controls,bar);
        } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen,f);
        running=true;
        scene.start();
        if (IconLayout.read(this).equals("[]"))
            Toast.makeText(this,"Выберите скриншот в Live для поиска значков",Toast.LENGTH_LONG).show();
        return START_NOT_STICKY;
    }

    private void toggle() {
        scene.editing=!scene.editing;
        if (scene.editing) {
            params.flags &= ~FLAG_NOT_TOUCHABLE;
            edit.setText("Готово");
            Toast.makeText(this,"Отметьте центры значков. Повторное касание снимает отметку.",Toast.LENGTH_LONG).show();
        } else {
            IconLayout.saveEdits(scene);
            params.flags |= FLAG_NOT_TOUCHABLE;
            edit.setText("❄ Разметка");
        }
        windows.updateViewLayout(scene,params);
    }

    @Override public void onDestroy() {
        if (running) unregisterReceiver(screen);
        running=false;
        if (scene!=null) {
            scene.stop();
            if (scene.isAttachedToWindow()) windows.removeViewImmediate(scene);
        }
        if (controls!=null && controls.isAttachedToWindow()) windows.removeViewImmediate(controls);
        super.onDestroy();
    }
}
