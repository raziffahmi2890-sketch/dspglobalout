cmake_minimum_required(VERSION 3.22.1)
project("dspglobalout" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(oboe REQUIRED CONFIG)

add_library(dspglobalout SHARED
    dspglobalout.cpp
)

target_link_libraries(dspglobalout
    oboe::oboe
    android
    log
)

target_compile_options(dspglobalout PRIVATE
    -O3
    -ffast-math
    -fvisibility=hidden
)
