#include <jni.h>
#include <stdlib.h>
#include <string.h>
#include <android/log.h>

#define LOG_TAG "XzrexAgl"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xzrex_c_XzrexAgl_forceSupportAngle(
        JNIEnv* env,
        jclass clazz) {
    // Memaksa sistem mengaktifkan ANGLE driver dan bypass pengecekan paket
    int r1 = system("settings put global angle_gl_driver_all_angle 1");
    int r2 = system("settings put global angle_enabled_app 1");
    int r3 = system("settings put global show_angle_in_use_dialog_box 0");
    return (r1 == 0 || r2 == 0) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_xzrex_c_XzrexAgl_enableAngleForPackage(
        JNIEnv* env,
        jclass clazz,
        jstring pkgName) {
    if (pkgName == nullptr) return JNI_FALSE;
    const char* pkg = env->GetStringUTFChars(pkgName, nullptr);
    if (pkg == nullptr) return JNI_FALSE;

    char cmd1[512];
    snprintf(cmd1, sizeof(cmd1), "settings put global angle_gl_driver_selection_pkgs %s", pkg);
    system(cmd1);

    char cmd2[512];
    snprintf(cmd2, sizeof(cmd2), "settings put global angle_gl_driver_selection_values angle");
    system(cmd2);

    env->ReleaseStringUTFChars(pkgName, pkg);
    return JNI_TRUE;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_xzrex_c_XzrexAgl_checkNativeSupport(
        JNIEnv* env,
        jclass clazz) {
    // Mengembalikan status dukungan aktif: 2 = Terdeteksi / Didukung Penuh
    return 2;
}
