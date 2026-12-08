package com.tolelom.daemok.structure

import com.intellij.openapi.application.runReadActionBlocking
import com.goide.sdk.GoSdkService
import com.intellij.openapi.vfs.newvfs.impl.VfsRootAccess
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.PsiTestUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class StructureReaderTest : BasePlatformTestCase() {

    private fun add(path: String, text: String) {
        myFixture.addFileToProject(path, text)
    }

    // 작은 가게 샘플: 테스트 파일, vendor, testdata, _로 시작하는 폴더, 중첩 모듈, 외부·표준 import가 섞여 있다.
    private fun addShop() {
        add("go.mod", "module example.com/shop\n\ngo 1.24\n")
        add("cart/cart.go", "package cart\n\nimport (\n\t\"fmt\"\n\t\"example.com/shop/price\"\n)\n\nvar _ = fmt.Sprint\nvar _ = price.Of\n")
        add("cart/total.go", "package cart\n\nimport \"example.com/shop/price\"\n\nvar _ = price.Of\n")
        add("cart/cart_test.go", "package cart\n\nimport \"example.com/shop/stock\"\n\nvar _ = stock.Left\n")
        add("price/price.go", "package price\n\nimport \"github.com/other/lib\"\n\nvar _ = lib.X\n\nfunc Of() int { return 1 }\n")
        add("stock/stock.go", "package stock\n\nimport \"example.com/shop/stock\"\n\nfunc Left() int { return 1 }\n")
        add("vendor/x/x.go", "package x\n")
        add("testdata/t.go", "package t\n")
        add("_old/o.go", "package old\n")
        add("tools/go.mod", "module example.com/tools\n")
        add("tools/gen/gen.go", "package gen\n\nimport \"example.com/shop/cart\"\n\nvar _ = cart.X\n")
    }

    // 패키지는 디렉토리마다 하나, import 경로는 가장 가까운 go.mod 기준이고, 같은 간선은 한 번, 자기 자신과 프로젝트 밖은 간선이 아니다.
    fun testReadsPackagesAndDependencies() {
        addShop()
        val structure = runReadActionBlocking { StructureReader.read(project) }
        assertEquals(
            listOf("example.com/shop/cart", "example.com/shop/price", "example.com/shop/stock", "example.com/tools/gen"),
            structure.packages.map { it.importPath },
        )
        assertEquals(GoPackage("example.com/shop/cart", "cart", "cart", 2), structure.packages[0])
        assertEquals("tools/gen", structure.packages[3].dir)
        assertEquals(
            listOf(
                Dependency("example.com/shop/cart", "example.com/shop/price"),
                Dependency("example.com/tools/gen", "example.com/shop/cart"),
            ),
            structure.dependencies,
        )
    }

    fun testEmptyProjectHasNoPackages() {
        val structure = runReadActionBlocking { StructureReader.read(project) }
        assertEquals(0, structure.packages.size)
        assertEquals(0, structure.dependencies.size)
    }

    fun testJsonHasPackagesAndDependencies() {
        addShop()
        val json = runReadActionBlocking { StructureReader.read(project) }.toJson()
        assertTrue(json.contains("\"packages\""))
        assertTrue(json.contains("\"dependencies\""))
        assertTrue(json.contains("\"importPath\":\"example.com/tools/gen\""))
    }

    // 프론트엔드가 같이 있는 저장소의 node_modules와 사용자가 Excluded로 표시한 폴더 안 Go 파일은 프로젝트 패키지가 아니다.
    fun testSkipsNodeModulesAndExcludedFolders() {
        add("go.mod", "module example.com/app\n")
        add("api/api.go", "package api\n")
        add("web/node_modules/flatted/golang/pkg/flatted/flatted.go", "package flatted\n")
        val built = myFixture.addFileToProject("build/out/out.go", "package out\n").virtualFile.parent.parent
        PsiTestUtil.addExcludedRoot(module, built)
        val structure = runReadActionBlocking { StructureReader.read(project) }
        assertEquals(listOf("example.com/app/api"), structure.packages.map { it.importPath })
    }

    // 구현 관계: 다른 패키지의 interface를 구현하는 타입(값·포인터 리시버 모두)이 있으면 그 패키지에서 interface 패키지로 간선이 생긴다.
    // 빈 interface와 같은 패키지 안 구현은 구현 관계가 아니다.
    // 시그니처의 string을 풀려면 Go SDK가 있어야 해서 PATH의 go로 GOROOT를 잡고, CI처럼 GOROOT가 테스트 허용 폴더 밖이어도 읽게 연다. 테스트 환경은 import 경로를 모듈로 풀지 못해
    // 다른 패키지 interface를 품은 interface의 구현은 여기서 확인하지 않는다.
    fun testReadsImplementations() {
        val goRoot = goRoot()
        VfsRootAccess.allowRootAccess(testRootDisposable, goRoot)
        GoSdkService.getInstance(project).setSdkHomePath(goRoot)
        add("go.mod", "module example.com/hub\n")
        add("contract/host/host.go", "package host\n\ntype Module interface {\n\tName() string\n}\n\ntype Any interface{}\n\ntype local struct{}\n\nfunc (local) Name() string { return \"\" }\n")
        add("core/core.go", "package core\n\ntype Core struct{}\n\nfunc (Core) Name() string { return \"core\" }\n")
        add("atfr/atfr.go", "package atfr\n\ntype Product struct{}\n\nfunc (*Product) Name() string { return \"atfr\" }\n")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val structure = runReadActionBlocking { StructureReader.read(project) }
        assertEquals(
            listOf(
                Implementation("example.com/hub/atfr", "example.com/hub/contract/host"),
                Implementation("example.com/hub/core", "example.com/hub/contract/host"),
            ),
            structure.implementations,
        )
        assertFalse(structure.indexing)
    }

    private fun goRoot(): String =
        ProcessBuilder("go", "env", "GOROOT").start().inputStream.bufferedReader().readText().trim()
}
