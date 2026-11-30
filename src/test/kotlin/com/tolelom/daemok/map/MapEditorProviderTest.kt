package com.tolelom.daemok.map

import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp

class MapEditorProviderTest : BasePlatformTestCase() {

    // daemok 편집기는 지도 파일에만 끼어들고 .go 같은 다른 파일은 기본 편집기에 맡긴다.
    fun testAcceptsOnlyMapFile() {
        val provider = MapEditorProvider()
        assertTrue(provider.accept(project, MapFile()))
        assertFalse(provider.accept(project, LightVirtualFile("main.go", "package main")))
    }

    // JCEF를 쓸 수 없는 IDE(JCEF 플러그인을 끈 경우 등)에서는 오류 대신 안내 문구를 보인다.
    fun testShowsNoticeWithoutJcef() {
        val editor = MapEditor(project, MapFile(), jcefSupported = false)
        assertEquals(MapEditor.UNSUPPORTED_TEXT, (editor.component as JBLabel).text)
        Disposer.dispose(editor)
    }

    // JCEF가 있으면 지도 자리에 브라우저가 들어간다. GitHub ubuntu 실행기에는 JCEF가 없어 그곳에서는 확인하지 않는다.
    fun testShowsBrowserWithJcef() {
        if (!JBCefApp.isSupported()) return
        val editor = MapEditorProvider().createEditor(project, MapFile())
        assertFalse(editor.component is JBLabel)
        Disposer.dispose(editor)
    }

    fun testMapHtmlIsBundled() {
        assertTrue(MapPage.html().contains("<title>daemok</title>"))
    }
}
