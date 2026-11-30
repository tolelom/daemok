package com.tolelom.daemok.map

import com.intellij.openapi.components.service
import com.intellij.testFramework.FileEditorManagerTestCase
import com.intellij.testFramework.PlatformTestUtil

// 가벼운 테스트의 편집기 관리자는 편집기 제공자를 거치지 않아, 실제 FileEditorManagerImpl을 쓰는 기반 클래스를 쓴다.
class MapOpenerTest : FileEditorManagerTestCase() {

    private fun openMap() {
        PlatformTestUtil.waitForFuture(project.service<MapOpener>().open())
    }

    // 메뉴를 여러 번 눌러도 프로젝트의 지도 탭은 하나다.
    fun testOpenTwiceKeepsOneTab() {
        openMap()
        openMap()
        assertEquals(1, manager!!.openFiles.filterIsInstance<MapFile>().size)
    }

    // 연 탭은 daemok 지도 편집기로 보인다.
    fun testOpenedTabUsesMapEditor() {
        openMap()
        val file = manager!!.openFiles.filterIsInstance<MapFile>().single()
        assertTrue(manager!!.getAllEditors(file).any { it is MapEditor })
    }
}
