#include <jni.h>
#include "voice_dsp.h"

extern "C" JNIEXPORT void JNICALL
Java_com_xzrex_c_VoiceChanger_process(JNIEnv *env, jclass, jshortArray pcm, jint count,
                                      jint rate, jint effect, jfloat amount) {
    if (pcm == nullptr || count <= 0 || count > env->GetArrayLength(pcm)) return;
    std::vector<int16_t> buf(count);
    env->GetShortArrayRegion(pcm, 0, count, buf.data());
    xz::process(buf.data(), buf.size(), rate, effect, amount);
    env->SetShortArrayRegion(pcm, 0, count, buf.data());
}
