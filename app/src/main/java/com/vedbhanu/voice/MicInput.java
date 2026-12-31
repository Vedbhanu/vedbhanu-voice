package com.vedbhanu.voice;

import android.annotation.SuppressLint;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.AudioRecordingConfiguration;
import android.media.MediaRecorder;
import android.os.Build;
import java.io.IOException;

final class MicInput implements AudioInput {
    private final AudioRecord rec;
    private short[] buf = new short[0];

    @SuppressLint("MissingPermission") // checked by BubbleService before listening starts
    MicInput() throws IOException {
        int min = AudioRecord.getMinBufferSize(16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000, AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 32000));
        if (rec.getState() != AudioRecord.STATE_INITIALIZED) {
            rec.release();
            throw new IOException("The microphone is not available");
        }
        rec.startRecording();
        if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            rec.release();
            throw new IOException("Another app is using the microphone");
        }
    }

    @Override public int read(float[] out) {
        if (buf.length < out.length) buf = new short[out.length];
        int n = rec.read(buf, 0, out.length);
        for (int i = 0; i < n; i++) out[i] = buf[i] / 32768f;
        return n;
    }

    @Override public boolean silenced() {
        if (Build.VERSION.SDK_INT < 29) return false;
        AudioRecordingConfiguration c = rec.getActiveRecordingConfiguration();
        return c != null && c.isClientSilenced();
    }

    @Override public void close() {
        try { rec.stop(); } catch (IllegalStateException ignored) { }
        rec.release();
    }
}
