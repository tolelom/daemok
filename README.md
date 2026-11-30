# daemok

> GoLand 안에서 Go 프로젝트의 구조를 편집기 탭으로 크게 보고, 그 자리에서 고치면 코드가 바뀌는 플러그인입니다.

GoLand 2026.3 · Kotlin

설계는 [docs/specs/2026-11-30-daemok-plugin-design.md](docs/specs/2026-11-30-daemok-plugin-design.md)에 있습니다. 설계 YAML에서 코드를 생성하던 이전 Go 구현은 태그 `go-v0`에 있습니다.

## 지금 되는 것

- Tools → Open daemok Map으로 프로젝트마다 하나인 지도 탭을 엽니다. 지금은 빈 화면입니다.

## 설치

1. [Releases](https://github.com/tolelom/daemok/releases)에서 `daemok-<버전>.zip`을 받습니다.
2. GoLand Settings → Plugins → 톱니바퀴 → Install Plugin from Disk에서 zip을 고릅니다.

## 개발

명령과 규칙은 [CONTRIBUTING.md](CONTRIBUTING.md)에 있습니다.
