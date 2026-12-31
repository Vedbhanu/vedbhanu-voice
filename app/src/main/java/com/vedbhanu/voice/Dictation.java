package com.vedbhanu.voice;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * One dictation at a time. A microphone thread queues sound and the engine thread turns it into text, so the first
 * words are kept even while the model is still loading. All public methods and callbacks run on the main thread.
 */
final class Dictation {
    interface Listener {
        void onLive(String text);
        void onLevel(float level);
        void onLimit();
        /** text is empty when no speech was heard; error is null unless something failed. */
        void onDone(String text, String error);
    }

    private static final String TAG = "vedVoice";
    private static final float[] END = new float[0];
    private static final int CHUNK = 1600;                 // 100 ms
    private static final int MAX_CHUNKS = 10 * 60 * 5;     // 5 minutes
    private static final long KEEP_MODEL_MS = 5 * 60_000;  // then give the memory back

    private final Context context;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final HandlerThread thread = new HandlerThread("engine");
    private final Handler engine;
    private long model; // engine thread only
    private final Runnable unload = this::unloadModel;
    private Run current;

    /** State of one dictation. */
    private static final class Run {
        final LinkedBlockingQueue<float[]> audio = new LinkedBlockingQueue<>();
        final Listener listener;
        volatile boolean stop, cancelled, silenced;
        volatile String micError;
        Run(Listener l) { listener = l; }
    }

    Dictation(Context c) {
        context = c;
        thread.start();
        engine = new Handler(thread.getLooper());
    }

    boolean busy() { return current != null; }

    void start(String lang, WordList words, Listener listener) {
        if (current != null) return;
        Run run = current = new Run(listener);
        new Thread(() -> record(run), "microphone").start();
        engine.removeCallbacks(unload);
        engine.post(() -> recognise(run, lang, words));
    }

    /** Stop listening and deliver the text through onDone. */
    void stop() { if (current != null) current.stop = true; }

    /** Throw the dictation away. No callback follows. */
    void cancel() {
        if (current == null) return;
        current.cancelled = true;
        current.stop = true;
        current = null;
    }

    void shutdown() {
        cancel();
        engine.post(() -> { unloadModel(); thread.quitSafely(); });
    }

    private void record(Run run) {
        AudioInput in = null;
        try {
            in = Inputs.open(context);
            float[] buf = new float[CHUNK];
            for (int i = 0; !run.stop; i++) {
                if (i >= MAX_CHUNKS) {
                    run.stop = true;
                    post(run, run.listener::onLimit);
                    break;
                }
                int n = in.read(buf);
                if (n < 1) { run.micError = "The microphone stopped"; break; }
                run.audio.add(Arrays.copyOf(buf, n));
                if (i == 5) run.silenced = in.silenced();
                float sum = 0;
                for (int k = 0; k < n; k++) sum += buf[k] * buf[k];
                float level = Math.min(1f, (float) Math.sqrt(sum / n) * 8f);
                post(run, () -> run.listener.onLevel(level));
            }
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "microphone", e);
            run.micError = e instanceof IOException ? e.getMessage() : "The microphone is not available";
        } finally {
            if (in != null) in.close();
            run.audio.add(END);
        }
    }

    private void recognise(Run run, String lang, WordList words) {
        String text = "", error = null;
        long session = 0;
        try {
            if (model == 0) {
                long t = System.nanoTime();
                model = Engine.load(map("model.tzf"), map("vad.onnx"));
                Log.i(TAG, "model loaded in " + (System.nanoTime() - t) / 1_000_000 + " ms");
            }
            session = Engine.start(model, lang, words.hints().getBytes(StandardCharsets.UTF_8));
            Transcript transcript = new Transcript();
            String shown = "";
            for (float[] a = run.audio.take(); a != END && !run.cancelled; a = run.audio.take()) {
                transcript.apply(utf8(Engine.push(session, a, a.length)));
                String live = words.fix(transcript.live());
                if (!live.equals(shown)) {
                    shown = live;
                    post(run, () -> run.listener.onLive(live));
                }
            }
            if (!run.cancelled) {
                transcript.apply(utf8(Engine.finish(session)));
                text = words.fix(transcript.result());
            }
        } catch (InterruptedException e) {
            error = "Stopped";
        } catch (Exception e) {
            Log.e(TAG, "recognition", e);
            error = "Speech recognition failed: " + e.getMessage();
            run.stop = true;
        } finally {
            if (session != 0) Engine.close(session);
            engine.postDelayed(unload, KEEP_MODEL_MS);
        }
        // Text that was heard is always delivered, even if the microphone failed part-way.
        if (text.isEmpty() && error == null) {
            error = run.silenced ? "Another app is using the microphone" : run.micError;
        }
        String t = text, err = error;
        main.post(() -> {
            if (run.cancelled) return;
            current = null;
            run.listener.onDone(t, err);
        });
    }

    private void post(Run run, Runnable r) {
        main.post(() -> { if (current == run) r.run(); });
    }

    private void unloadModel() {
        if (model != 0) Engine.unload(model);
        model = 0;
    }

    private static String utf8(byte[] b) { return new String(b, StandardCharsets.UTF_8); }

    private ByteBuffer map(String asset) throws IOException {
        try (AssetFileDescriptor fd = context.getAssets().openFd(asset);
             FileInputStream in = new FileInputStream(fd.getFileDescriptor())) {
            return in.getChannel().map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getLength());
        }
    }
}
