package com.megu.phone.platform

import java.io.File

/**
 * The folder the desktop app keeps its data in (settings, My List, progress, login tokens):
 *  - Windows: %APPDATA%\Megu
 *  - macOS:   ~/Library/Application Support/Megu
 *  - Linux:   $XDG_CONFIG_HOME/Megu, or ~/.config/Megu
 * Set the MEGU_DATA_DIR environment variable to use another folder (handy for trying things out
 * without touching your real data).
 */
fun defaultAppDataDir(): File = appDataDir(
    os = System.getProperty("os.name").orEmpty(),
    home = System.getProperty("user.home").orEmpty(),
    env = { System.getenv(it) }
)

internal fun appDataDir(os: String, home: String, env: (String) -> String?): File {
    env("MEGU_DATA_DIR")?.takeIf { it.isNotBlank() }?.let { return File(it) }
    val name = os.lowercase()
    return when {
        "mac" in name -> File(home, "Library/Application Support/Megu")
        "win" in name -> File(env("APPDATA")?.takeIf { it.isNotBlank() } ?: File(home, "AppData/Roaming").path, "Megu")
        else -> File(env("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() } ?: File(home, ".config").path, "Megu")
    }
}
