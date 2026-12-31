package com.vedbhanu.voice;

import java.io.IOException;
import java.nio.ByteBuffer;

/** Native TinyASR calls. Use from one thread only. */
final class Engine {
    static { System.loadLibrary("vedvoice"); }
    private Engine() {}

    static native long load(ByteBuffer model, ByteBuffer vad) throws IOException;
    static native void unload(long model);
    static native long start(long model, String lang, byte[] words) throws IOException;
    static native byte[] push(long session, float[] pcm, int n);
    static native byte[] finish(long session);
    static native void close(long session);
}
