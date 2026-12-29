package com.trsteep.snowfall;

import android.app.*;
import android.content.Intent;
import android.os.IBinder;

abstract class SnowService extends Service {
    @Override public IBinder onBind(Intent i) { return null; }

    void foreground(int id,String title) {
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("snow","Snowfall",NotificationManager.IMPORTANCE_LOW));
        PendingIntent menu=PendingIntent.getActivity(this,0,new Intent(this,MenuActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent close=PendingIntent.getService(this,id,new Intent(this,getClass()).setAction("stop"),
                PendingIntent.FLAG_IMMUTABLE);
        startForeground(id,new Notification.Builder(this,"snow")
                .setContentTitle(title).setSmallIcon(R.drawable.ic_snow)
                .setContentIntent(menu).setOngoing(true)
                .addAction(new Notification.Action.Builder(null,"Остановить",close).build()).build());
    }
}
