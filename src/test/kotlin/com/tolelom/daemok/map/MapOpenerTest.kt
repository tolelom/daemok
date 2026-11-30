package com.tolelom.daemok.map

import com.intellij.openapi.components.service
import com.intellij.openapi.util.Disposer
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

    // 탭을 닫으면 편집기(와 그 아래 브라우저)가 해제되고, 다시 열면 새 편집기가 만들어진다.
    fun testCloseReleasesEditorAndReopenCreatesNewOne() {
        openMap()
        val file = manager!!.openFiles.filterIsInstance<MapFile>().single()
        val first = manager!!.getAllEditors(file).filterIsInstance<MapEditor>().single()
        manager!!.closeFile(file)
        assertTrue(Disposer.isDisposed(first))
        openMap()
        val second = manager!!.getAllEditors(file).filterIsInstance<MapEditor>().single()
        assertNotSame(first, second)
    }
}
