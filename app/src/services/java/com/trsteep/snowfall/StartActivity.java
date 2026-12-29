package com.trsteep.snowfall;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;

abstract class StartActivity extends Activity {
    private static final int PICK=41;
    private boolean loading;
    abstract void selected(Bitmap photo);
    void chooseScreenshot() {
        if (loading) return;
        Intent open=new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        try { startActivityForResult(open,PICK); }
        catch (ActivityNotFoundException e) { message("Не найдено приложение для выбора файла"); }
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request!=PICK || result!=RESULT_OK || data==null || data.getData()==null) return;
        loading=true;
        new Thread(()->{
            Bitmap image=null;
            try {
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inJustDecodeBounds=true;
                try (java.io.InputStream in=getContentResolver().openInputStream(data.getData())) {
                    BitmapFactory.decodeStream(in,null,options);
                }
                int w=options.outWidth,h=options.outHeight;
                if (w>0 && h>0 && w<=32768 && h<=32768) {
                    options.inSampleSize=1;
                    while (Math.max(w,h)/options.inSampleSize>4096 ||
                            (long)w*h/options.inSampleSize/options.inSampleSize>8000000)
                        options.inSampleSize*=2;
                    options.inJustDecodeBounds=false;
                    try (java.io.InputStream in=getContentResolver().openInputStream(data.getData())) {
                        image=BitmapFactory.decodeStream(in,null,options);
                    }
                }
            } catch (java.io.IOException | RuntimeException ignored) { }
            Bitmap decoded=image;
            runOnUiThread(()->{
                loading=false;
                if (isFinishing() || isDestroyed()) return;
                if (decoded==null) message("Не удалось прочитать изображение. Выберите скриншот PNG или JPEG.");
                else selected(decoded);
            });
        },"ReadScreenshot").start();
    }
    LinearLayout panel;
    abstract void content();
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    TextView label(String text,int size,int color) {
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        return v;
    }
    void option(String title,String details,Runnable run) {
        LinearLayout card=new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18),dp(18),dp(16),dp(18));
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(0xf2193658);
        bg.setStroke(dp(1),0x664ba6cb);
        bg.setCornerRadius(dp(20));
        card.setBackground(bg);
        TextView header=label(title,18,Color.WHITE);
        header.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(header);
        TextView body=label(details,14,0xffc4deef);
        body.setPadding(0,dp(7),0,0);
        card.addView(body);
        card.setFocusable(true);
        card.setOnClickListener(v->run.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.bottomMargin=dp(12);
        panel.addView(card,lp);
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff102f53,0xff06142b}));
        panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(21),dp(52),dp(21),dp(48));
        scroll.addView(panel);
        panel.addView(label("❄  "+getTitle(),32,Color.WHITE));
        panel.addView(new Space(this),-1,dp(24));
        content();
        setContentView(scroll);
    }
    void home() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    void message(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

}
