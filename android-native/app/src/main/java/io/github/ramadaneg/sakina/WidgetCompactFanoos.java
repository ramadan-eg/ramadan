package io.github.ramadaneg.sakina;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;

public class WidgetCompactFanoos extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        Widgets.refreshAll(c);
    }

    @Override public void onEnabled(Context c) {
        Alerts.scheduleAll(c);
        Widgets.refreshAll(c);
    }

    @Override public void onDisabled(Context c) {
        Widgets.refreshAll(c);
    }
}
