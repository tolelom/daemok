package com.tolelom.daemok.map

import com.intellij.ide.projectView.ProjectView
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.runReadActionBlocking
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectRootManager
import com.tolelom.daemok.structure.StructureReader
import com.tolelom.daemok.structure.toJson

class MapCommands(private val project: Project) {
    fun handle(command: String): String? =
        when {
            command == REFRESH -> structureJson()
            command.startsWith(SELECT) -> select(command.removePrefix(SELECT))
            else -> null
        }

    private fun structureJson(): String = runReadActionBlocking { StructureReader.read(project) }.toJson()

    private fun select(dir: String): String? {
        val target = ProjectRootManager.getInstance(project).contentRoots
            .firstNotNullOfOrNull { if (dir == ".") it else it.findFileByRelativePath(dir) }
            ?: return null
        ApplicationManager.getApplication().invokeLater {
            ProjectView.getInstance(project).select(null, target, true)
        }
        return null
    }

    private companion object {
        const val REFRESH = "refresh"
        const val SELECT = "select:"
    }
}
