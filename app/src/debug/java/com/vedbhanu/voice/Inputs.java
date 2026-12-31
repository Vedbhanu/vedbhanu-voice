package com.vedbhanu.voice;

import android.content.Context;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;

/** Test builds only: if files/test.pcm exists (16 kHz mono 16-bit), it is heard instead of the microphone. */
final class Inputs {
    private Inputs() {}

    static AudioInput open(Context c) throws IOException {
        File f = new File(c.getFilesDir(), "test.pcm");
        if (!f.exists()) return new MicInput();
        ByteBuffer b = ByteBuffer.wrap(Files.readAllBytes(f.toPath())).order(ByteOrder.LITTLE_ENDIAN);
        return new AudioInput() {
            @Override public int read(float[] out) {
                for (int i = 0; i < out.length; i++) out[i] = b.remaining() >= 2 ? b.getShort() / 32768f : 0;
                try { Thread.sleep(out.length / 16); } catch (InterruptedException e) { return 0; }
                return out.length;
            }
            @Override public boolean silenced() { return false; }
            @Override public void close() { }
        };
    }
}
