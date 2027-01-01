# SPDX-License-Identifier: GPL-3.0-only
cmake_minimum_required(VERSION 3.22.1)
project(kazuar_dictionary_probe LANGUAGES CXX)

find_package(JNI REQUIRED)
set(NATIVE_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/jni")
add_subdirectory("${NATIVE_DIR}" native-source-list EXCLUDE_FROM_ALL)
get_target_property(production_sources jni_latinime SOURCES)
list(FILTER production_sources INCLUDE REGEX "^src/")
list(TRANSFORM production_sources PREPEND "${NATIVE_DIR}/")

add_executable(dictionary-probe dictionary-probe.cpp ${production_sources})
target_include_directories(dictionary-probe PRIVATE "${NATIVE_DIR}/src" ${JNI_INCLUDE_DIRS})
target_compile_features(dictionary-probe PRIVATE cxx_std_17)
target_link_libraries(dictionary-probe PRIVATE ${CMAKE_DL_LIBS})

enable_testing()
set(BUNDLED "${CMAKE_CURRENT_SOURCE_DIR}/../../app/src/main/res/raw")
add_test(NAME bundled_russian_bigram COMMAND dictionary-probe "${BUNDLED}/main_ru.dict" доброе утро)
add_test(NAME bundled_english_bigram COMMAND dictionary-probe "${BUNDLED}/main_en.dict" thank you)
add_test(NAME missing_word COMMAND dictionary-probe "${BUNDLED}/main_en.dict" zzzqzxqqzz)
set_tests_properties(missing_word PROPERTIES WILL_FAIL TRUE)
add_test(NAME russian_conversational_prediction COMMAND dictionary-probe "${BUNDLED}/main_ru.dict" как --predictions)
set_tests_properties(russian_conversational_prediction PROPERTIES PASS_REGULAR_EXPRESSION "^дела")
