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
        boolean copy=getIntent().getBooleanExtra("copy",false);
        if (copy && snapshot==null) { finish(); return; }
        scene=new Scene(this,copy?snapshot:null,false);
        setContentView(scene);
        if (copy) Toast.makeText(this,"Проверьте найденные значки. Коснитесь центра, чтобы добавить или снять отметку.",Toast.LENGTH_LONG).show();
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

    static class Entry {
        Bitmap icon;
        String name;
        Intent launch;
    }

    static final class Scene extends View implements SensorEventListener {
        final SensorManager sensors;
        final Bitmap photo;
        final boolean overlay;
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
        final RectF rect=new RectF();
        final ArrayList<List<Entry>> slots=new ArrayList<>();
        final String[] folders={"Приложения","Ещё"};
        Snow snow;
        Bitmap background;
        final Rect statusStrip=new Rect();
        int statusHeight;
        @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
            statusHeight=insets.getSystemWindowInsetTop();
            return super.onApplyWindowInsets(insets);
        }
        float w,h,size,tilt,shake;
        boolean active,editing;
        long last, minute=-1;
        String clock,date;
        final Typeface light=Typeface.create("sans-serif-light",Typeface.NORMAL);

        Scene(Context context,Bitmap photo,boolean overlay) {
            super(context);
            this.photo=photo;
            this.overlay=overlay;
            sensors=context.getSystemService(SensorManager.class);
            if (overlay || photo!=null) return;
            setClickable(true);
            setContentDescription("Snowfall");
            new Thread(() -> {
                PackageManager pm=context.getPackageManager();
                Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
                List<ResolveInfo> apps=new ArrayList<>(pm.queryIntentActivities(query,0));
                Collections.shuffle(apps);
                ArrayList<Entry> entries=new ArrayList<>();
                int px=(int)(60*d);
                for (ResolveInfo app:apps) {
                    ActivityInfo info=app.activityInfo;
                    if (!info.exported || context.getPackageName().equals(info.packageName)) continue;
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
            Collections.shuffle(slots);
            if (w>0) layoutScene();
        }

        @Override protected void onSizeChanged(int x,int y,int oldX,int oldY) {
            w=x/d; h=y/d;
            if (!overlay && photo==null) background=Landscape.draw(x,y,d);
            layoutScene();
        }
        Shader bank;
        void layoutScene() {
            bank=new LinearGradient(0,h*.92f,0,h,0xffeff8ff,0xff94b8df,Shader.TileMode.CLAMP);
            snow=new Snow(w,h,System.nanoTime());
            size=Math.min(56,Math.min(w*.146f,h*.081f));
            if (photo!=null) detectIcons(snow,Math.round(w),Math.round(h));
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
            try { getContext().startActivity(item.launch); }
            catch (ActivityNotFoundException | SecurityException e) {
                Toast.makeText(getContext(),"Не удалось открыть приложение",Toast.LENGTH_SHORT).show();
            }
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
                if (photo!=null || overlay) { mark(e.getX()/d,e.getY()/d); return true; }
                for (int i=0;i<slots.size();i++) {
                    Snow.Cap c=snow.caps.get(i);
                    if (Math.abs(e.getX()/d-c.left-size*.47f)>size*.63f ||
                            Math.abs(e.getY()/d-c.top-size*.5f)>size*.72f) continue;
                    List<Entry> group=slots.get(i);
                    if (group.size()==1) open(group.get(0));
                    else {
                        String[] names=new String[group.size()];
                        for (int j=0;j<names.length;j++) names[j]=group.get(j).name;
                        new AlertDialog.Builder(getContext()).setTitle(folders[slots.get(i).size()==2?0:1])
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
                    label=folders[slots.get(i).size()==2?0:1];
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
            if (photo!=null) {
                rect.set(0,0,getWidth(),getHeight());
                canvas.drawBitmap(photo,null,rect,null);
                // Leave the live status bar visible, without a stale capture timer underneath.
                int y=Math.round(statusHeight*(float)photo.getHeight()/getHeight());
                if (y>0 && y<photo.getHeight()) {
                    statusStrip.set(0,y,photo.getWidth(),y+1);
                    rect.bottom=statusHeight;
                    canvas.drawBitmap(photo,statusStrip,rect,null);
                }
            } else if (!overlay) canvas.drawBitmap(background,0,0,null);
            canvas.scale(d,d);
            if (!overlay && photo==null) desktop(canvas);
            if (editing || photo!=null) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.5f);
                p.setColor(editing?0xff69eaff:0x55ffffff);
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
