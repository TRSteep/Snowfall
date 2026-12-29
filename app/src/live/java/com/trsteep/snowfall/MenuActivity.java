package com.trsteep.snowfall;

import android.content.*;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;

public class MenuActivity extends StartActivity {
    private static final int OVERLAY=11;
    private Button stop;
    @Override void content() {
        option("Запустить снег поверх окон",
                "Разрешите Snowfall Live отображаться поверх других окон. Нажмите «Разметка», отметьте центры значков и нажмите «Готово». Снег виден и в приложениях. Чтобы выключить его, нажмите ×.",this::overlay);
        stop=new Button(this);
        stop.setText("Выключить снег поверх окон");
        stop.setOnClickListener(v->stopOverlay());
        panel.addView(stop);
    }
    private void stopOverlay() {
        stopService(new Intent(this,OverlayService.class));
        stop.setVisibility(View.GONE);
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
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==OVERLAY) {
            if (Settings.canDrawOverlays(this)) overlay();
            else message("Отображение поверх окон не разрешено");
        }
    }
    @Override protected void onResume() {
        super.onResume();
        stop.setVisibility(OverlayService.running?View.VISIBLE:View.GONE);
    }
}
