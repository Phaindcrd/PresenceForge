cmake_minimum_required(VERSION 3.22.1)
project(presenceforge_engine LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

find_package(discord_partner_sdk REQUIRED CONFIG)

add_library(presenceforge_engine SHARED
    discord_jni.cpp
)

target_link_libraries(presenceforge_engine
    PRIVATE
        discord_partner_sdk::discord_partner_sdk
        log
)
