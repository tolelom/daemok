package com.tolelom.daemok.map

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import com.intellij.ui.jcef.JBCefApp
import com.intellij.ui.jcef.JBCefBrowser
import com.intellij.ui.jcef.JBCefBrowserBase
import com.intellij.ui.jcef.JBCefJSQuery
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.handler.CefLoadHandlerAdapter
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.SwingConstants

class MapEditor(
    project: Project,
    private val file: MapFile,
    jcefSupported: Boolean = JBCefApp.isSupported(),
) : UserDataHolderBase(), FileEditor {
    private val commands = MapCommands(project)
    private val view: JComponent = if (jcefSupported) browserView() else noticeView()

    private fun browserView(): JComponent {
        val browser = JBCefBrowser()
        Disposer.register(this, browser)
        val query = JBCefJSQuery.create(browser as JBCefBrowserBase)
        Disposer.register(this, query)
        query.addHandler { request -> JBCefJSQuery.Response(commands.handle(request).orEmpty()) }
        browser.jbCefClient.addLoadHandler(StartOnLoad(query), browser.cefBrowser)
        browser.loadHTML(MapPage.html())
        return browser.component
    }

    private inner class StartOnLoad(private val query: JBCefJSQuery) : CefLoadHandlerAdapter() {
        override fun onLoadEnd(browser: CefBrowser, frame: CefFrame, httpStatusCode: Int) {
            if (!frame.isMain) return
            val script = bridge(query) + "window.daemok.render(" + commands.handle("refresh") + ");"
            browser.executeJavaScript(script, browser.url, 0)
        }
    }

    private fun bridge(query: JBCefJSQuery): String =
        "window.daemokSend = function (request) { return new Promise(function (resolve, reject) { " +
            query.inject("request", "resolve", "function (code, message) { reject(message); }") +
            " }); };"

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
