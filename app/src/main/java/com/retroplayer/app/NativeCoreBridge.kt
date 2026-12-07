package com.retroplayer.app

/**
 * Small JNI boundary for the native Libretro frontend.
 *
 * The first native milestone only validates that a shared library exports the
 * required Libretro ABI. Core lifecycle, callbacks, rendering and audio are
 * deliberately added in later milestones.
 */
class NativeCoreBridge {
    companion object {
        init {
            System.loadLibrary("retroplayer_native")
        }
    }

    /** Returns null when the library loads and exports the required ABI. */
    external fun nativeLoadCore(corePath: String): String?

    external fun nativeUnloadCore()
}
