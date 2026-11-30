package com.tolelom.daemok.map

import com.intellij.testFramework.LightVirtualFile

class MapFile : LightVirtualFile("daemok") {
    init {
        isWritable = false
    }
}
