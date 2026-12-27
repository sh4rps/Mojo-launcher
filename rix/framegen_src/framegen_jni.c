// JNI bridge for RixFrameGen.java (DLSS 5 Frame Generation switch).

#include <jni.h>

#include "framegen.h"

JNIEXPORT void JNICALL
Java_net_kdt_pojavlaunch_game_RixFrameGen_nativeSetEnabled(JNIEnv* env, jclass clazz, jboolean enabled) {
    (void) env;
    (void) clazz;
    rix_fg_set_enabled(enabled == JNI_TRUE);
}

JNIEXPORT void JNICALL
Java_net_kdt_pojavlaunch_game_RixFrameGen_nativeSetRefreshRate(JNIEnv* env, jclass clazz, jfloat hz) {
    (void) env;
    (void) clazz;
    rix_fg_set_refresh_rate((float) hz);
}

JNIEXPORT jboolean JNICALL
Java_net_kdt_pojavlaunch_game_RixFrameGen_nativeIsEnabled(JNIEnv* env, jclass clazz) {
    (void) env;
    (void) clazz;
    return rix_fg_is_enabled() ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jint JNICALL
Java_net_kdt_pojavlaunch_game_RixFrameGen_nativeStatus(JNIEnv* env, jclass clazz) {
    (void) env;
    (void) clazz;
    return (jint) rix_fg_status();
}

JNIEXPORT jlong JNICALL
Java_net_kdt_pojavlaunch_game_RixFrameGen_nativeGeneratedFrames(JNIEnv* env, jclass clazz) {
    (void) env;
    (void) clazz;
    return (jlong) rix_fg_generated_frames();
}
