package com.trsteep.snowfall;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public class MenuActivity extends Activity {
    private static final int SCREEN=10, OVERLAY=11;
    private LinearLayout panel;
    private Button stop;
    private boolean waiting,away;
    private int dp(int value) { return Math.round(value*getResources().getDisplayMetrics().density); }

    private TextView label(String text,int size,int color) {
        TextView v=new TextView(this);
        v.setText(text);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        return v;
    }
    private void option(String title,String details,Runnable run) {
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
        waiting=state!=null && state.getBoolean("waiting");
        away=waiting;
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xff102f53,0xff06142b}));
        panel=new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(dp(21),dp(52),dp(21),dp(48));
        scroll.addView(panel);
        panel.addView(label("❄  Snowfall",36,Color.WHITE));
        TextView intro=label("Где запустить снегопад?",19,0xffacd9f5);
        intro.setPadding(0,dp(8),0,dp(28));
        panel.addView(intro);
        option("1. Имитация","Без разрешений. Случайные значки приложений и папки в новой раскладке.",()->showScene(false));
        option("2. Копия рабочего стола","Нужен разовый захват экрана. Снег ляжет на снимок. Значки на нём не открывают приложения.",this::capture);
        option("3. Реальный рабочий стол","Нужно разрешение «Поверх других окон». Снег будет виден и в приложениях, пока вы его не выключите.",this::overlay);
        stop=new Button(this);
        stop.setText("Выключить снег поверх окон");
        stop.setOnClickListener(v->stopOverlay());
        panel.addView(stop);
        setContentView(scroll);
    }
    private void stopOverlay() {
        stopService(new Intent(this,OverlayService.class));
        stop.setVisibility(View.GONE);
    }
    private void showScene(boolean copy) {
        stopOverlay();
        startActivity(new Intent(this,MainActivity.class).putExtra("copy",copy));
    }
    private void capture() {
        stopOverlay();
        new AlertDialog.Builder(this).setTitle("Один снимок рабочего стола")
            .setMessage("Выберите весь экран. Snowfall откроет рабочий стол и сделает один снимок через 2 секунды. Не открывайте другие окна. После снимка вернитесь в Snowfall через недавние приложения. Снимок останется только в памяти.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Продолжить",(d,i)->{
                MediaProjectionManager m=getSystemService(MediaProjectionManager.class);
                Intent request=Build.VERSION.SDK_INT>=34 ?
                    m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()) :
                    m.createScreenCaptureIntent();
                startActivityForResult(request,SCREEN);
            }).show();
    }
    private void overlay() {
        if (Settings.canDrawOverlays(this)) {
            startForegroundService(new Intent(this,OverlayService.class));
            home();
        } else {
            try {
                startActivityForResult(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:"+getPackageName())),OVERLAY);
            } catch(ActivityNotFoundException e) { message("Разрешение недоступно на этом устройстве"); }
        }
    }
    private void home() {
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
    private void message(String s) { Toast.makeText(this,s,Toast.LENGTH_LONG).show(); }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==OVERLAY) {
            if (Settings.canDrawOverlays(this)) overlay();
            else message("Отображение поверх окон не разрешено");
        } else if (request==SCREEN && result==RESULT_OK && data!=null) {
            waiting=true;
            away=false;
            MainActivity.snapshot=null;
            startForegroundService(new Intent(this,CaptureService.class).putExtra("grant",data));
            home();
        }
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("waiting",waiting);
    }
    @Override protected void onStop() {
        if (waiting) away=true;
        super.onStop();
    }
    @Override protected void onResume() {
        super.onResume();
        stop.setVisibility(OverlayService.running?View.VISIBLE:View.GONE);
        if (!away) return;
        if (waiting && MainActivity.snapshot!=null) {
            waiting=false;
            showScene(true);
        } else if (waiting) {
            stopService(new Intent(this,CaptureService.class));
            waiting=false;
            message("Снимок отменён. Дождитесь завершения захвата перед возвратом.");
        }
    }
}
