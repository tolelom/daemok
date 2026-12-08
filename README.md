# daemok

> GoLand 안에서 Go 프로젝트의 구조를 편집기 탭으로 크게 보고, 그 자리에서 고치면 코드가 바뀌는 플러그인입니다.

GoLand 2026.3 · Kotlin

설계는 [docs/specs/2026-11-30-daemok-plugin-design.md](docs/specs/2026-11-30-daemok-plugin-design.md)에 있습니다. 설계 YAML에서 코드를 생성하던 이전 Go 구현은 태그 `go-v0`에 있습니다.

## 지금 되는 것

- 메인 툴바 오른쪽의 daemok 아이콘이나 Tools → Open daemok Map으로 프로젝트마다 하나인 지도 탭을 엽니다.
- 지도는 프로젝트 안 Go 패키지를 디렉토리별로 묶어 상자로, 패키지 사이 import를 화살표로 그리고, import되는 쪽이 아래에 오도록 배치합니다. 묶음을 클릭하면 펼치고 틀 이름을 클릭하면 접습니다. 상자에 마우스를 올리거나 클릭하면 그 상자의 화살표만 진하게 보입니다.
- 다른 패키지의 interface를 구현하는 관계를 점선으로 함께 그립니다(인덱싱이 끝난 뒤).
- 끌어서 이동, 휠로 확대·축소, 패키지 상자를 더블클릭하면 Project 창에서 그 디렉토리를 고릅니다.
- 탭을 열 때와 새로고침 버튼을 누를 때 구조를 다시 읽습니다.

## 설치

1. `./gradlew buildPlugin`으로 `build/distributions/daemok-<버전>.zip`을 만듭니다.
2. GoLand Settings → Plugins → 톱니바퀴 → Install Plugin from Disk에서 zip을 고릅니다.

## 개발

명령과 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다.
