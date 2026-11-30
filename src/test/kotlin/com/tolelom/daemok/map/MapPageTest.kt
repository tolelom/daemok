package com.tolelom.daemok.map

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class MapPageTest : BasePlatformTestCase() {

    // JCEF에는 HTML 한 덩어리를 넘기므로 배치 라이브러리와 화면 스크립트가 HTML 안에 들어 있어야 한다.
    fun testPageInlinesScripts() {
        val html = MapPage.html()
        assertTrue(html.contains("dagre"))
        assertTrue(html.contains("window.daemok"))
        assertTrue(html.contains("daemokView"))
        assertFalse(html.contains("<!--DAGRE-->"))
        assertFalse(html.contains("<!--APP-->"))
        assertFalse(html.contains("<!--VIEW-->"))
    }
}
