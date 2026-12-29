package com.trsteep.snowfall;

import android.content.Context;
import android.graphics.*;
import android.hardware.*;
import android.view.*;

class SnowView extends View implements SensorEventListener {
    final SensorManager sensors;
    private float gx,gy,gz;
    private long sensorTime;
    void start() {
        if (active) return;
        sensorTime=last=0;
        sensors.registerListener(this,sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_GAME);
        active=true;
        invalidate();
    }
    void stop() {
        sensors.unregisterListener(this);
        active=false;
        shake=0;
    }

    @Override public void onAccuracyChanged(Sensor s,int accuracy) {}
    @Override public void onSensorChanged(SensorEvent e) {
        float x=e.values[0], y=e.values[1], z=e.values[2];
        if (sensorTime==0) { gx=x; gy=y; gz=z; }
        float a=1-(float)Math.exp((sensorTime-e.timestamp)/160000000.0);
        sensorTime=e.timestamp;
        gx+=a*(x-gx);
        gy+=a*(y-gy);
        gz+=a*(z-gz);
        float dx=x-gx,dy=y-gy,dz=z-gz;
        float motion=(float)Math.sqrt(dx*dx+dy*dy+dz*dz);
        shake=Math.max(shake,(motion-4)/13f);
        Display display=getDisplay();
        int rotation=display==null?Surface.ROTATION_0:display.getRotation();
        float horizontal = rotation==Surface.ROTATION_90 ? gy :
                rotation==Surface.ROTATION_270 ? -gy : rotation==Surface.ROTATION_180 ? gx : -gx;
        tilt=Math.max(-1,Math.min(1,horizontal/9.81f));
    }


    final float d=getResources().getDisplayMetrics().density;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    final Path path=new Path();
    final Path openings=new Path();
    final Paint lettering=new Paint(Paint.ANTI_ALIAS_FLAG);
    Greetings greetings;
    int bottomInset;
    final RectF rect=new RectF();
    Snow snow;
    float w,h,size,tilt,shake;
    boolean active,editing;
    long last;

    SnowView(Context context) {
        super(context);
        sensors=context.getSystemService(SensorManager.class);
        lettering.setTypeface(Typeface.create("serif",Typeface.BOLD_ITALIC));
        lettering.setTextAlign(Paint.Align.CENTER);
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        bottomInset=insets.getSystemWindowInsetBottom();
        return super.onApplyWindowInsets(insets);
    }

    @Override protected void onSizeChanged(int x,int y,int oldX,int oldY) {
        w=x/d; h=y/d;
        layoutScene();
    }
    Shader bank;
    void layoutScene() {
        snow=new Snow(w,h,System.nanoTime());
        greetings=new Greetings();
        bank=new LinearGradient(0,h-snow.ceiling,0,h,0xffeff8ff,0xff94b8df,Shader.TileMode.CLAMP);
        size=Math.min(56,Math.min(w*.146f,h*.081f));
    }

