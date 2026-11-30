package com.tolelom.daemok.structure

import com.intellij.openapi.application.runReadActionBlocking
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
}
