// Thin bridge from Java to the TinyASR C API. All calls come from the one engine thread.
#define _GNU_SOURCE
#include <jni.h>
#include <sched.h>
#include <stdio.h>
#include <string.h>
#include <time.h>
#include "tinyasr.h"

#define FN(ret, name) JNIEXPORT ret JNICALL Java_com_vedbhanu_voice_Engine_##name

static double now(void) {
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return (double)t.tv_sec + (double)t.tv_nsec / 1e9;
}

static void fail(JNIEnv *env, const char *msg) {
    jclass c = (*env)->FindClass(env, "java/io/IOException");
    if (c) (*env)->ThrowNew(env, c, msg);
}

// JSON is returned as raw UTF-8 bytes: NewStringUTF only takes "modified" UTF-8.
static jbyteArray bytes(JNIEnv *env, const char *s) {
    if (!s) s = "[]";
    jsize n = (jsize)strlen(s);
    jbyteArray a = (*env)->NewByteArray(env, n);
    if (a) (*env)->SetByteArrayRegion(env, a, 0, n, (const jbyte *)s);
    return a;
}

// Keeps the calling thread on the phone's fastest cores; returns how many there are (0 = unknown).
static int pin_to_big_cores(void) {
    int cap[CPU_SETSIZE], n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (!f) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++)
        if (max > 0 && cap[i] * 10 >= max * 9) { CPU_SET(i, &set); big++; }
    if (big > 0) sched_setaffinity(0, sizeof set, &set);
    return big;
}

FN(jlong, load)(JNIEnv *env, jclass c, jobject asr, jobject vad) {
    (void)c;
    char err[512] = "could not load the speech model";
    const uint8_t *a = (*env)->GetDirectBufferAddress(env, asr);
    const uint8_t *v = (*env)->GetDirectBufferAddress(env, vad);
    if (!a || !v) { fail(env, "model files are not mapped"); return 0; }
    tinyasr_models *m = tinyasr_load(a, (size_t)(*env)->GetDirectBufferCapacity(env, asr), v,
                                     (size_t)(*env)->GetDirectBufferCapacity(env, vad), err, sizeof err);
    if (!m) { fail(env, err); return 0; }
    int big = pin_to_big_cores();
    tinyasr_set_threads(m, big < 1 ? 1 : big > 4 ? 4 : (uint32_t)big);
    return (jlong)(intptr_t)m;
}

FN(void, unload)(JNIEnv *env, jclass c, jlong m) {
    (void)env; (void)c;
    tinyasr_free((tinyasr_models *)(intptr_t)m);
}

FN(jlong, start)(JNIEnv *env, jclass c, jlong m, jstring lang, jbyteArray words) {
    (void)c;
    char err[512] = "could not start listening";
    const char *l = (*env)->GetStringUTFChars(env, lang, NULL);
    if (!l) return 0;
    tinyasr_session *s = tinyasr_session_new((const tinyasr_models *)(intptr_t)m, l, now, 0, 1, err, sizeof err);
    (*env)->ReleaseStringUTFChars(env, lang, l);
    if (!s) { fail(env, err); return 0; }
    jsize n = (*env)->GetArrayLength(env, words);
    if (n > 0) {
        char buf[4096];
        if (n > (jsize)sizeof buf - 1) n = sizeof buf - 1;
        (*env)->GetByteArrayRegion(env, words, 0, n, (jbyte *)buf);
        buf[n] = 0;
        tinyasr_session_set_context(s, buf, NULL, NULL, 0);
    }
    return (jlong)(intptr_t)s;
}

FN(jbyteArray, push)(JNIEnv *env, jclass c, jlong s, jfloatArray pcm, jint n) {
    (void)c;
    jfloat *p = (*env)->GetFloatArrayElements(env, pcm, NULL);
    if (!p) return NULL;
    const char *json = tinyasr_session_push((tinyasr_session *)(intptr_t)s, p, (size_t)n);
    (*env)->ReleaseFloatArrayElements(env, pcm, p, JNI_ABORT);
    return bytes(env, json);
}

FN(jbyteArray, finish)(JNIEnv *env, jclass c, jlong s) {
    (void)c;
    return bytes(env, tinyasr_session_finish((tinyasr_session *)(intptr_t)s));
}

FN(void, close)(JNIEnv *env, jclass c, jlong s) {
    (void)env; (void)c;
    tinyasr_session_free((tinyasr_session *)(intptr_t)s);
}
