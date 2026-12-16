package com.megu.phone.data

/** Platform connectivity status used by the shared data layer and Android UI. */
expect object NetworkMonitor {
    val online: Boolean
    fun isMetered(): Boolean
    fun refresh(): Boolean
}
