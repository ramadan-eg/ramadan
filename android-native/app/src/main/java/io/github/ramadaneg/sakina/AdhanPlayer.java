package io.github.ramadaneg.sakina;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One adhan player for the whole app. Every call stops whatever is already playing first,
 * so two prayers can never overlap or play twice.
 *
 * Nothing about the voices is hardcoded: whatever mp3 files sit in assets/adhan/ are the
 * bundled voices, in alphabetical order. Dropping a licensed recording in there (plus a line
 * in assets/adhan/voices.txt for its display name and licence) adds it to the picker with no
 * code change. With no file bundled the only choice is the user's own file, and the alert
 * still rings with the notification channel's sound rather than going silent.
 */
final class AdhanPlayer {
    static final String DEVICE = "device";
    private static final String DEFAULT_ASSET = "adhan.mp3";
    private static MediaPlayer player;

    /** Keys of the bundled voices, alphabetical. Empty when nothing is bundled. */
    static List<String> bundled(Context c) {
        List<String> out = new ArrayList<>();
        try {
            AssetManager am = c.getAssets();
            String[] files = am.list("adhan");
            if (files == null) return out;
            Arrays.sort(files);
            for (String f : files) {
                if (f != null && f.toLowerCase().endsWith(".mp3")) out.add(f.substring(0, f.length() - 4));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    /** The voice a fresh install uses: the first bundled one, or the user's own file if none. */
    static String defaultVoice(Context c) {
        List<String> v = bundled(c);
        return v.isEmpty() ? DEVICE : v.get(0);
    }

    static synchronized boolean isPlaying() {
        return player != null;
    }

    static synchronized void stop() {
        if (player == null) return;
        try {
            if (player.isPlaying()) player.stop();
        } catch (Exception ignored) {
        }
        try {
            player.release();
        } catch (Exception ignored) {
        }
        player = null;
    }

    /** Plays the chosen voice; false only when nothing at all could be played. */
    static synchronized boolean play(Context c) {
        stop();
        String choice = Prefs.adhanVoice(c);
        if (DEVICE.equals(choice) && playUri(c)) return true;
        List<String> voices = bundled(c);
        if (voices.contains(choice) && playAsset(c, "adhan/" + choice + ".mp3")) return true;
        for (String v : voices) if (playAsset(c, "adhan/" + v + ".mp3")) return true;
        return playAsset(c, DEFAULT_ASSET);
    }

    /** Hears one voice without changing the saved choice. */
    static synchronized boolean preview(Context c, String voice) {
        stop();
        if (voice == null || DEVICE.equals(voice)) return play(c);
        if (playAsset(c, "adhan/" + voice + ".mp3")) return true;
        return play(c);
    }

    /** The adhan file the user picked in the system picker, if it is still readable. */
    private static boolean playUri(Context c) {
        String saved = Prefs.adhanUri(c);
        if (saved == null) return false;
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(attributes());
            mp.setDataSource(c, Uri.parse(saved));
            mp.setOnCompletionListener(p -> stop());
            mp.setOnErrorListener((p, what, extra) -> {
                stop();
                return true;
            });
            mp.prepare();
            mp.start();
            player = mp;
            return true;
        } catch (Exception e) {
            stop();   // deleted, moved or permission revoked: fall back to a bundled voice
            return false;
        }
    }

    private static boolean playAsset(Context c, String path) {
        AssetFileDescriptor afd = null;
        try {
            afd = c.getAssets().openFd(path);
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(attributes());
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            mp.setOnCompletionListener(p -> stop());
            mp.setOnErrorListener((p, what, extra) -> {
                stop();
                return true;
            });
            mp.prepare();
            mp.start();
            player = mp;
            return true;
        } catch (Exception e) {
            stop();
            return false;
        } finally {
            if (afd != null) try {
                afd.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static AudioAttributes attributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
    }
}
