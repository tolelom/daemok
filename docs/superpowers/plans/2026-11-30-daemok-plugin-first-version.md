# daemok 플러그인 첫 버전 구현 계획

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** GoLand에 설치한 daemok 플러그인이 메뉴 동작 하나로 편집기 탭을 열고, 탭 안의 JCEF가 빈 화면을 보여 준다.

**Architecture:** 저장소 main을 Go 구현에서 Kotlin 플러그인으로 바꾼다(옛 구현은 태그 `go-v0`). 프로젝트 서비스가 프로젝트마다 하나인 가상 파일(`MapFile`)을 편집기로 열고, 그 파일을 받는 `FileEditorProvider`가 JCEF 브라우저에 리소스 HTML을 띄운다. JCEF를 쓸 수 없는 환경(헤드리스 테스트 포함)에서는 같은 자리에 안내 문구를 보인다.

**Tech Stack:** Kotlin 2.4.21, IntelliJ Platform Gradle Plugin 2.20.1, Gradle 9.9.3(wrapper), GoLand 2026.3(빌드 263.7307), JUnit 4 + IntelliJ 테스트 프레임워크, GitHub Actions(checkout v7, setup-java v6, gradle/actions v6).

**Spec:** `docs/specs/2026-11-30-daemok-plugin-design.md` (「첫 버전」, 「제약」, 「저장소」, 「검증과 배포」 절)

## Global Constraints

- 대상 IDE: GoLand 2026.3, `since-build` 263.7307, `until-build` 263.*.
- 플러그인 의존: `org.jetbrains.plugins.go`, `com.intellij.modules.jcef`.
- 플러그인 ID `com.tolelom.daemok`, 이름 `daemok`, 패키지 루트 `com.tolelom.daemok`.
- 컴파일 대상 JVM 21(`jvmTarget = JVM_21`), 빌드 실행 JDK는 25. Kotlin 표준 라이브러리를 플러그인에 묶지 않는다(`kotlin.stdlib.default.dependency=false`).
- 로컬 빌드는 gradle 속성 `daemok.localGoLand`(예: `~/opt/goland`)가 있으면 그 GoLand를 쓰고, 없으면(CI) GoLand 2026.3을 내려받는다.
- 운영 코드에는 주석을 두지 않는다. 테스트 파일에는 설명 주석을 둔다.
- 커밋 작성자 `tolelom <98kimsungmin@naver.com>`, 커밋 메시지는 `종류: 한국어 요약`.
- 첫 버전에는 구조 읽기, 변경 감지, 수정 실행을 넣지 않는다.

## Review Focus

- 같은 프로젝트에서 메뉴를 여러 번 누름: 탭이 하나만 열리고 기존 탭으로 간다. Task 3 테스트가 고정.
- 열린 프로젝트가 둘: 프로젝트마다 자기 탭 하나. Task 3 테스트가 고정(프로젝트 서비스 단위).
- JCEF를 쓸 수 없는 환경(헤드리스, JCEF 플러그인 꺼짐): 오류 대신 안내 문구. Task 2 테스트가 고정.
- 탭을 닫고 다시 열기: 새 탭이 열리고 브라우저 자원은 닫을 때 해제된다. Task 2의 `dispose` 테스트가 고정.
- 다른 파일 종류(.go 등)를 연다: daemok 편집기가 끼어들지 않는다. Task 2 테스트가 고정.

---

### Task 1: 저장소 전환과 플러그인 빌드 뼈대

**Files:**
- Delete: `cmd/`, `internal/`, `design/`, `go.mod`, `docs/design/`, `docs/specs/2026-09-*`·`2026-10-*`(새 설계 문서 `2026-11-30-daemok-plugin-design.md`와 이 계획만 남김), `docs/code-notes.md`, `.github/workflows/vuln.yml`
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `src/main/resources/META-INF/plugin.xml`
- Modify: `README.md`(플러그인 소개·설치·개발 명령으로 다시 씀), `CONTRIBUTING.md`(검사 명령을 Gradle로), `.gitignore`(`/.gradle/`, `/build/`, `/.intellijPlatform/` 추가), `.github/dependabot.yml`(`gomod` → `gradle`, `github-actions` 유지)

**Interfaces:**
- Produces: `./gradlew buildPlugin`이 `build/distributions/daemok-<version>.zip`을 만든다. 이후 태스크는 `plugin.xml`의 `<extensions defaultExtensionNs="com.intellij">`와 `<actions>`에 등록만 더한다.

- [ ] **Step 1: 태그를 찍는다**

Run: `git tag go-v0 5ed35f4`
Expected: `git show --stat go-v0`가 `Merge pull request #9`를 보인다. push는 Task 4에서 한다.

- [ ] **Step 2: 옛 파일을 지운다**

Run: `git rm -rq cmd internal design go.mod docs/design docs/code-notes.md .github/workflows/vuln.yml` 그리고 `docs/specs/` 안의 2026-09·2026-10 파일
Expected: `git ls-files`에 `.go`·`.yaml` 파일이 없다(`.github/*.yml` 제외).

- [ ] **Step 3: Gradle wrapper를 만든다**

