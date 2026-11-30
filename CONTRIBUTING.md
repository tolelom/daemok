# 기여

## 검사

CI(`.github/workflows/ci.yml`)와 같은 검사입니다.

```bash
./gradlew buildPlugin verifyPluginStructure test
node --test src/test/js/*.test.js   # 화면의 묶음·화살표 로직(view.js)
```

GoLand를 내려받지 않고 설치된 GoLand로 빌드하려면 경로를 넘깁니다.

```bash
./gradlew test -Pdaemok.localGoLand=$HOME/opt/goland
```

## 실행

```bash
./gradlew runIde -Pdaemok.localGoLand=$HOME/opt/goland
```

샌드박스 GoLand가 뜹니다. Go 프로젝트를 열고 Tools → Open daemok Map을 누릅니다.

## 코드 규칙

- 운영 코드(`src/main`)에는 주석을 두지 않습니다. 테스트 파일에는 설명 주석을 둡니다.
