package com.xcluice.digitalwellbeing;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/** Soft brown noise made on the phone, so it works offline and needs no audio files. */
final class Noise {
    private volatile boolean on;
    private Thread thread;

    boolean playing() { return on; }

    void start() {
        if (on) return;
        on = true;
        thread = new Thread(new Runnable() {
            @Override public void run() { play(); }
        });
        thread.start();
    }

    void stop() {
        on = false;
        if (thread != null) {
            try { thread.join(500); } catch (InterruptedException ignored) {}
            thread = null;
        }
    }

    private void play() {
        final int rate = 22050;
        AudioTrack t = null;
        try {
            int min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(Math.max(min, 8192))
                    .build();
            t.play();
            short[] buf = new short[2048];
            Random r = new Random();
            float level = 0, fade = 0;
            while (on) {
                for (int i = 0; i < buf.length; i++) {
                    level = (level + (r.nextFloat() * 2 - 1) * 0.02f) / 1.02f;
                    fade = Math.min(1f, fade + 1f / rate);
                    buf[i] = (short) (Math.max(-1f, Math.min(1f, level * 3.2f)) * 9000 * fade);
                }
                t.write(buf, 0, buf.length);
            }
        } catch (Exception ignored) {
            on = false;
        } finally {
            if (t != null) t.release();
        }
    }
}
