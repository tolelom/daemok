# daemok 0.2 구조 보기 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 지도 탭을 열면 프로젝트의 Go 패키지가 상자, 패키지 사이 import가 화살표로 계층 배치되어 보인다.

**Architecture:** `StructureReader`가 프로젝트 콘텐츠 루트를 VFS로 걷고 Go 파일을 PSI로 파싱해 `Structure`(패키지·간선)를 만든다. `MapEditor`는 리소스의 `index.html`·`app.js`·`dagre.min.js`를 한 HTML로 합쳐 JCEF에 띄우고, 로드가 끝나면 `Structure`의 JSON을 `window.daemok.render(...)`로 넘긴다. 화면의 새로고침·더블클릭은 `JBCefJSQuery`로 `MapCommands`에 온다.

**Tech Stack:** 0.1과 같음 + Gson(플랫폼 번들), dagre 3.1.3(MIT, `dist/dagre.min.js`)

**Spec:** `docs/specs/2026-11-30-daemok-plugin-design.md` (「0.2: 구조 보기」, 「구조 모델의 범위」)

## Global Constraints

- 0.1의 Global Constraints를 그대로 따른다(`docs/superpowers/plans/2026-11-30-daemok-plugin-first-version.md`).
- 제외: `_test.go`, `vendor/`, `testdata/`, `.`·`_`로 시작하는 디렉토리, 프로젝트 밖 모듈 패키지와 표준 라이브러리.
- import 경로: 가장 가까운 상위 `go.mod`의 `module` 줄 + 그 `go.mod` 기준 상대 디렉토리(루트면 module 그대로).
- 화면은 빌드 단계 없는 JS 파일이다. 외부 네트워크에서 아무것도 받지 않는다.
- aibox-hub에서 나온 이름·구조는 테스트·문서·커밋에 넣지 않는다.

## Review Focus

- 한 패키지 디렉토리에 `package main`과 다른 이름이 섞임(빌드 태그 파일): 상자는 디렉토리당 하나, 이름은 테스트 파일이 아닌 첫 파일 기준. Task 1 테스트가 고정.
- `go.mod`가 여럿(중첩 모듈): 각 패키지는 가장 가까운 `go.mod`의 module을 쓴다. Task 1 테스트가 고정.
- 같은 패키지를 두 파일이 import: 간선은 하나. Task 1 테스트가 고정.
- 패키지가 0개인 프로젝트(Go 파일 없음): 오류 없이 머리에 "패키지 0"이 보인다. Task 1 테스트(빈 결과)와 수동 확인.
- 자기 자신 import나 import 대상이 프로젝트 밖: 간선 없음. Task 1 테스트가 고정.

---

### Task 1: 구조 읽기

**Files:**
- Create: `src/main/kotlin/com/tolelom/daemok/structure/Structure.kt`, `StructureReader.kt`
- Test: `src/test/kotlin/com/tolelom/daemok/structure/StructureReaderTest.kt`

**Interfaces:**
- Produces: `data class GoPackage(val importPath: String, val dir: String, val name: String, val files: Int)`, `data class Dependency(val from: String, val to: String)`, `data class Structure(val project: String, val packages: List<GoPackage>, val dependencies: List<Dependency>)` + `fun Structure.toJson(): String`(Gson). `object StructureReader { fun read(project: Project): Structure }` — 읽기 액션 안에서 부른다. 패키지는 `importPath` 순, 간선은 (from, to) 순, `dir`은 콘텐츠 루트 기준 슬래시 경로(루트는 `.`).

- [ ] **Step 1: 실패하는 테스트를 쓴다** (`BasePlatformTestCase`, `myFixture.addFileToProject`)

샘플: `go.mod`(`module example.com/shop`), `cart/cart.go`(`package cart`, import `"example.com/shop/price"`, `"fmt"`), `cart/total.go`(`package cart`, import `"example.com/shop/price"`), `cart/cart_test.go`(import `"example.com/shop/stock"`), `price/price.go`, `stock/stock.go`, `vendor/x/x.go`, `testdata/t.go`, `_old/o.go`, `tools/go.mod`(`module example.com/tools`), `tools/gen/gen.go`(import `"example.com/shop/cart"`).

```kotlin
fun testReadsPackagesAndDependencies() {
    val s = runReadAction { StructureReader.read(project) }
    assertEquals(
        listOf("example.com/shop/cart", "example.com/shop/price", "example.com/shop/stock", "example.com/tools/gen"),
        s.packages.map { it.importPath })
    assertEquals(GoPackage("example.com/shop/cart", "cart", "cart", 2), s.packages[0])
    assertEquals(
        listOf(Dependency("example.com/shop/cart", "example.com/shop/price"), Dependency("example.com/tools/gen", "example.com/shop/cart")),
        s.dependencies)
}
fun testEmptyProjectHasNoPackages() { /* 파일 없이 */ assertEquals(0, runReadAction { StructureReader.read(project) }.packages.size) }
fun testJsonHasPackagesAndDependencies() { /* toJson()에 "packages"·"dependencies" 키와 importPath 값 */ }
```

