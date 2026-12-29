package com.xzrex.c

object AngleAllNative {
    init {
        System.loadLibrary("xzmacro")
    }

    external fun aktifkanSemuaGame(): Boolean
    external fun matikanSemuaGame(): Boolean
}
