package com.trsteep.snowfall;

import android.content.*;
import android.net.Uri;
import android.graphics.Bitmap;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.TextView;
import org.json.JSONArray;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;

public class MenuActivity extends StartActivity {
    private static final int OVERLAY=11;
    private Button stop;
    private TextView status;
    private boolean detecting;

    @Override void content() {
        option("Найти значки и запустить снег",
                "Один раз выберите полный скриншот рабочего стола без снега. Live найдёт значки и запомнит их расположение. Если переставите значки, выберите новый снимок.",this::chooseScreenshot);
        option("Запустить снег поверх окон",
                "Использовать сохранённые позиции. Снег виден и в приложениях. Чтобы выключить его, нажмите ×.",this::overlay);
        status=label("",15,0xffc4deef);
        panel.addView(status);
        stop=new Button(this);
        stop.setText("Выключить снег поверх окон");
        stop.setOnClickListener(v->stopOverlay());
        panel.addView(stop);
    }
    @Override void selected(Bitmap photo) {
        if (detecting) return;
        DisplayMetrics metrics=new DisplayMetrics();
        getSystemService(WindowManager.class).getDefaultDisplay().getRealMetrics(metrics);
        int w=Math.round(metrics.widthPixels/metrics.density);
        int h=Math.round(metrics.heightPixels/metrics.density);
        if (Math.abs((double)photo.getWidth()*h/(photo.getHeight()*w)-1)>.06) {
            message("Выберите полный скриншот этого экрана без обрезки");
            return;
        }
        detecting=true;
        status.setText("Ищу значки…");
        new Thread(()->{
            JSONArray marks=new JSONArray();
            for (IconFinder.Circle c:Screenshot.detect(photo,w,h))
                IconLayout.append(marks,c.x,c.y,c.r*2,w,h,c.square);
            photo.recycle();
            runOnUiThread(()->{
                detecting=false;
                if (isFinishing() || isDestroyed()) return;
                if (marks.length()==0) {
                    status.setText("Значки не найдены. Попробуйте другой снимок или разметку вручную.");
                    return;
                }
                IconLayout.save(this,marks);
                status.setText("Найдено значков: "+marks.length());
                if (hasWindowFocus()) overlay();
            });
        },"FindIcons").start();
    }
    private void stopOverlay() {
        stopService(new Intent(this,OverlayService.class));
        stop.setVisibility(View.GONE);
    }
    private void overlay() {
        if (detecting) return;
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
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==OVERLAY) {
            if (Settings.canDrawOverlays(this)) overlay();
            else message("Отображение поверх окон не разрешено");
        }
    }
    @Override protected void onResume() {
        super.onResume();
        if (!detecting) status.setText(IconLayout.read(this).equals("[]")
                ? "Для автоматической разметки выберите скриншот."
                : "Расположение значков сохранено.");
        stop.setVisibility(OverlayService.running?View.VISIBLE:View.GONE);
    }
}
