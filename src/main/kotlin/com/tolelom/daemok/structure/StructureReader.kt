package com.tolelom.daemok.structure

import com.goide.psi.GoFile
import com.goide.psi.GoInterfaceType
import com.goide.psi.GoTypeSpec
import com.intellij.openapi.project.DumbService
import com.intellij.openapi.project.Project
import com.intellij.openapi.roots.ProjectFileIndex
import com.intellij.openapi.roots.ProjectRootManager
import com.intellij.openapi.vfs.VfsUtilCore
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager
import com.intellij.psi.search.GlobalSearchScope
import com.intellij.psi.search.searches.DefinitionsScopedSearch

object StructureReader {
    fun read(project: Project): Structure {
        val sources = ProjectRootManager.getInstance(project).contentRoots.flatMap { goSources(project, it) }
        val packages = sources.groupBy { it.importPath }.map { (importPath, files) -> toPackage(importPath, files) }
        val known = packages.map { it.importPath }.toSet()
        val indexing = DumbService.isDumb(project)
        return Structure(
            project = project.name,
            packages = packages.sortedBy { it.importPath },
            dependencies = dependencies(sources, known),
            implementations = if (indexing) emptyList() else implementations(project, sources),
            indexing = indexing,
        )
    }

    private class GoSource(
        val importPath: String,
        val dir: String,
        val fileName: String,
        val packageName: String,
        val imports: List<String>,
        val file: VirtualFile,
        val interfaces: List<GoTypeSpec>,
    )

    private fun goSources(project: Project, root: VirtualFile): List<GoSource> {
        val modules = ModuleFinder(root)
        val index = ProjectFileIndex.getInstance(project)
        val sources = mutableListOf<GoSource>()
        val walkInto = { dir: VirtualFile -> dir == root || (!isSkippedDir(dir.name) && !index.isExcluded(dir)) }
        VfsUtilCore.iterateChildrenRecursively(root, { !it.isDirectory || walkInto(it) }) { file ->
            if (isProductionGoFile(file)) {
                goSource(project, root, modules, file)?.let { sources.add(it) }
            }
            true
        }
        return sources
    }

    private fun isSkippedDir(name: String): Boolean =
        name == "vendor" || name == "testdata" || name == "node_modules" || name.startsWith(".") || name.startsWith("_")

    private fun isProductionGoFile(file: VirtualFile): Boolean =
        !file.isDirectory && file.name.endsWith(".go") && !file.name.endsWith("_test.go")

    private fun goSource(project: Project, root: VirtualFile, modules: ModuleFinder, file: VirtualFile): GoSource? {
        val dir = file.parent ?: return null
        val importPath = modules.importPath(dir) ?: return null
        val goFile = PsiManager.getInstance(project).findFile(file) as? GoFile ?: return null
        return GoSource(
            importPath = importPath,
            dir = VfsUtilCore.getRelativePath(dir, root, '/')?.ifEmpty { "." } ?: ".",
            fileName = file.name,
            packageName = goFile.packageName.orEmpty(),
            imports = goFile.imports.mapNotNull { it.path },
            file = file,
            interfaces = goFile.types.filter { isNonEmptyInterface(it) },
        )
    }

    private fun isNonEmptyInterface(spec: GoTypeSpec): Boolean {
        val type = spec.specType.type as? GoInterfaceType ?: return false
        return type.methods.isNotEmpty() || type.baseTypesReferences.isNotEmpty()
    }

    private fun implementations(project: Project, sources: List<GoSource>): List<Implementation> {
        val packageOf = sources.associate { it.file to it.importPath }
        val scope = GlobalSearchScope.projectScope(project)
        return sources.flatMap { source ->
            source.interfaces.flatMap { contract ->
                DefinitionsScopedSearch.search(contract, scope).findAll()
                    .filterIsInstance<GoTypeSpec>()
                    .filter { it.specType.type !is GoInterfaceType }
                    .mapNotNull { implementer -> packageOf[implementer.containingFile.virtualFile] }
                    .map { Implementation(it, source.importPath) }
            }
        }
            .filter { it.from != it.to }
            .distinct()
            .sortedWith(compareBy({ it.from }, { it.to }))
    }

    private fun toPackage(importPath: String, files: List<GoSource>): GoPackage {
        val first = files.minBy { it.fileName }
        return GoPackage(
            importPath = importPath,
            dir = first.dir,
            name = first.packageName,
            files = files.size,
        )
    }

    private fun dependencies(sources: List<GoSource>, known: Set<String>): List<Dependency> =
        sources.flatMap { source -> source.imports.map { Dependency(source.importPath, it) } }
            .filter { it.to in known && it.to != it.from }
            .distinct()
            .sortedWith(compareBy({ it.from }, { it.to }))
}

private class ModuleFinder(private val root: VirtualFile) {
    private val modulePaths = mutableMapOf<VirtualFile, String?>()

    fun importPath(dir: VirtualFile): String? {
        var current: VirtualFile? = dir
        while (current != null) {
            val module = modulePath(current)
            if (module != null) {
                val relative = VfsUtilCore.getRelativePath(dir, current, '/').orEmpty()
                return if (relative.isEmpty()) module else "$module/$relative"
            }
            if (current == root) return null
            current = current.parent
        }
        return null
    }

    private fun modulePath(dir: VirtualFile): String? =
        modulePaths.getOrPut(dir) {
            val goMod = dir.findChild("go.mod") ?: return@getOrPut null
            MODULE_LINE.find(VfsUtilCore.loadText(goMod))?.groupValues?.get(1)
        }

    private companion object {
        val MODULE_LINE = Regex("""(?m)^module\s+(\S+)""")
    }
}
