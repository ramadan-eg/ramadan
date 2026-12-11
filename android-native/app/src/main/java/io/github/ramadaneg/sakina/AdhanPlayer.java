package io.github.ramadaneg.sakina;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;

/**
 * One adhan player for the whole app. Every call stops whatever is already playing first,
 * so two prayers can never overlap or play twice.
 */
final class AdhanPlayer {
    /** Drop the licensed recording here as assets/adhan.mp3; the alert picks it up on its own. */
    private static final String ASSET = "adhan.mp3";
    private static MediaPlayer player;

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

    /** Starts the adhan if the recording is bundled. Returns false when there is no file yet. */
    static synchronized boolean play(Context c) {
        stop();
        AssetFileDescriptor afd = null;
        try {
            afd = c.getAssets().openFd(ASSET);
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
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
}
