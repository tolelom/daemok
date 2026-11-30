package com.tolelom.daemok.map

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class MapCommandsTest : BasePlatformTestCase() {

    // 새로고침은 지금 코드의 구조를 다시 읽어 화면에 넘길 JSON을 돌려준다.
    fun testRefreshReturnsStructureJson() {
        myFixture.addFileToProject("go.mod", "module example.com/m\n")
        myFixture.addFileToProject("a/a.go", "package a\n")
        val json = MapCommands(project).handle("refresh")
        assertNotNull(json)
        assertTrue(json!!.contains("\"importPath\":\"example.com/m/a\""))
    }

    fun testUnknownCommandIsIgnored() {
        assertNull(MapCommands(project).handle("nope"))
    }
}
