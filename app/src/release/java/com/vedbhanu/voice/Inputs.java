package com.vedbhanu.voice;

import android.content.Context;
import java.io.IOException;

final class Inputs {
    private Inputs() {}
    static AudioInput open(Context c) throws IOException { return new MicInput(); }
}
