cmake_minimum_required(VERSION 3.22.1)
project(khan_audio_engine LANGUAGES CXX)

find_package(oboe REQUIRED CONFIG)
find_library(log-lib log)

add_library(
    khan_audio_engine
    SHARED
    OboeAudioEngine.cpp
    dsp/VoiceDspPipeline.cpp
    voice_fx_jni.cpp
)

target_include_directories(
    khan_audio_engine
    PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
    ${CMAKE_CURRENT_SOURCE_DIR}/dsp
)

target_link_libraries(
    khan_audio_engine
    oboe::oboe
    ${log-lib}
)