- [ ] **Step 2: 실패를 확인한다** — Run: `./gradlew test --tests '*StructureReaderTest*' -Pdaemok.localGoLand=$HOME/opt/goland` / Expected: 컴파일 실패

- [ ] **Step 3: `Structure.kt`·`StructureReader.kt`를 쓴다**

`ProjectRootManager.getInstance(project).contentRoots`마다 `VfsUtilCore.iterateChildrenRecursively`로 걷고, 디렉토리 필터에서 제외 규칙을 적용한다. `.go`이면서 `_test.go`가 아닌 파일을 `PsiManager.findFile`로 `GoFile`을 얻어 `packageName`과 `imports.map { it.path }`를 모은다. `go.mod`의 module은 `^module\s+(\S+)` 첫 줄.

- [ ] **Step 4: 통과를 확인한다** — Expected: 3 tests PASS

- [ ] **Step 5: 커밋** — `feat: Go 패키지와 패키지 사이 import를 PSI로 읽는다`

### Task 2: 지도 화면

**Files:**
- Create: `src/main/kotlin/com/tolelom/daemok/map/MapPage.kt`, `MapCommands.kt`, `src/main/resources/web/app.js`, `src/main/resources/web/dagre.min.js`, `src/main/resources/web/DAGRE-LICENSE`
- Modify: `src/main/resources/web/index.html`, `MapEditor.kt`(생성자에 `project: Project` 추가, `MapEditorProvider`가 넘김)
- Test: `src/test/kotlin/com/tolelom/daemok/map/MapPageTest.kt`, `MapCommandsTest.kt`

**Interfaces:**
- Consumes: Task 1의 `StructureReader.read`, `Structure.toJson`.
- Produces: `object MapPage { fun html(): String }` — `index.html`의 `<!--DAGRE-->`·`<!--APP-->` 자리에 두 JS를 `<script>`로 넣는다. `class MapCommands(project: Project) { fun handle(command: String): String? }` — `"refresh"`는 구조를 다시 읽어 JSON을 돌려주고, `"select:<dir>"`은 Project 창에서 그 디렉토리를 고르고 null을 돌려준다. 모르는 명령은 null.
- 화면 계약: `window.daemok.render(structure)`, 화면 → 플러그인은 `window.daemokSend(command)`(JBCefJSQuery 주입).

- [ ] **Step 1: 실패하는 테스트를 쓴다**

```kotlin
fun testPageInlinesScripts() {
    val html = MapPage.html()
    assertTrue(html.contains("dagre"))
    assertTrue(html.contains("window.daemok"))
    assertFalse(html.contains("<!--DAGRE-->") || html.contains("<!--APP-->"))
}
fun testRefreshReturnsStructureJson() { /* go.mod + a/a.go 추가 후 MapCommands(project).handle("refresh")가 "example.com/m/a"를 포함 */ }
fun testUnknownCommandIsIgnored() { assertNull(MapCommands(project).handle("nope")) }
```

- [ ] **Step 2: 실패를 확인한다** — Expected: 컴파일 실패

- [ ] **Step 3: 화면과 연결을 쓴다**

`app.js`: 머리(프로젝트 이름, `패키지 N · import M`, 새로고침 버튼), SVG에 dagre(`rankdir: 'BT'`) 배치로 상자(디렉토리 이름)와 화살표, 끌기 이동·휠 확대, 더블클릭 시 `daemokSend('select:' + dir)`, 새로고침 시 `daemokSend('refresh')`의 응답으로 다시 그림. 색은 IDE 어두운 테마에 맞추고 장식 없음. `MapEditor`는 JCEF 갈래에서 `JBCefJSQuery`를 만들어 `MapCommands.handle`에 잇고, `CefLoadHandlerAdapter.onLoadEnd`에서 `daemokSend` 함수를 주입한 뒤 처음 구조로 `render`를 부른다.

- [ ] **Step 4: 통과를 확인한다** — `./gradlew test` 전체 PASS

- [ ] **Step 5: 커밋** — `feat: 지도 탭에 패키지 상자와 import 화살표를 계층 배치로 그린다`

### Task 3: 툴바 아이콘과 확인

**Files:**
- Create: `src/main/resources/icons/daemok.svg`(16×16)
- Modify: `plugin.xml`(동작에 `icon="/icons/daemok.svg"`, `<add-to-group group-id="MainToolbarRight" anchor="first"/>` 추가), `README.md`(지금 되는 것)
- Test: `src/test/kotlin/com/tolelom/daemok/map/OpenMapActionTest.kt`

- [ ] **Step 1: 실패하는 테스트** — `ActionManager.getInstance().getAction("daemok.OpenMap")`의 `templatePresentation.icon`이 null이 아니다.
- [ ] **Step 2: 실패 확인** — Expected: FAIL(icon null)
- [ ] **Step 3: 아이콘과 등록**
- [ ] **Step 4: `./gradlew buildPlugin verifyPluginStructure test` 통과**
- [ ] **Step 5: 커밋** — `feat: 메인 툴바에 daemok 지도 열기 아이콘을 둔다`
- [ ] **Step 6: zip을 평소 GoLand에 다시 설치해 aibox-hub로 확인(사용자)**
