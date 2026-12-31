package com.vedbhanu.voice;

/** 16 kHz mono sound. read() blocks until it has samples and returns how many, or a value below 1 at the end. */
interface AudioInput {
    int read(float[] out);
    /** True when Android is feeding silence because another app holds the microphone. */
    boolean silenced();
    void close();
}
