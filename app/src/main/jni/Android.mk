LOCAL_PATH := $(call my-dir)
SPEEX := $(LOCAL_PATH)/../../../../third_party/speexdsp

include $(CLEAR_VARS)
LOCAL_MODULE := stupidsp
LOCAL_C_INCLUDES := $(LOCAL_PATH) $(SPEEX)/include $(SPEEX)/libspeexdsp
LOCAL_CFLAGS := -O2 -DFLOATING_POINT -DUSE_KISS_FFT -DEXPORT= -Wno-unused-function
LOCAL_SRC_FILES := stupidsp_jni.c \
    ../../../../third_party/speexdsp/libspeexdsp/preprocess.c \
    ../../../../third_party/speexdsp/libspeexdsp/filterbank.c \
    ../../../../third_party/speexdsp/libspeexdsp/fftwrap.c \
    ../../../../third_party/speexdsp/libspeexdsp/kiss_fft.c \
    ../../../../third_party/speexdsp/libspeexdsp/kiss_fftr.c \
    ../../../../third_party/speexdsp/libspeexdsp/mdf.c
include $(BUILD_SHARED_LIBRARY)
