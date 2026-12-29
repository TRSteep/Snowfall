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
    private Scene scene;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        scene=new Scene(this);
        setContentView(scene);
    }
    @Override protected void onResume() {
        super.onResume();
        if (scene!=null) scene.start();
    }
    @Override protected void onPause() {
        if (scene!=null) scene.stop();
        super.onPause();
    }
    static class Entry {
        Bitmap icon;
        String name;
        Intent launch;
    }

    static final class Scene extends SnowView {
        final ArrayList<List<Entry>> slots=new ArrayList<>();
        final String[] folders={"Приложения","Ещё"};
        Bitmap background;
        long minute=-1;
        String clock,date;
        final Typeface light=Typeface.create("sans-serif-light",Typeface.NORMAL);

        Scene(Context context) {
            super(context);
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
            background=Landscape.draw(x,y,d);
            super.onSizeChanged(x,y,oldX,oldY);
        }
        @Override void layoutScene() {
            super.layoutScene();
            minute=-1;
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
        // Rasterise the actual glyphs once per minute. Only the upper strokes
        // support snow, leaving the lower portions of narrow digits readable.
        private void clockSurfaces(float baseline) {
            ArrayList<Snow.Cap> next=new ArrayList<>();
            StringBuilder numbers=new StringBuilder();
            float[] advances=new float[clock.length()];
            p.getTextWidths(clock,advances);
            float x=(w-p.measureText(clock))*.5f;
            Rect bounds=new Rect();
            Paint ink=new Paint(p);
            ink.setTextAlign(Paint.Align.LEFT);
            for (int i=0;i<clock.length();i++) {
                float start=x;
                x+=advances[i];
                if (!Character.isDigit(clock.charAt(i))) continue;
                p.getTextBounds(clock,i,i+1,bounds);
                int width=bounds.width()+4;
                int height=Math.max(4,Math.round(bounds.height()*.27f)+2);
                Bitmap mask=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
                new Canvas(mask).drawText(clock,i,i+1,2-bounds.left,2-bounds.top,ink);
                int[] profile=new int[width];
                int left=width,right=-1;
                for (int col=0;col<width;col++) {
                    int row=0;
                    while (row<height && Color.alpha(mask.getPixel(col,row))<64) row++;
                    profile[col]=row;
                    if (row<height) {
                        left=Math.min(left,col);
                        right=col;
                    }
                }
                mask.recycle();
                if (right<=left) continue;
                float center=start+bounds.left-2+(left+right+1)*.5f;
                Snow.Cap cap=new Snow.Cap(center,baseline+bounds.top-2,right-left+1);
                for (int j=0;j<Snow.N;j++) {
                    int sample=Math.round(left+(right-left)*(.03f+.94f*j/(Snow.N-1)));
                    cap.surface[j]=profile[sample];
                }
                numbers.append(clock.charAt(i));
                next.add(cap);
            }
            snow.replaceDigits(numbers.toString(),next);
        }

        void desktop(Canvas canvas) {
            long now=System.currentTimeMillis();
            boolean changed=now/60000!=minute;
            if (changed) {
                minute=now/60000;
                clock=android.text.format.DateFormat.getTimeFormat(getContext()).format(new Date(now));
                date=new SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(new Date(now));
            }
            p.setTextAlign(Paint.Align.CENTER);
            p.setTypeface(light);
            p.setColor(Color.WHITE);
            p.setTextSize(Math.min(h*.096f,w/(clock.length()*.66f)));
            if (changed) clockSurfaces(h*.207f);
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

        @Override void background(Canvas canvas) {
            canvas.drawBitmap(background,0,0,null);
            canvas.save();
            canvas.scale(d,d);
            desktop(canvas);
            canvas.restore();
        }
    }
}
