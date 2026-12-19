cmake_minimum_required(VERSION 3.22.1)
project(gamepresence_discord LANGUAGES CXX)

add_library(gamepresence_discord SHARED discord_presence.cpp)
target_compile_features(gamepresence_discord PRIVATE cxx_std_20)

find_package(discord_partner_sdk REQUIRED CONFIG)

find_library(android-lib android)
find_library(log-lib log)

target_link_libraries(
    gamepresence_discord
    PRIVATE
    discord_partner_sdk::discord_partner_sdk
    \${android-lib}
    \${log-lib}
)
