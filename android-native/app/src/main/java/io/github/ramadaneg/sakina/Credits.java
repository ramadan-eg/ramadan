package io.github.ramadaneg.sakina;

import android.app.Activity;
import android.app.AlertDialog;

/** The licences the app has to show: the bundled adhan voices, and the fonts. */
final class Credits {
    static void show(Activity a) {
        if (a == null || a.isFinishing()) return;
        new AlertDialog.Builder(a)
                .setTitle("الحقوق والتراخيص")
                .setMessage(Voices.credits(a))
                .setPositiveButton("تمام", null)
                .show();
    }
}
