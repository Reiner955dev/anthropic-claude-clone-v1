cmake_minimum_required(VERSION 3.22.1)
project(gamepresencia LANGUAGES CXX)

add_library(gamepresencia SHARED discord_presence.cpp)

find_package(discord_partner_sdk REQUIRED CONFIG)

target_compile_features(gamepresencia PRIVATE cxx_std_20)

target_link_libraries(
    gamepresencia
    PRIVATE
    discord_partner_sdk::discord_partner_sdk
    android
    log
)
