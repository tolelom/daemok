package com.tolelom.daemok.map

import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class OpenMapActionTest : BasePlatformTestCase() {

    // 메인 툴바에 아이콘으로 놓이므로 동작에 아이콘이 있어야 한다. 없으면 툴바에 글자만 뜨거나 빈칸이 된다.
    fun testActionHasIcon() {
        val action = ActionManager.getInstance().getAction("daemok.OpenMap")
        assertNotNull(action.templatePresentation.icon)
    }
}
