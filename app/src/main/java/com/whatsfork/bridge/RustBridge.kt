package com.whatsfork.bridge

fun interface EventCallback {
    fun onEvent(payload: ByteArray)
}

object RustBridge {
    @Volatile
    var isLibraryLoaded: Boolean = false
        private set

    init {
        isLibraryLoaded = runCatching {
            System.loadLibrary("whatsfork_bridge")
            true
        }.getOrDefault(false)
    }

    @JvmStatic
    external fun nativeConnect(dbPath: String, callback: EventCallback)

    @JvmStatic
    external fun nativeDisconnect()

    @JvmStatic
    external fun nativeSendCommand(commandBytes: ByteArray): ByteArray
}
