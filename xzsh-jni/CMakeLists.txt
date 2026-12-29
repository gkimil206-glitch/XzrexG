cmake_minimum_required(VERSION 3.10)
project(xzshjni LANGUAGES CXX)
# Optional: use from Gradle with externalNativeBuild { cmake { path "xzsh-jni/CMakeLists.txt" } }
set(CMAKE_CXX_STANDARD 17)
add_library(xzshjni SHARED jni/xzsh_jni.cpp)
target_compile_options(xzshjni PRIVATE -fno-exceptions -fno-rtti -Wall -Wextra)
target_link_options(xzshjni PRIVATE -nostdlib++ -Wl,-z,max-page-size=16384)
target_link_libraries(xzshjni dl)