    Snow.Cap near(float x,float y) {
        for (Snow.Cap cap:snow.caps) {
            float s=cap.step*(Snow.N-1)/.94f;
            if (Math.abs(x-cap.left-s*.47f)<s*.55f &&
                    Math.abs(y-cap.top-s*.5f)<s*.55f) return cap;
        }
        return null;
    }
    void mark(float x,float y) {
        Snow.Cap cap=near(x,y);
        if (cap==null) addMark(x,y,size);
        else snow.caps.remove(cap);
    }
    void addMark(float x,float y,float size) {
        Snow.Cap cap=new Snow.Cap(x,y-size*.5f,size);
        for (int j=0;j<Snow.N;j++) {
            float t=(j-7)*.94f/7;
            cap.surface[j]=size*.5f*(1-(float)Math.sqrt(1-t*t));
        }
        snow.caps.add(cap);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction()==MotionEvent.ACTION_UP) {
            performClick();
            mark(e.getX()/d,e.getY()/d);
        }
        return true;
    }
    @Override public boolean performClick() { super.performClick(); return true; }

    void background(Canvas canvas) {}

    private void greeting(Canvas canvas,String text,float upper,float lower,float progress) {
        if (progress<=0 || lower<=upper) return;
        float font=Math.min(30,(lower-upper)*.72f);
        lettering.setTextSize(font);
        lettering.setTextSize(font*Math.min(1,w*.88f/lettering.measureText(text)));
        float y=(upper+lower-lettering.ascent()-lettering.descent())*.5f;
        float width=lettering.measureText(text);
        float x=(w-width)*.5f+progress*(width+10)-5;
        canvas.save();
        canvas.clipRect(0,upper,x,lower);
        lettering.setColor(0xfff8fdff);
        canvas.drawText(text,w*.5f,y+1.4f,lettering);
        lettering.setColor(0xff265581);
        canvas.drawText(text,w*.5f,y,lettering);
        canvas.restore();
    }

    private void drawBank(Canvas canvas,float dt) {
        greetings.update(snow,dt);
        openings.rewind();
        for (int i=0;i<snow.caps.size();i++) {
            Snow.Cap c=snow.caps.get(i);
            openings.addCircle(c.centerX(),c.centerY(),c.size()*.445f,Path.Direction.CW);
        }
        canvas.save();
        canvas.clipOutPath(openings);
        path.rewind();
        path.moveTo(0,h);
        path.lineTo(0,h-snow.ground[0]);
        for (int i=0;i<snow.ground.length-1;i++) {
            float y=h-snow.ground[i];
            path.quadTo(i*snow.spacing,y,(i+.5f)*snow.spacing,
                    (y+h-snow.ground[i+1])*.5f);
        }
        path.lineTo(w,h-snow.ground[snow.ground.length-1]);
        path.lineTo(w,h);
        path.close();
        p.setColor(0xfffbfeff);
        canvas.drawPath(path,p);
        canvas.save();
        canvas.translate(0,3);
        p.setShader(bank);
        canvas.drawPath(path,p);
        p.setShader(null);
        canvas.restore();

        canvas.clipPath(path);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10);
        p.setColor(0x48ffffff);
        canvas.drawPath(openings,p);
        p.setStrokeWidth(5);
        p.setColor(0xfff8fdff);
        canvas.drawPath(openings,p);
        p.setStyle(Paint.Style.FILL);
        Greetings.Row first=greetings.first,second=greetings.second;
        float bottom=h-bottomInset/d;
        float firstGap=bottom-first.bottom;
        float middleGap=first.top-second.bottom;
        // Reserve a strip between rows if the dock sits against the navigation bar.
        if (firstGap<24 && middleGap>=48) {
            float split=first.top-middleGap*.5f;
            greeting(canvas,"Mary Christmas!",split,first.top,first.progress);
            greeting(canvas,"Happy New Year!",second.bottom,split,second.progress);
        } else {
            greeting(canvas,"Mary Christmas!",first.bottom,Math.max(bottom,first.bottom+24),first.progress);
            greeting(canvas,"Happy New Year!",second.bottom,first.top,second.progress);
        }
        canvas.restore();
    }

    @Override protected void onDraw(Canvas canvas) {
        long now=System.nanoTime();
        float dt=last==0?0:Math.min(.06f,(now-last)/1e9f);
        last=now;
        snow.update(dt,tilt,shake);
        shake=0;
        background(canvas);
        canvas.scale(d,d);
        if (editing) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.5f);
            p.setColor(0xff69eaff);
            for (int i=0;i<snow.caps.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                float s=c.step*(Snow.N-1)/.94f;
                canvas.drawCircle(c.left+s*.47f,c.top+s*.5f,s*.5f,p);
            }
            p.setStyle(Paint.Style.FILL);
        }
        for (int k=0;k<snow.caps.size();k++) {
            Snow.Cap c=snow.caps.get(k);
            if (c.peak()<.1f) continue;
            path.rewind();
            path.moveTo(c.left,c.base(0)+1);
            for (int j=0;j<Snow.N;j++) {
                float x=c.left+j*c.step,y=c.base(j)-c.h[j]+1;
                float next=j+1<Snow.N?c.base(j+1)-c.h[j+1]+1:y;
                path.quadTo(x,y,x+(j==Snow.N-1?0:c.step*.5f),(y+next)/2);
            }
            for (int j=Snow.N-1;j>=0;j--)
                path.lineTo(c.left+j*c.step,c.base(j)+1+Math.min(2,c.h[j]*.32f));
            path.close();
            p.setColor(0xffa6c9e5);
            canvas.save();
            canvas.translate(0,1);
            canvas.drawPath(path,p);
            canvas.restore();
            p.setColor(0xfff5fbff);
            canvas.drawPath(path,p);
        }
        drawBank(canvas,dt);
        for (int i=0;i<snow.count;i++) {
            Snow.Flake f=snow.debris[i];
            p.setColor(0xeff5fbff);
            canvas.drawCircle(f.x,f.y,f.r,p);
        }
        for (Snow.Flake f:snow.flakes) {
            p.setColor(Color.WHITE);
            p.setAlpha((int)(50+80*f.r));
            canvas.drawCircle(f.x,f.y,f.r,p);
            if (f.r>1.85f) {
                p.setAlpha(p.getAlpha()/6);
                canvas.drawCircle(f.x,f.y,f.r*1.6f,p);
            }
        }
        if (active) postInvalidateOnAnimation();
    }
}
