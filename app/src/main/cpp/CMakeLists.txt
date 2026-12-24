cmake_minimum_required(VERSION 3.22.1)
project("dspglobalout")

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -O3 -Wall")

find_package(oboe REQUIRED CONFIG)

add_library(
        dspglobalout
        SHARED
        native-lib.cpp
        dspglobalout.cpp
)

target_include_directories(
        dspglobalout
        PRIVATE
        ${CMAKE_CURRENT_SOURCE_DIR}
)

find_library(log-lib log)

target_link_libraries(
        dspglobalout
        PRIVATE
        oboe::oboe
        ${log-lib}
)