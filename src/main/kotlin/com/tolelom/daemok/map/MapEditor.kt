package com.tolelom.daemok.map

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.SwingConstants

class MapEditor(
    private val file: MapFile,
    jcefSupported: Boolean = JBCefApp.isSupported(),
) : UserDataHolderBase(), FileEditor {
    private val view: JComponent = if (jcefSupported) browserView() else noticeView()

    private fun browserView(): JComponent {
        val browser = JBCefBrowser()
        Disposer.register(this, browser)
        browser.loadHTML(mapHtml())
        return browser.component
    }

    private fun noticeView(): JComponent = JBLabel(UNSUPPORTED_TEXT, SwingConstants.CENTER)

    override fun getComponent(): JComponent = view

    override fun getPreferredFocusedComponent(): JComponent = view

    override fun getName(): String = "daemok"

    override fun getFile(): VirtualFile = file

    override fun setState(state: FileEditorState) = Unit

    override fun isModified(): Boolean = false

    override fun isValid(): Boolean = true

    override fun addPropertyChangeListener(listener: PropertyChangeListener) = Unit

    override fun removePropertyChangeListener(listener: PropertyChangeListener) = Unit

    override fun dispose() = Unit

    companion object {
        const val UNSUPPORTED_TEXT = "이 IDE에서는 내장 브라우저(JCEF)를 쓸 수 없어 지도를 보여 줄 수 없습니다."
    }
}

fun mapHtml(): String =
    MapEditor::class.java.getResource("/web/index.html")!!.readText()
