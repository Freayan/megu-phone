package com.megu.phone.data

/** Desktop currently has no OS connectivity listener; requests provide the definitive result. */
actual object NetworkMonitor {
    actual val online: Boolean = true
    actual fun isMetered(): Boolean = false
    actual fun refresh(): Boolean = online
}
