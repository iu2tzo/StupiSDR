-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# JNI: SpeexNative viene cercata per nome dalla libreria nativa stupidsp
-keep class it.iu2tzo.stupisdr.SpeexNative { *; }
