/* Minimal JNI stub used ONLY for the host self-test. The real build uses the NDK/Termux jni.h. */
#pragma once
#include <stdint.h>
#include <stddef.h>
typedef int32_t jint; typedef int8_t jbyte; typedef uint8_t jboolean; typedef jint jsize;
typedef void *jclass; typedef void *jstring; typedef void *jintArray; typedef void *jbyteArray;
typedef struct JavaVM_ JavaVM;
#define JNI_TRUE 1
#define JNI_FALSE 0
#define JNI_VERSION_1_6 0x00010006
#define JNIEXPORT
#define JNICALL
struct JNIEnv {
    const char *GetStringUTFChars(jstring s, jboolean *) { return (const char *) s; }
    void ReleaseStringUTFChars(jstring, const char *) {}
    jstring NewStringUTF(const char *c);
    void SetIntArrayRegion(jintArray, jsize, jsize, const jint *b);
    jbyteArray NewByteArray(jsize n);
    void SetByteArrayRegion(jbyteArray, jsize, jsize l, const jbyte *b);
};
