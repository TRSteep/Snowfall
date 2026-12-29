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

public class MainActivity extends Activity implements SensorEventListener {
    private SensorManager sensors;
    private Scene scene;
    private float gx,gy,gz;
    private long sensorTime;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        sensors = getSystemService(SensorManager.class);
        setContentView(scene = new Scene());
    }

    @Override protected void onResume() {
        super.onResume();
        sensorTime = 0;
        sensors.registerListener(this,sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                SensorManager.SENSOR_DELAY_GAME);
        scene.last = 0;
        scene.active = true;
        scene.invalidate();
    }

    @Override protected void onPause() {
        sensors.unregisterListener(this);
        scene.active = false;
        scene.shake = 0;
        super.onPause();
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
        scene.shake=Math.max(scene.shake,(motion-4)/13f);
        int rotation=getWindowManager().getDefaultDisplay().getRotation();
        float horizontal = rotation==Surface.ROTATION_90 ? gy :
                rotation==Surface.ROTATION_270 ? -gy : rotation==Surface.ROTATION_180 ? gx : -gx;
        scene.tilt=Math.max(-1,Math.min(1,horizontal/9.81f));
    }

    static class Entry {
        Bitmap icon;
        String name;
        Intent launch;
    }

    final class Scene extends View {
        final float d=getResources().getDisplayMetrics().density;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Path path=new Path();
        final RectF rect=new RectF();
        final ArrayList<List<Entry>> slots=new ArrayList<>();
        final String[] folders={"Приложения","Ещё"};
        Snow snow;
        Bitmap background;
        float w,h,size,tilt,shake;
        boolean active;
        long last, minute=-1;
        String clock,date;
        final Typeface light=Typeface.create("sans-serif-light",Typeface.NORMAL);

        Scene() {
            super(MainActivity.this);
            setClickable(true);
            setContentDescription("Snowfall");
            new Thread(() -> {
                PackageManager pm=getPackageManager();
                Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> apps=pm.queryIntentActivities(query,0);
                apps.sort(new ResolveInfo.DisplayNameComparator(pm));
                ArrayList<Entry> entries=new ArrayList<>();
                int px=(int)(60*d);
                for (ResolveInfo app:apps) {
                    ActivityInfo info=app.activityInfo;
                    if (!info.exported || getPackageName().equals(info.packageName)) continue;
                    Entry item=new Entry();
                    item.name=app.loadLabel(pm).toString();
                    item.launch=Intent.makeMainActivity(new ComponentName(info.packageName,info.name));
                    if (entries.size()<22) {
                        item.icon=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
                        android.graphics.drawable.Drawable icon=app.loadIcon(pm);
                        icon.setBounds(0,0,px,px);
                        icon.draw(new Canvas(item.icon));
                    }
                    entries.add(item);
                }
                post(() -> populate(entries));
            },"Icons").start();
        }

        void populate(List<Entry> all) {
            int n=all.size();
            int groups=n>=12 ? 2 : n>=4 ? 1 : 0;
            int singles=Math.min(16-groups,n-groups*2);
            for (int i=0;i<singles;i++) slots.add(Collections.singletonList(all.get(i)));
            for (int j=0;j<groups;j++) {
                int first=singles+j*2;
                slots.add(Math.min(3+5*j,slots.size()),all.subList(first,j+1==groups?n:first+2));
            }
            if (w>0) layoutScene();
        }

        @Override protected void onSizeChanged(int x,int y,int oldX,int oldY) {
            w=x/d; h=y/d;
            background=Landscape.draw(x,y,d);
            layoutScene();
        }
        Shader bank;
        void layoutScene() {
            bank=new LinearGradient(0,h*.92f,0,h,0xffeff8ff,0xff94b8df,Shader.TileMode.CLAMP);
            snow=new Snow(w,h,System.nanoTime());
            size=Math.min(56,Math.min(w*.146f,h*.081f));
            for (int i=0;i<slots.size();i++) {
                float x=w*(.155f+.23f*(i%4));
                float y=h*.42f+(i/4)*h*.132f+(i>=12?h*.03f:0);
                Snow.Cap cap=new Snow.Cap(x,y,size);
                // Sample the visible outline, including transparent launcher icon padding.
                if (slots.get(i).size()==1) {
                    Bitmap icon=slots.get(i).get(0).icon;
                    for (int j=0;j<Snow.N;j++) {
                        int col=(int)((.03f+j*cap.step/size)*(icon.getWidth()-1));
                        for (int row=0;row<icon.getHeight()/2;row++) {
                            if (Color.alpha(icon.getPixel(col,row))>=128) {
                                cap.surface[j]=size*row/icon.getHeight();
                                break;
                            }
                        }
                    }
                }
                snow.caps.add(cap);
            }
        }

        void open(Entry item) {
            try { startActivity(item.launch); }
            catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(getContext(),"Не удалось открыть приложение",Toast.LENGTH_SHORT).show();
            }
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getAction()==MotionEvent.ACTION_UP) {
                performClick();
                for (int i=0;i<slots.size();i++) {
                    Snow.Cap c=snow.caps.get(i);
                    if (Math.abs(e.getX()/d-c.left-size*.47f)>size*.63f ||
                            Math.abs(e.getY()/d-c.top-size*.5f)>size*.72f) continue;
                    List<Entry> group=slots.get(i);
                    if (group.size()==1) open(group.get(0));
                    else {
                        String[] names=new String[group.size()];
                        for (int j=0;j<names.length;j++) names[j]=group.get(j).name;
                        new AlertDialog.Builder(getContext()).setTitle(folders[i==3?0:1])
                            .setItems(names,(dialog,index)->open(group.get(index))).show();
                    }
                    break;
                }
            }
            return true;
        }
        @Override public boolean performClick() { super.performClick(); return true; }

        void icon(Canvas canvas, Entry entry,float x,float y,float s) {
            rect.set(x,y,x+s,y+s);
            p.setColor(Color.WHITE);
            canvas.drawBitmap(entry.icon,null,rect,p);
        }
        void desktop(Canvas canvas) {
            long now=System.currentTimeMillis();
            if (now/60000!=minute) {
                minute=now/60000;
                clock=android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date(now));
                date=new SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(new Date(now));
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(light);
            p.setColor(Color.WHITE);
            p.setTextSize(Math.min(h*.096f,w/(clock.length()*.66f)));
            canvas.drawText(clock,w/2,h*.207f,p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(16);
            canvas.drawText(date,w/2,h*.248f,p);
            p.setTextSize(12);
            if (slots.size()>12) {
                p.setColor(0x2ccee8ff);
                rect.set(w*.035f,h*.846f-12,w*.965f,h*.846f+size+12);
                canvas.drawRoundRect(rect,28,28,p);
            }
            for (int i=0;i<slots.size();i++) {
                Snow.Cap c=snow.caps.get(i);
                float x=c.left-size*.03f,y=c.top;
                List<Entry> items=slots.get(i);
                String label;
                if (items.size()==1) {
                    icon(canvas,items.get(0),x,y,size);
                    label=items.get(0).name;
                } else {
                    p.setColor(0xadadcce4);
                    rect.set(x,y,x+size,y+size);
                    canvas.drawRoundRect(rect,size*.32f,size*.32f,p);
                    for (int j=0;j<Math.min(items.size(),4);j++)
                        icon(canvas,items.get(j),x+size*(.1f+.42f*(j%2)),y+size*(.1f+.42f*(j/2)),size*.38f);
                    label=folders[i==3?0:1];
                }
                if (i<12) {
                    p.setColor(Color.WHITE);
                    p.setShadowLayer(3,0,1,0xff001127);
                    int count=p.breakText(label,true,w*.21f,null);
                    if (count<label.length()) label=label.substring(0,Math.max(0,count-1))+"…";
                    canvas.drawText(label,x+size/2,y+size+16,p);
                    p.clearShadowLayer();
                }
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            long now=System.nanoTime();
            float dt=last==0?0:Math.min(.06f,(now-last)/1e9f);
            last=now;
            snow.update(dt,tilt,shake);
            shake=0;
            canvas.drawBitmap(background,0,0,null);
            canvas.scale(d,d);
            desktop(canvas);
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
            if (active) postInvalidateOnAnimation();
        }
    }
}
