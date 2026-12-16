cmake_minimum_required(VERSION 3.18.1)
project(megu_discord CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Set by androidApp/build.gradle.kts: the folder where the Discord SDK's headers and
# libraries were unpacked from androidApp/libs/discord_partner_sdk.aar.
if(NOT DEFINED DISCORD_SDK_DIR)
    message(FATAL_ERROR "DISCORD_SDK_DIR is not set")
endif()

add_library(discord_partner_sdk SHARED IMPORTED)
set_target_properties(discord_partner_sdk PROPERTIES
    IMPORTED_LOCATION "${DISCORD_SDK_DIR}/jni/${ANDROID_ABI}/libdiscord_partner_sdk.so")

add_library(megu_discord SHARED megu_discord.cpp)
target_include_directories(megu_discord PRIVATE
    "${DISCORD_SDK_DIR}/prefab/modules/discord_partner_sdk/include")
target_link_libraries(megu_discord discord_partner_sdk log)
