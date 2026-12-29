cmake_minimum_required(VERSION 3.22.1)
project(xzvoice CXX)

add_library(xzvoice SHARED voice_jni.cpp)
target_compile_features(xzvoice PRIVATE cxx_std_17)
target_link_options(xzvoice PRIVATE "-Wl,-z,max-page-size=16384")
