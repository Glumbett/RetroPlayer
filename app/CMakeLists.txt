cmake_minimum_required(VERSION 3.22.1)
project(retroplayer_native LANGUAGES CXX)

add_library(retroplayer_native SHARED
    src/main/cpp/libretro_host.cpp
)

target_compile_features(retroplayer_native PRIVATE cxx_std_17)
target_compile_options(retroplayer_native PRIVATE
    -Wall
    -Wextra
    -Werror
)

find_library(android_log log)
target_link_libraries(retroplayer_native
    ${android_log}
    dl
)
