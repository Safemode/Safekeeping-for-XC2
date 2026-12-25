package com.safemode.safekeepingforxc2.data.repository

/** Which optional parts of the game the player has, from Settings. What is off is neither shown nor counted. */
data class ContentFilter(val expansionPass: Boolean = true, val newGamePlus: Boolean = true) {
    fun includes(dlc: Boolean, ng: Boolean): Boolean = (expansionPass || !dlc) && (newGamePlus || !ng)
}
