package io.github.ramadaneg.sakina;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;

/**
 * The picker's list: whatever is bundled in assets/adhan/, plus the user's own file.
 * assets/adhan/voices.txt carries the display name and the licence line per key:
 *   key|الاسم|سطر الرخصة
 * Missing or empty means "nothing bundled", which is a state the app handles.
 */
final class Voices {
    /** JSON array for the page: [{key,name,licence}] plus the device entry. */
    static String json(Context c) {
        List<String> keys = AdhanPlayer.bundled(c);
        String[] names = new String[keys.size()];
        String[] licences = new String[keys.size()];
        for (int i = 0; i < keys.size(); i++) {
            names[i] = keys.get(i);
            licences[i] = "";
        }
        readManifest(c, keys, names, licences);
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < keys.size(); i++) {
            if (i > 0) b.append(',');
            b.append("{\"key\":").append(q(keys.get(i)))
                    .append(",\"name\":").append(q(names[i]))
                    .append(",\"licence\":").append(q(licences[i])).append('}');
        }
        if (b.length() > 1) b.append(',');
        b.append("{\"key\":\"device\",\"name\":\"من جهازك\",\"licence\":\"\"}]");
        return b.toString();
    }

    /** The credit lines for the licences screen. */
    static String credits(Context c) {
        List<String> keys = AdhanPlayer.bundled(c);
        String[] names = new String[keys.size()];
        String[] licences = new String[keys.size()];
        for (int i = 0; i < keys.size(); i++) {
            names[i] = keys.get(i);
            licences[i] = "";
        }
        readManifest(c, keys, names, licences);
        StringBuilder b = new StringBuilder();
        if (keys.isEmpty()) {
            b.append("مفيش صوت أذان مدمج في النسخة دي.\n");
            b.append("تقدر تختار ملف من موبايلك من «صوت الأذان ← من جهازك».\n\n");
        } else {
            b.append("أصوات الأذان\n\n");
            for (int i = 0; i < keys.size(); i++) {
                b.append(arabic(i + 1)).append(") ").append(names[i]);
                if (i == 0) b.append(" (الصوت الافتراضي)");
                b.append('\n');
                if (!licences[i].isEmpty()) b.append(licences[i]).append('\n');
                b.append('\n');
            }
        }
        b.append("الخطوط\n\n");
        b.append("Amiri، Cairo، Noto Naskh Arabic، IBM Plex Sans Arabic، Reem Kufi، Tajawal\n");
        b.append("كلها بترخيص SIL Open Font License 1.1، والنص الكامل في fonts/OFL.txt.\n");
        return b.toString();
    }

    private static void readManifest(Context c, List<String> keys, String[] names, String[] licences) {
        try {
            InputStream in = c.getAssets().open("adhan/voices.txt");
            BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\|");
                if (parts.length < 2) continue;
                int i = keys.indexOf(parts[0].trim());
                if (i < 0) continue;
                names[i] = parts[1].trim();
                if (parts.length > 2) licences[i] = parts[2].trim();
            }
            r.close();
        } catch (Exception ignored) {
        }
    }

    private static String arabic(int n) {
        String[] d = {"٠", "١", "٢", "٣", "٤", "٥", "٦", "٧", "٨", "٩"};
        StringBuilder b = new StringBuilder();
        for (char ch : String.valueOf(n).toCharArray()) b.append(d[ch - '0']);
        return b.toString();
    }

    private static String q(String s) {
        if (s == null) return "\"\"";
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            if (ch == '"' || ch == '\\') b.append('\\').append(ch);
            else if (ch == '\n') b.append("\\n");
            else b.append(ch);
        }
        return b.append('"').toString();
    }
}
