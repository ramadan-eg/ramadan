package io.github.ramadaneg.sakina;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        Alerts.scheduleAll(c);
        Widgets.refreshAll(c);
    }
}
