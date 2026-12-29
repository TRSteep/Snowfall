package com.trsteep.snowfall;

import android.content.Intent;
import android.media.projection.*;
import android.os.*;

public class MenuActivity extends StartActivity {
    private static final int SCREEN=10;
    private boolean waiting,away;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        waiting=state!=null && state.getBoolean("waiting");
        away=waiting;
    }
    @Override void content() {
        option("Сделать снимок рабочего стола",
                "Разрешите захват всего экрана. Через 2 секунды Snowfall Copy сделает один снимок. Оставайтесь на рабочем столе до сообщения о готовности, затем вернитесь сюда. Снимок хранится только в памяти.",()->{
                MediaProjectionManager m=getSystemService(MediaProjectionManager.class);
                Intent request=Build.VERSION.SDK_INT>=34 ?
                    m.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay()) :
                    m.createScreenCaptureIntent();
                startActivityForResult(request,SCREEN);
            });
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if (request==SCREEN && result==RESULT_OK && data!=null) {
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
        if (!away) return;
        if (waiting && MainActivity.snapshot!=null) {
            waiting=false;
            startActivity(new Intent(this,MainActivity.class));
        } else if (waiting) {
            stopService(new Intent(this,CaptureService.class));
            waiting=false;
            message("Снимок отменён. Дождитесь завершения захвата перед возвратом.");
        }
    }
}