Gradle 9.9.3 배포본을 scratchpad에 받아 `gradle wrapper --gradle-version 9.9.3`을 돌린다. 시스템에 설치하지 않는다.
Expected: `./gradlew --version`이 `Gradle 9.9.3`을 보인다.

- [ ] **Step 4: 빌드 파일과 `plugin.xml`을 쓴다**

`build.gradle.kts`: 플러그인 `org.jetbrains.kotlin.jvm` 2.4.21, `org.jetbrains.intellij.platform` 2.20.1. 저장소 `mavenCentral()`과 `intellijPlatform { defaultRepositories() }`. 의존 `intellijPlatform { local(...) 또는 goland("2026.3") ; bundledPlugin("org.jetbrains.plugins.go"); bundledPlugin("com.intellij.modules.jcef"); testFramework(TestFrameworkType.Platform) }`, `testImplementation("junit:junit:4.13.2")`, `testImplementation("org.opentest4j:opentest4j:1.3.0")`. `intellijPlatform.pluginConfiguration.ideaVersion { sinceBuild = "263.7307"; untilBuild = "263.*" }`. `gradle.properties`: `version=0.1.0`, `kotlin.stdlib.default.dependency=false`.
`plugin.xml`: `<id>com.tolelom.daemok</id>`, `<name>daemok</name>`, `<vendor>tolelom</vendor>`, `<depends>com.intellij.modules.platform</depends>`, `<depends>org.jetbrains.plugins.go</depends>`, `<depends>com.intellij.modules.jcef</depends>`, 빈 `<extensions>`·`<actions>`.

- [ ] **Step 5: 빌드와 구조 검사를 돌린다**

Run: `./gradlew buildPlugin verifyPluginStructure`
Expected: BUILD SUCCESSFUL, `build/distributions/daemok-0.1.0.zip` 존재.

- [ ] **Step 6: README·CONTRIBUTING·.gitignore·dependabot을 고치고 커밋한다**

```bash
git add -A settings.gradle.kts build.gradle.kts gradle.properties gradle gradlew gradlew.bat src README.md CONTRIBUTING.md .gitignore .github/dependabot.yml
git commit -m "build: Go 구현을 지우고 GoLand 플러그인 빌드 뼈대로 바꾼다(옛 구현은 go-v0)"
```

### Task 2: 지도 편집기 탭

**Files:**
- Create: `src/main/kotlin/com/tolelom/daemok/map/MapFile.kt`, `MapEditorProvider.kt`, `MapEditor.kt`, `src/main/resources/web/index.html`
- Modify: `plugin.xml`(`<fileEditorProvider implementation="com.tolelom.daemok.map.MapEditorProvider"/>`)
- Test: `src/test/kotlin/com/tolelom/daemok/map/MapEditorProviderTest.kt`

**Interfaces:**
- Produces: `class MapFile : LightVirtualFile("daemok")` (쓰기 불가). `class MapEditorProvider : FileEditorProvider, DumbAware` (`editorTypeId = "daemok-map"`, `policy = HIDE_DEFAULT_EDITOR`, `accept`는 `file is MapFile`일 때만 참). `class MapEditor(file: MapFile) : UserDataHolderBase(), FileEditor` — `component`는 JCEF를 쓸 수 있으면 `JBCefBrowser`의 컴포넌트, 아니면 `JBLabel(MapEditor.UNSUPPORTED_TEXT)`. `companion object { const val UNSUPPORTED_TEXT = "이 IDE에서는 내장 브라우저(JCEF)를 쓸 수 없어 지도를 보여 줄 수 없습니다." }`. `fun mapHtml(): String`(리소스 `/web/index.html` 읽기).

- [ ] **Step 1: 실패하는 테스트를 쓴다** (`BasePlatformTestCase`)

```kotlin
fun testAcceptsOnlyMapFile() {
    val provider = MapEditorProvider()
    assertTrue(provider.accept(project, MapFile()))
    assertFalse(provider.accept(project, LightVirtualFile("main.go", "package main")))
}

// 헤드리스 테스트에서는 JCEF가 없으므로 안내 문구 쪽 길을 탄다.
fun testShowsNoticeWithoutJcef() {
    val editor = MapEditorProvider().createEditor(project, MapFile()) as MapEditor
    val label = UIUtil.findComponentOfType(editor.component, JBLabel::class.java)
    assertEquals(MapEditor.UNSUPPORTED_TEXT, label?.text)
    Disposer.dispose(editor)
}

fun testMapHtmlIsBundled() {
    assertTrue(mapHtml().contains("<title>daemok</title>"))
}
```

- [ ] **Step 2: 실패를 확인한다**

Run: `./gradlew test --tests '*MapEditorProviderTest*'`
Expected: 컴파일 실패(`MapEditorProvider` 없음).

- [ ] **Step 3: `MapFile`·`MapEditorProvider`·`MapEditor`·`index.html`을 쓰고 `plugin.xml`에 등록한다**

`MapEditor`는 생성 때 `JBCefApp.isSupported()`로 갈래를 고르고, 브라우저를 만들었으면 `loadHTML(mapHtml())` 후 `Disposer.register(this, browser)`. `index.html`은 `<title>daemok</title>`과 IDE 배경과 어울리는 빈 화면(배경색만 있는 body)이다. 장식은 넣지 않는다.

