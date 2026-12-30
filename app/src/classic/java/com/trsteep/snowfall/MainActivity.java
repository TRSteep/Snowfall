package com.trsteep.snowfall;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.text.SimpleDateFormat;
import org.json.*;

public class MainActivity extends Activity {
    private static final int PHOTO=12;
    private Scene scene;
    private Wallpaper wallpaper;
    private LinearLayout toolbar;
    private boolean busy;
    private final Random random=new Random();
    private final ArrayList<Entry> catalog=new ArrayList<>();
    private DesktopGrid<Entry> original;
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }
    private void message(String text) { Toast.makeText(this,text,Toast.LENGTH_SHORT).show(); }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        wallpaper=new Wallpaper(getApplicationContext());
        FrameLayout root=new FrameLayout(this);
        scene=new Scene(this);
        root.addView(scene);
        toolbar=new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER);
        GradientDrawable glass=new GradientDrawable();
        glass.setColor(0xc9142b48);
        glass.setStroke(dp(1),0x60d8efff);
        glass.setCornerRadius(dp(24));
        toolbar.setBackground(glass);
        root.addView(toolbar,new FrameLayout.LayoutParams(-2,dp(48),Gravity.TOP|Gravity.CENTER_HORIZONTAL));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->
                toolbar.setTranslationY((b-t)*.314f-toolbar.getHeight()*.5f));
        setContentView(root);
        actions();
        load(false);
    }

    private void button(String title,Runnable action) {
        Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);
        b.setAllCaps(false);
        b.setText(title);
        b.setTextSize(14);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(12),0,dp(12),0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setSingleLine();
        b.setOnClickListener(v->{ if (!busy) action.run(); });
        toolbar.addView(b,new LinearLayout.LayoutParams(-2,-1,1));
    }

    private void actions() {
        toolbar.removeAllViews();
        if (scene.arranging) {
            button("Отмена",()->finishEditing(false));
            if (getPreferences(0).contains("grid"))
                button("Вернуть мои",()->{ restore(); scene.rebuildCaps(); });
            button("Готово",()->finishEditing(true));
        } else {
            button("Обои",this::chooseWallpaper);
            button("↻ Обновить",()->load(true));
            button("Значки",()->edit(-1));
        }
    }

    private void chooseWallpaper() {
        Runnable pick=()->{
            Intent chooser=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*")
                    .addCategory(Intent.CATEGORY_OPENABLE);
            try { startActivityForResult(chooser,PHOTO); }
            catch (ActivityNotFoundException ex) { message("Не удалось открыть выбор файла"); }
        };
        if (scene.photo==null) { pick.run(); return; }
        new AlertDialog.Builder(this).setTitle("Обои Classic")
            .setItems(new String[]{"Выбрать изображение","Вернуть зимний пейзаж"},(dlg,i)->{
                if (i==0) pick.run();
                else { wallpaper.reset(); scene.photo=null; scene.invalidate(); }
            }).show();
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PHOTO || result!=RESULT_OK || data==null || data.getData()==null) return;
        Uri uri=data.getData();
        busy=true;
        new Thread(()->{
            try {
                Bitmap photo=wallpaper.importImage(uri);
                runOnUiThread(()->{ scene.photo=photo; busy=false; scene.invalidate(); });
            } catch (java.io.IOException | RuntimeException e) {
                runOnUiThread(()->{ busy=false; message("Не удалось открыть обои"); });
            }
        },"Wallpaper").start();
    }

    private void load(boolean refresh) {
        busy=true;
        new Thread(()->{
            PackageManager pm=getPackageManager();
            Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            ArrayList<Entry> entries=new ArrayList<>();
            for (ResolveInfo app:pm.queryIntentActivities(query,0)) {
                ActivityInfo info=app.activityInfo;
                if (!info.exported || getPackageName().equals(info.packageName)) continue;
                ComponentName component=new ComponentName(info.packageName,info.name);
                Entry item=new Entry();
                item.id=component.flattenToString();
                item.name=app.loadLabel(pm).toString();
                item.launch=Intent.makeMainActivity(component);
                item.info=app;
                entries.add(item);
            }
            entries.sort(Comparator.comparing(e->e.name,String.CASE_INSENSITIVE_ORDER));
            Bitmap photo=null;
            if (!refresh) {
                try { photo=wallpaper.read(); } catch (java.io.IOException ignored) {}
            }
            Bitmap saved=photo;
            runOnUiThread(()->{
                if (isDestroyed() || isFinishing()) return;
                if (!refresh) scene.photo=saved;
                catalog.clear();
                catalog.addAll(entries);
                if (refresh || !getPreferences(0).getBoolean("manual",false) || !restore())
                    scene.grid.shuffle(catalog,random);
                if (refresh) getPreferences(0).edit().putBoolean("manual",false).apply();
                scene.rebuildCaps();
                busy=false;
            });
        },"DesktopApps").start();
    }

    private boolean restore() {
        Map<String,Entry> byId=new HashMap<>();
        for (Entry e:catalog) byId.put(e.id,e);
        DesktopGrid<Entry> result=new DesktopGrid<>();
        try {
            JSONArray rows=new JSONArray(getPreferences(0).getString("grid","[]"));
            if (rows.length()!=DesktopGrid.COUNT) return false;
            for (int i=0;i<rows.length();i++) {
                JSONArray ids=rows.getJSONArray(i);
                for (int j=0;j<ids.length();j++) {
                    Entry e=byId.remove(ids.getString(j));
                    if (e!=null) result.cells.get(i).add(e);
                }
            }
        } catch (JSONException e) { return false; }
        scene.grid=result;
        return true;
    }

    private void edit(int drag) {
        if (busy || scene.arranging) return;
        original=scene.grid;
        scene.grid=new DesktopGrid<>();
        for (int i=0;i<DesktopGrid.COUNT;i++)
            scene.grid.cells.get(i).addAll(original.cells.get(i));
        scene.arranging=true;
        scene.drag=drag;
        actions();
        if (drag<0) message("Нажмите на место для выбора или перетащите значок");
    }

    private void finishEditing(boolean save) {
        if (save) {
            JSONArray rows=new JSONArray();
            for (List<Entry> cell:scene.grid.cells) {
                JSONArray ids=new JSONArray();
                for (Entry e:cell) ids.put(e.id);
                rows.put(ids);
            }
            getPreferences(0).edit().putBoolean("manual",true).putString("grid",rows.toString()).apply();
        } else scene.grid=original;
        original=null;
        scene.arranging=false;
        scene.drag=-1;
        scene.rebuildCaps();
        actions();
    }

    private void select(int index) {
        ArrayAdapter<Entry> choices=new ArrayAdapter<Entry>(this,android.R.layout.simple_list_item_1,
                new ArrayList<>(catalog)) {
            @Override public View getView(int pos,View convert,ViewGroup parent) {
                TextView row=(TextView)super.getView(pos,convert,parent);
                Entry e=getItem(pos);
                android.graphics.drawable.Drawable icon=e.info.loadIcon(getPackageManager());
                icon.setBounds(0,0,dp(34),dp(34));
                row.setCompoundDrawables(icon,null,null,null);
                row.setCompoundDrawablePadding(dp(12));
                return row;
            }
        };
        EditText search=new EditText(this);
        search.setHint("Найти приложение");
        search.setSingleLine();
        search.setPadding(dp(20),dp(10),dp(20),dp(10));
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            public void onTextChanged(CharSequence s,int start,int before,int count) {}
            public void afterTextChanged(android.text.Editable s) { choices.getFilter().filter(s); }
        });
        AlertDialog.Builder picker=new AlertDialog.Builder(this).setCustomTitle(search)
                .setAdapter(choices,(dlg,i)->{
                    scene.grid.choose(index,choices.getItem(i));
                    scene.rebuildCaps();
                }).setNegativeButton("Отмена",null);
        if (!scene.grid.cells.get(index).isEmpty())
            picker.setNeutralButton("Убрать с экрана",(dlg,i)->{
                scene.grid.cells.get(index).clear();
                scene.rebuildCaps();
            });
        picker.show();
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
        String name,id;
        ResolveInfo info;
        Intent launch;
        @Override public String toString() { return name; }
    }

    final class Scene extends SnowView {
        DesktopGrid<Entry> grid=new DesktopGrid<>();
        Bitmap background,photo;
        long minute=-1;
        String clock,date;
        final Typeface light=Typeface.create("sans-serif-light",Typeface.NORMAL);
        boolean arranging;
        int pressed=-1,drag=-1;
        float touchX,touchY,startX,startY;
        boolean moved;

        Scene(Context context) {
            super(context);
            setClickable(true);
            setContentDescription("Snowfall");
        }
        float cx(int i) { return w*(.155f+.23f*(i%4)); }
        float top(int i) { return h*(.42f+(i/4)*.132f+(i>=12?.03f:0)); }
        int cellAt(float x,float y) {
            for (int i=0;i<DesktopGrid.COUNT;i++)
                if (Math.abs(x-cx(i))<=w*.115f && Math.abs(y-top(i)-size*.5f)<=h*.066f) return i;
            return -1;
        }

        @Override protected void onSizeChanged(int x,int y,int oldX,int oldY) {
            background=Landscape.draw(x,y,d);
            super.onSizeChanged(x,y,oldX,oldY);
        }
        @Override void layoutScene() {
            super.layoutScene();
            minute=-1;
            rebuildCaps();
        }

        void loadIcon(Entry item) {
            if (item.icon!=null) return;
            int px=(int)(60*d);
            item.icon=Bitmap.createBitmap(px,px,Bitmap.Config.ARGB_8888);
            android.graphics.drawable.Drawable icon=item.info.loadIcon(getPackageManager());
            icon.setBounds(0,0,px,px);
            icon.draw(new Canvas(item.icon));
        }
        void rebuildCaps() {
            if (snow==null) return;
            snow.caps.clear();
            for (int i=0;i<DesktopGrid.COUNT;i++) {
                List<Entry> items=grid.cells.get(i);
                if (items.isEmpty()) continue;
                for (int j=0;j<Math.min(4,items.size());j++) loadIcon(items.get(j));
                Snow.Cap cap=new Snow.Cap(cx(i),top(i),size);
                if (items.size()==1) {
                    Bitmap icon=items.get(0).icon;
                    for (int j=0;j<Snow.N;j++) {
                        int col=(int)((.03f+j*cap.step/size)*(icon.getWidth()-1));
                        for (int row=0;row<icon.getHeight()/2;row++) {
                            if (Color.alpha(icon.getPixel(col,row))>=128) {
                                cap.surface[j]=size*row/icon.getHeight();
                                break;
                            }
                        }
                    }
                } else cap.outline(true);
                snow.caps.add(cap);
            }
            invalidate();
        }

        void open(Entry item) {
            try { getContext().startActivity(item.launch); }
            catch (ActivityNotFoundException | SecurityException e) { message("Не удалось открыть приложение"); }
        }
        void tap(int index) {
            List<Entry> items=grid.cells.get(index);
            if (arranging) select(index);
            else if (items.size()==1) open(items.get(0));
            else if (!items.isEmpty()) {
                String[] names=new String[items.size()];
                for(int i=0;i<names.length;i++) names[i]=items.get(i).name;
                new AlertDialog.Builder(getContext()).setTitle("Приложения")
                    .setItems(names,(dialog,i)->open(items.get(i))).show();
            }
        }
        final Runnable hold=()->{
            if (pressed>=0 && !moved && !busy) {
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                edit(pressed);
            }
        };
        @Override public boolean onTouchEvent(MotionEvent e) {
            touchX=e.getX()/d;
            touchY=e.getY()/d;
            int cell=cellAt(touchX,touchY);
            switch(e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    pressed=cell;
                    startX=touchX;
                    startY=touchY;
                    moved=false;
                    if (!arranging && cell>=0 && !grid.cells.get(cell).isEmpty())
                        postDelayed(hold,ViewConfiguration.getLongPressTimeout());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.hypot(touchX-startX,touchY-startY)>7) {
                        moved=true;
                        removeCallbacks(hold);
                        if (pressed>=0 && !grid.cells.get(pressed).isEmpty()) {
                            if (!arranging) edit(pressed);
                            if (arranging) drag=pressed;
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    removeCallbacks(hold);
                    if (drag>=0 && cell>=0 && cell!=drag) grid.move(drag,cell);
                    else if (drag<0 && !busy && !moved && pressed>=0 && pressed==cell) {
                        performClick();
                        tap(cell);
                    }
                    drag=pressed=-1;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    removeCallbacks(hold);
                    drag=pressed=-1;
                    break;
            }
            invalidate();
            return true;
        }

        @Override protected void onDraw(Canvas canvas) {
            if (!arranging) { super.onDraw(canvas); return; }
            background(canvas);
            last=0;
        }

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
            if (photo!=null) p.setShadowLayer(4,0,1,0xb0001328);
            canvas.drawText(clock,w/2,h*.207f,p);
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(16);
            canvas.drawText(date,w/2,h*.248f,p);
            p.clearShadowLayer();
            p.setTextSize(12);
            p.setColor(0x35cee8ff);
            rect.set(w*.035f,h*.846f-12,w*.965f,h*.846f+size+12);
            canvas.drawRoundRect(rect,28,28,p);
            int target=drag<0?-1:cellAt(touchX,touchY);
            for (int i=0;i<DesktopGrid.COUNT;i++) {
                float x=cx(i)-size*.5f,y=top(i);
                boolean empty=grid.cells.get(i).isEmpty() || i==drag;
                if (arranging) {
                    rect.set(x-4,y-4,x+size+4,y+size+4);
                    p.setColor(i==target?0xb85ac9fa:0x49c9e5ff);
                    canvas.drawRoundRect(rect,18,18,p);
                    if (empty) {
                        p.setColor(0xddffffff);
                        p.setTextSize(26);
                        canvas.drawText("+",cx(i),y+size*.5f+9,p);
                        p.setTextSize(12);
                    }
                }
                if (!empty) drawCell(canvas,i,x,y,i<12);
            }
            if (drag>=0) drawCell(canvas,drag,touchX-size*.5f,touchY-size*.5f,false);
        }

        void drawCell(Canvas canvas,int i,float x,float y,boolean showLabel) {
            List<Entry> items=grid.cells.get(i);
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
                label=items.size()==2?"Приложения":"Ещё";
            }
            if (showLabel) {
                p.setColor(Color.WHITE);
                p.setShadowLayer(3,0,1,0xff001127);
                int count=p.breakText(label,true,w*.21f,null);
                if (count<label.length()) label=label.substring(0,Math.max(0,count-1))+"…";
                canvas.drawText(label,x+size/2,y+size+16,p);
                p.clearShadowLayer();
            }
        }

        @Override void background(Canvas canvas) {
            if (photo==null) canvas.drawBitmap(background,0,0,null);
            else {
                float scale=Math.max((float)getWidth()/photo.getWidth(),(float)getHeight()/photo.getHeight());
                float dx=(getWidth()-photo.getWidth()*scale)*.5f;
                float dy=(getHeight()-photo.getHeight()*scale)*.5f;
                rect.set(dx,dy,getWidth()-dx,getHeight()-dy);
                p.setColor(Color.WHITE);
                canvas.drawBitmap(photo,null,rect,p);
                canvas.drawColor(0x45001024);
            }
            canvas.save();
            canvas.scale(d,d);
            desktop(canvas);
            canvas.restore();
        }
    }
}
