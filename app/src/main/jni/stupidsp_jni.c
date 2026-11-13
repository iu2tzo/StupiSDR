/* Ponte JNI verso il preprocessore di SpeexDSP (third_party/speexdsp, licenza BSD-3):
 * riduzione del rumore di fondo sull'audio demodulato, mono 16 bit.
 */
#include <jni.h>
#include <stdint.h>
#include "speex/speex_preprocess.h"

JNIEXPORT jlong JNICALL
Java_it_iu2tzo_stupisdr_SpeexNative_create(JNIEnv *env, jclass cls, jint frame, jint rate, jint suppressDb) {
    SpeexPreprocessState *st = speex_preprocess_state_init(frame, rate);
    if (st == NULL) {
        return 0;
    }
    int on = 1;
    int off = 0;
    int db = suppressDb;
    speex_preprocess_ctl(st, SPEEX_PREPROCESS_SET_DENOISE, &on);
    speex_preprocess_ctl(st, SPEEX_PREPROCESS_SET_NOISE_SUPPRESS, &db);
    speex_preprocess_ctl(st, SPEEX_PREPROCESS_SET_AGC, &off);
    speex_preprocess_ctl(st, SPEEX_PREPROCESS_SET_VAD, &off);
    speex_preprocess_ctl(st, SPEEX_PREPROCESS_SET_DEREVERB, &off);
    return (jlong) (intptr_t) st;
}

/* Elabora sul posto un blocco di esattamente "frame" campioni, a partire da "offset". */
JNIEXPORT void JNICALL
Java_it_iu2tzo_stupisdr_SpeexNative_process(JNIEnv *env, jclass cls, jlong handle, jshortArray block, jint offset) {
    SpeexPreprocessState *st = (SpeexPreprocessState *) (intptr_t) handle;
    if (st == NULL) {
        return;
    }
    jshort *p = (*env)->GetShortArrayElements(env, block, NULL);
    if (p == NULL) {
        return;
    }
    speex_preprocess_run(st, (spx_int16_t *) (p + offset));
    (*env)->ReleaseShortArrayElements(env, block, p, 0);
}

JNIEXPORT void JNICALL
Java_it_iu2tzo_stupisdr_SpeexNative_destroy(JNIEnv *env, jclass cls, jlong handle) {
    if (handle != 0) {
        speex_preprocess_state_destroy((SpeexPreprocessState *) (intptr_t) handle);
    }
}
