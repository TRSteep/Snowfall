package com.trsteep.snowfall;

import android.content.*;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import static android.view.WindowManager.LayoutParams.*;

public class OverlayService extends SnowService {
    static boolean running;
    private LiveSnowView scene;
    private WindowManager windows;
    private WindowManager.LayoutParams bar;
    private Button close;
    private final Rect bounds=new Rect();
    private float positionX,positionY;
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
        if (running) return START_NOT_STICKY;
        foreground(22,"Снег поверх окон");
        windows=getSystemService(WindowManager.class);
        scene=new LiveSnowView(this);
        WindowManager.LayoutParams params=new WindowManager.LayoutParams(MATCH_PARENT,MATCH_PARENT,TYPE_APPLICATION_OVERLAY,
                FLAG_NOT_FOCUSABLE|FLAG_NOT_TOUCHABLE|FLAG_LAYOUT_IN_SCREEN|FLAG_KEEP_SCREEN_ON,
                PixelFormat.TRANSLUCENT);
        params.alpha=.75f;
        if (android.os.Build.VERSION.SDK_INT>=30) {
            params.setFitInsetsTypes(0);
            params.layoutInDisplayCutoutMode=LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        int size=Math.round(48*getResources().getDisplayMetrics().density);
        bar=new WindowManager.LayoutParams(size,size,TYPE_APPLICATION_OVERLAY,
                FLAG_NOT_FOCUSABLE|FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        bar.gravity=Gravity.TOP|Gravity.LEFT;
        if (Build.VERSION.SDK_INT>=30) {
            bar.setFitInsetsTypes(0);
            bar.layoutInDisplayCutoutMode=LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        SharedPreferences prefs=getSharedPreferences("panel",MODE_PRIVATE);
        positionX=prefs.getFloat("x",.97f);
        positionY=prefs.getFloat("y",.02f);
        close=new CloseButton();
        close.setOnClickListener(v->stopSelf());
        scene.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateBounds());
        scene.setOnApplyWindowInsetsListener((v,insets)->{
            v.post(this::updateBounds);
            return insets;
        });
        try {
            windows.addView(scene,params);
            windows.addView(close,bar);
        } catch (RuntimeException e) { stopSelf(); return START_NOT_STICKY; }
        IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen,f);
        running=true;
        scene.start();
        return START_NOT_STICKY;
    }

    private void updateBounds() {
        if (!running || scene.getWidth()==0) return;
        int left=0,top=0,right=scene.getWidth()-bar.width,bottom=scene.getHeight()-bar.height;
        WindowInsets insets=scene.getRootWindowInsets();
        if (insets!=null) {
            if (Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets safe=insets.getInsetsIgnoringVisibility(
                        WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                left=safe.left;
                top=safe.top;
                right-=safe.right;
                bottom-=safe.bottom;
            } else {
                left=insets.getStableInsetLeft();
                top=insets.getStableInsetTop();
                right-=insets.getStableInsetRight();
                bottom-=insets.getStableInsetBottom();
            }
        }
        bounds.set(left,top,Math.max(left,right),Math.max(top,bottom));
        move(left+Math.round(positionX*bounds.width()),top+Math.round(positionY*bounds.height()));
    }

    private void move(int x,int y) {
        bar.x=Math.max(bounds.left,Math.min(bounds.right,x));
        bar.y=Math.max(bounds.top,Math.min(bounds.bottom,y));
        windows.updateViewLayout(close,bar);
    }

    private final class CloseButton extends Button {
        private final int slop;
        private float startX,startY;
        private int originX,originY;
        private boolean dragging;

        CloseButton() {
            super(OverlayService.this);
            slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
            GradientDrawable bg=new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(0xd4193658);
            bg.setStroke(Math.max(1,bar.width/48),0x99c4deef);
            setBackground(bg);
            setPadding(0,0,0,0);
            setGravity(Gravity.CENTER);
            setText("×");
            setTextSize(26);
            setTextColor(0xffffffff);
            setContentDescription("Остановить снег");
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            int action=event.getActionMasked();
            if (action==MotionEvent.ACTION_DOWN) {
                startX=event.getRawX();
                startY=event.getRawY();
                originX=bar.x;
                originY=bar.y;
                dragging=false;
                setPressed(true);
            } else if (action==MotionEvent.ACTION_CANCEL) {
                setPressed(false);
                move(originX,originY);
            } else if (action==MotionEvent.ACTION_MOVE || action==MotionEvent.ACTION_UP) {
                float dx=event.getRawX()-startX,dy=event.getRawY()-startY;
                if (Math.hypot(dx,dy)>slop) dragging=true;
                if (dragging) move(originX+Math.round(dx),originY+Math.round(dy));
                if (action==MotionEvent.ACTION_UP) {
                    setPressed(false);
                    if (!dragging) return performClick();
                    positionX=(float)(bar.x-bounds.left)/Math.max(1,bounds.width());
                    positionY=(float)(bar.y-bounds.top)/Math.max(1,bounds.height());
                    getSharedPreferences("panel",MODE_PRIVATE).edit()
                            .putFloat("x",positionX).putFloat("y",positionY).apply();
                }
            }
            return true;
        }

        @Override public boolean performClick() { return super.performClick(); }
    }

    @Override public void onDestroy() {
        if (running) unregisterReceiver(screen);
        running=false;
        if (scene!=null) {
            scene.stop();
            if (scene.isAttachedToWindow()) windows.removeViewImmediate(scene);
        }
        if (close!=null && close.isAttachedToWindow()) windows.removeViewImmediate(close);
        super.onDestroy();
    }
}
