package com.retroplayer.app

/**
 * JNI bridge for the Libretro FFmpeg core.
 * Step 1 initializes the core and asks it to open a local video path.
 * Frame presentation and audio output are implemented in later milestones.
 */
class NativeCoreBridge {
    companion object {
        init {
            System.loadLibrary("retroplayer_native")
        }
    }

    external fun nativeStart(corePath: String, mediaPath: String): String?
    external fun nativeStop()
}
