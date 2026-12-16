package com.megu.phone.platform

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlatformTest {
    @Test
    fun theDataFolderFollowsEachSystemsConvention() {
        val none: (String) -> String? = { null }
        assertEquals(
            File("C:\\Users\\me\\AppData\\Roaming", "Megu"),
            appDataDir("Windows 11", "C:\\Users\\me", { if (it == "APPDATA") "C:\\Users\\me\\AppData\\Roaming" else null })
        )
        assertEquals(File("/Users/me", "Library/Application Support/Megu"), appDataDir("Mac OS X", "/Users/me", none))
        assertEquals(File("/home/me", ".config/Megu"), appDataDir("Linux", "/home/me", none))
        assertEquals(
            File("/xdg", "Megu"),
            appDataDir("Linux", "/home/me", { if (it == "XDG_CONFIG_HOME") "/xdg" else null })
        )
    }

    @Test
    fun anEnvironmentVariableOverridesTheDataFolder() {
        assertEquals(
            File("/tmp/megu-try"),
            appDataDir("Windows 11", "C:\\Users\\me", { if (it == "MEGU_DATA_DIR") "/tmp/megu-try" else "x" })
        )
    }

    @Test
    fun theAppKeyKeepsOnlyTheCharactersTheAndroidBuildKeeps() {
        assertEquals("abc-DEF_1.2~3+/=", cleanAppKey("abc-DEF_1.2~3+/= \"\n;"))
        assertEquals("", cleanAppKey(null))
    }

    @Test
    fun theDeviceNameIsShortAndNotEmpty() {
        val name = platformDeviceName()
        assertTrue(name.isNotBlank() && name.length <= 40, name)
    }

    @Test
    fun theDesktopUserAgentPartsAreFilledIn() {
        assertTrue(platformUserAgentOsVersion().isNotBlank())
        assertTrue(platformPlainUserAgent().isNotBlank())
        assertTrue(platformAppVersion.matches(Regex("""\d+\.\d+\.\d+""")), platformAppVersion)
    }
}
