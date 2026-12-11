package io.github.ramadaneg.sakina;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import androidx.core.app.NotificationCompat;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (action != null && action.startsWith(Widgets.TICK)) {
            Widgets.refreshAll(c);
            return;
        }
        String prayer = intent.getStringExtra("prayer");
        if (prayer == null) prayer = "الصلاة";
        int lead = intent.getIntExtra("lead", 20);
        Alerts.ensureChannel(c);
        Intent open = new Intent(c, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(c, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean played = AdhanPlayer.play(c);
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, played ? Alerts.CHANNEL_ADHAN : Alerts.CHANNEL)
                .setSmallIcon(R.drawable.ic_mark)
                .setContentTitle("فاضل " + lead + " دقيقة على " + prayer)
                .setContentText("استعد للصلاة")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(prayer.hashCode(), b.build());
        Widgets.refreshAll(c);
    }
}
