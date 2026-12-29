#include <jni.h>
#include <stdlib.h>

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xzrex_c_AngleAllNative_aktifkanSemuaGame(
        JNIEnv* env,
        jobject thiz) {
    int hasil1 = system("settings put global angle_gl_driver_all_angle 1");
    int hasil2 = system("settings put global show_angle_in_use_dialog_box 1");
    return (hasil1 == 0) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xzrex_c_AngleAllNative_matikanSemuaGame(
        JNIEnv* env,
        jobject thiz) {
    int hasil1 = system("settings put global angle_gl_driver_all_angle 0");
    int hasil2 = system("settings delete global angle_gl_driver_all_angle");
    int hasil3 = system("settings put global show_angle_in_use_dialog_box 0");
    return (hasil1 == 0) ? JNI_TRUE : JNI_FALSE;
}