- [ ] **Step 4: 테스트 통과를 확인한다**

Run: `./gradlew test --tests '*MapEditorProviderTest*'`
Expected: 3 tests PASS.

- [ ] **Step 5: 커밋한다**

```bash
git add src/main/kotlin/com/tolelom/daemok/map src/main/resources/web/index.html src/main/resources/META-INF/plugin.xml src/test/kotlin/com/tolelom/daemok/map
git commit -m "feat: daemok 지도 편집기 탭과 JCEF 빈 화면을 더한다"
```

### Task 3: 지도 열기 동작

**Files:**
- Create: `src/main/kotlin/com/tolelom/daemok/map/MapOpener.kt`, `src/main/kotlin/com/tolelom/daemok/map/OpenMapAction.kt`
- Modify: `plugin.xml`(`<action id="daemok.OpenMap" class="com.tolelom.daemok.map.OpenMapAction" text="Open daemok Map"><add-to-group group-id="ToolsMenu" anchor="last"/></action>`)
- Test: `src/test/kotlin/com/tolelom/daemok/map/MapOpenerTest.kt`

**Interfaces:**
- Consumes: Task 2의 `MapFile`, `MapEditorProvider`.
- Produces: `@Service(Service.Level.PROJECT) class MapOpener(private val project: Project)`의 `fun open()` — 프로젝트마다 만든 `MapFile` 하나를 `FileEditorManager.openFile(file, focusEditor = true)`로 연다. `OpenMapAction : AnAction(), DumbAware`의 `actionPerformed`는 `e.project?.service<MapOpener>()?.open()`, `update`는 프로젝트가 없으면 숨긴다.

- [ ] **Step 1: 실패하는 테스트를 쓴다**

```kotlin
// 메뉴를 여러 번 눌러도 탭은 하나다.
fun testOpenTwiceKeepsOneTab() {
    val opener = project.service<MapOpener>()
    opener.open()
    opener.open()
    val maps = FileEditorManager.getInstance(project).openFiles.filterIsInstance<MapFile>()
    assertEquals(1, maps.size)
}

fun testOpenedTabUsesMapEditor() {
    project.service<MapOpener>().open()
    val file = FileEditorManager.getInstance(project).openFiles.filterIsInstance<MapFile>().single()
    val editors = FileEditorManager.getInstance(project).getAllEditors(file)
    assertTrue(editors.any { it is MapEditor })
}
```

`tearDown`에서 `FileEditorManagerEx.getInstanceEx(project).closeAllFiles()`.

- [ ] **Step 2: 실패를 확인한다**

Run: `./gradlew test --tests '*MapOpenerTest*'`
Expected: 컴파일 실패(`MapOpener` 없음).

- [ ] **Step 3: `MapOpener`·`OpenMapAction`을 쓰고 `plugin.xml`에 동작을 등록한다**

- [ ] **Step 4: 전체 테스트 통과를 확인한다**

Run: `./gradlew test`
Expected: 5 tests PASS.

- [ ] **Step 5: 커밋한다**

```bash
git add src/main/kotlin/com/tolelom/daemok/map src/main/resources/META-INF/plugin.xml src/test/kotlin/com/tolelom/daemok/map
git commit -m "feat: Tools 메뉴에서 프로젝트마다 하나인 daemok 지도 탭을 연다"
```

### Task 4: CI와 실제 GoLand 확인

**Files:**
- Modify: `.github/workflows/ci.yml`(Go 단계를 지우고 `actions/checkout@v7` → `actions/setup-java@v6`(temurin 21) → `gradle/actions/setup-gradle@v6` → `./gradlew buildPlugin verifyPluginStructure test`)

- [ ] **Step 1: CI를 고치고 로컬에서 같은 명령을 `daemok.localGoLand` 없이 돌린다**

Run: `./gradlew buildPlugin verifyPluginStructure test -Pdaemok.localGoLand=`
Expected: GoLand 2026.3을 내려받아 BUILD SUCCESSFUL. 내려받기 경로가 CI에서도 동작하는지 확인하는 단계다.

- [ ] **Step 2: 실제 GoLand에서 확인한다**

`./gradlew runIde`로 샌드박스 GoLand를 띄워 Go 프로젝트(daemok `go-v0` 체크아웃이나 tolchain)를 열고 Tools → Open daemok Map. 탭이 열리고 빈 화면이 보이는지, 두 번 눌러도 탭이 하나인지, 탭을 끌어 별도 창으로 뺄 수 있는지 본다. 그다음 `build/distributions/daemok-0.1.0.zip`을 평소 GoLand에 Install Plugin from Disk로 설치해 같은 것을 본다(설치는 사용자가 한다).

- [ ] **Step 3: 커밋하고 브랜치·태그를 push해 PR을 연다**

```bash
git add .github/workflows/ci.yml
git commit -m "ci: Go 검사를 플러그인 빌드·구조 검사·테스트로 바꾼다"
git push origin go-v0
```
PR CI가 통과해야 한다.
