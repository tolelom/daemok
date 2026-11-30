package com.tolelom.daemok.map

import com.intellij.openapi.components.Service
import com.intellij.openapi.fileEditor.FileEditorComposite
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import java.util.concurrent.CompletableFuture

@Service(Service.Level.PROJECT)
class MapOpener(private val project: Project) {
    private val file = MapFile()

    fun open(): CompletableFuture<FileEditorComposite> =
        FileEditorManager.getInstance(project).requestOpenFile(file)
}
