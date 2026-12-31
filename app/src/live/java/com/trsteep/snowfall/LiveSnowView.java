package com.trsteep.snowfall;

import android.content.Context;
import android.graphics.*;
import android.hardware.*;
import android.view.View;

final class LiveSnowView extends View implements SensorEventListener {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SensorManager sensors;
    private final float density;
    private LiveSnow snow;
    private boolean active;
    private long last;

    LiveSnowView(Context context) {
        super(context);
        density=getResources().getDisplayMetrics().density;
        sensors=context.getSystemService(SensorManager.class);
        paint.setColor(Color.WHITE);
    }

    void start() {
        if (active) return;
        active=true;
        last=0;
        Sensor sensor=sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (sensor!=null) sensors.registerListener(this,sensor,SensorManager.SENSOR_DELAY_GAME);
        postInvalidateOnAnimation();
    }

    void stop() {
        active=false;
        sensors.unregisterListener(this);
    }

    @Override public void onSensorChanged(SensorEvent event) {
        if (snow!=null && getDisplay()!=null)
            snow.acceleration(event.values[0],event.values[1],getDisplay().getRotation());
    }

    @Override public void onAccuracyChanged(Sensor sensor,int accuracy) {}

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        snow=w>0 && h>0 ? new LiveSnow(w/density,h/density) : null;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (!active || snow==null) return;
        long now=System.nanoTime();
        if (last!=0) snow.step(Math.min(.05f,(now-last)*1e-9f));
        last=now;
        canvas.scale(density,density);
        for (LiveSnow.Flake f:snow.flakes) {
            paint.setAlpha((int)(50+80*f.r));
            canvas.drawCircle(f.x,f.y,f.r,paint);
            if (f.r>1.85f) {
                paint.setAlpha(paint.getAlpha()/6);
                canvas.drawCircle(f.x,f.y,f.r*1.6f,paint);
            }
        }
        postInvalidateOnAnimation();
    }
}
