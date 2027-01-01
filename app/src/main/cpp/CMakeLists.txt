cmake_minimum_required(VERSION 3.22.1)
project(xzmacro CXX)

add_library(xzmacro SHARED
    xzmacro_native.cpp
    angle_all_native.cpp
)
target_compile_features(xzmacro PRIVATE cxx_std_17)
target_link_options(xzmacro PRIVATE "-Wl,-z,max-page-size=16384")

add_library(xzvoice SHARED
    voice_jni.cpp
)
target_compile_features(xzvoice PRIVATE cxx_std_17)
target_link_options(xzvoice PRIVATE "-Wl,-z,max-page-size=16384")

add_library(xzrexagl SHARED
    xzrexagl_native.cpp
)
target_compile_features(xzrexagl PRIVATE cxx_std_17)
target_link_options(xzrexagl PRIVATE "-Wl,-z,max-page-size=16384")
