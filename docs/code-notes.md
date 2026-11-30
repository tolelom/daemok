# 코드 노트

운영 코드(_test.go가 아닌 .go)에는 주석을 두지 않는다. 예외는 패키지 주석과 //go:embed 같은 지시문이다. 패키지 주석은 daemok init이 모듈 summary로 읽으므로 코드에 둔다. 여기에는 이름과 코드만으로 보이지 않는 이유와, 다른 곳과 같게 맞춰야 하는 규칙만 둔다.

## cmd/daemok/paths.go

- `parse`: flag는 첫 위치 인자에서 멈추므로, 남은 인자를 거부하지 않으면 그 뒤의 플래그가 조용히 버려진다.

## cmd/daemok/rename.go

- `runRename`: flag는 첫 위치 인자에서 멈추므로 위치 인자를 하나씩 떼며 나머지 플래그를 계속 읽는다.

## internal/check/check.go

- `checker.layerTargets`: query 구현은 data 모듈만 import하는 끝 패키지라 다시 부르는 쪽이 없으므로, tier 방향과 순환에서 query 계약은 뺀다.

## internal/check/events.go

- `checker.dependsOnKind`: 없는 모듈은 참조 검사가 이미 잡으므로 넘긴다.

## internal/check/l2.go

- `checker.selfDependency`: cycles는 그룹으로 접은 뒤 자기 간선을 버리므로, 자기 의존(멤버가 자기 그룹에 의존하는 것 포함)은 여기서 따로 잡는다.
- `checker.cycles`: 멤버는 그룹으로 접는다. 멤버를 가리키는 의존은 그 그룹으로, 멤버의 예외는 그룹의 의존으로 본다. 그룹에 의존하면 멤버에도 의존할 수 있으므로 멤버 예외를 거치는 순환도 여기서 잡힌다. 형제 멤버로 가는 예외는 그룹 자신으로 접히므로 빼고, 형제 사이 순환은 siblingCycles가 잡는다.
- `checker.contractRoles`: query 구현은 <모듈 path>/query에 두므로 path가 이미 /query로 끝나면 query/query가 된다.

## internal/check/refs.go

- `checker.handleValue`: 핸들러 종류나 enum이 없으면 다른 곳에서 이미 오류이므로 조용히 넘긴다.

## internal/codescan/cpp.go

- `stripComments`: 영숫자 뒤의 '는 숫자 구분자(1'000)로 본다. u'x' 같은 접두사 붙은 문자 리터럴은 리터럴로 보지 않는다.

## internal/codescan/handwritten.go

- `scanner.handWritten`: 일반 함수의 본문은 gen과 관계없이 손으로 쓰므로 함수는 보지 않는다.

## internal/codescan/literals.go

- `scanner.adHocErrors`: 상황마다 메시지가 다른 정당한 경우가 섞여 있어 경고(--strict 실패)가 아닌 정보로 둔다.
- `scanner.enumLiterals`: 로그 키나 외부 프로토콜 문자열처럼 비교·switch·SQL 자리표시자 밖의 같은 문자열은 enum과 상관없을 때가 많아 보지 않는다.

## internal/codescan/shape.go

- `matchName`: 생성 이름은 AvatarUrl, 손으로 쓴 이름은 AvatarURL일 수 있어 대조 키를 따로 둔다.
- `importBase`: 생성기가 설계 모듈 패키지와 표준 라이브러리를 import 경로의 마지막 요소로 한정하므로 코드 쪽도 그렇게 바꾼다. go_module 밖 패키지는 설계에 코드와 같은 이름으로 적으므로 그대로 둔다.

## internal/coverage/coverage.go

- `Row`: 설계는 에러 계약이 있는 함수만 두므로 함수를 뺀 비율을 따로 볼 수 있게 한다.

## internal/designdiff/collect.go

- `collect`: 같은 종류·ID가 두 번 나오면 어느 쪽 변경을 볼지 정할 수 없어 오류다.

## internal/designdiff/compare.go

- `pairRenames`: 빈 노드는 무엇과도 같아 짝짓지 않는다.
- `sameScalar`: 따옴표는 따옴표를 떼면 문자열이 아닌 값이 될 때만 뜻이 있다.

## internal/designdiff/run.go

- `Run`: Glob은 디렉토리 이름의 [ ]를 패턴으로 읽으므로 목록을 직접 거른다.

## internal/edit/apply.go

- `ApplyConfined`: 사람이 화면에서 누르지 않는 경로(MCP)가 설계 디렉토리 밖을 고치지 못하게 한다. 화면 편집은 Apply로 링크를 따라간다.
- `renameRetry`: Windows에서 다른 쪽(감시, 에디터, 백신)이 대상을 잠깐 열고 있으면 이름 바꾸기가 실패한다.

## internal/edit/edit.go

- `plainID`: 모델은 모듈 ID를 snake_case로 강제하지 않으므로 따옴표 없이 쓸 수 있는지 따로 본다.
- `text.starts`: BOM이 있으면 첫 줄은 BOM 뒤에서 시작한다. 파서가 BOM을 떼고 열을 센다.
- `open`: 모듈과 그룹은 depends_on이 함께 가리키는 이름공간이라 ID가 겹치지 않는다.

## internal/edit/pin.go

- `Pin`: 블록 맵의 위치는 첫 항목 위치라 들여쓰기는 첫 항목 열에서 얻는다.

## internal/edit/replace.go

- `plainStop`: 블록 형식 평문에는 [ ]가 들어갈 수 있어 토큰 끝을 원문에서 찾지 않고 Old 길이로 자른 뒤 다음 글자가 경계인지 본다.
- `Replace`: 이스케이프가 든 따옴표 토큰은 원문과 값이 달라 바꾸지 않는다. 뒤의 위치부터 바꿔 앞의 교체가 뒤 위치를 밀지 않는다.

## internal/gen/golang/events.go

- `gen.eventMap`: optional 필드는 값이 있을 때만 역참조해서 넣어, map에는 JSON을 거친 것과 같은 모양의 값만 들어간다.
- `numberHelper`: JSON을 거친 float64와 Go에서 넣은 정수를 모두 받는다. float64를 거쳐 옮기지 않아 큰 정수도 그대로다.

## internal/gen/golang/file.go

- `IsDaemokGenerated`: 이 판정으로 고아 생성 파일을 지우므로 손으로 쓴 파일을 생성 파일로 보지 않게 첫 줄이 정확히 Header일 때만 참으로 본다. daemok은 늘 첫 줄에 헤더를 쓴다.

## internal/gen/golang/gen.go

- `gen.consts`: 앞자리 0을 8진수로 읽지 않게 한다.
- `gen.methodSig`: 주석에 쓰는 시그니처라 import하지 않고 패키지 이름만 붙인다.
- `gen.reachable`: 설계 검사의 도달 판정(`checker.reachable`)과 같은 규칙이어야 한다.

## internal/gen/golang/needs.go

- `gen.executableContracts`: call 계약은 구현 타입이 정해져 있지 않아 뺀다.

## internal/gen/ts/ts.go

- `Generate`: gen: false는 Go 선언을 손으로 썼다는 뜻이라 TS에는 영향이 없다. 앞자리 0은 TS 모듈에서 문법 오류다.

## internal/gen/ts/types.go

- `FieldType`: optional 필드는 생성 코드가 omitempty로 키를 빼므로 TS에서 키를 선택으로 쓰고, 타입은 키가 있을 때의 값이다. omitempty는 nil 포인터와 빈 슬라이스·bytes를 빼므로 그 null은 붙이지 않는다.

## internal/gitbase/gitbase.go

- `Files`: -z는 경로를 따옴표로 감싸지 않고 NUL로 구분해 비ASCII 경로도 그대로 받는다.
- `Dirty`: 이름 바꾸기·복사는 원래 이름을 다음 칸에 하나 더 준다.
- `NewWorktree`: .git/info/exclude에 /.worktrees/를 더해 주 worktree의 status에 보이지 않게 한다.

## internal/gosrc/gosrc.go

- `Files`: OS·아키텍처 조건은 모두 참으로 보아 어느 플랫폼의 파일이든 읽는다. build 조건을 보려고 mode에 parser.ParseComments를 더한다.

## internal/infer/collect.go

- `collect`: 본문만 깨진 파일(작업 중인 파일)은 import만 읽어 의존에 넣는다.

## internal/infer/draft.go

- `Report.Cycles`: 모든 플랫폼의 파일을 합쳐 보면 순환이 생길 수 있다.
- `Report.GroupCandidates`: 그룹은 핸들러 종류(L3)가 있어야 해서 초안에 넣지 않고 제안만 한다.
- `groupCandidates`: 루트 바로 아래 디렉토리는 프로젝트의 큰 구조라 보지 않는다.

## internal/infer/hints.go

- `fileHints`: 설계 노드는 exported Go 이름을 만들어서 unexported 타입·값은 gen: false로 올려도 대응하지 않는다. init --l3와 같은 기준이다.
- `stringTypes`: 설계 enum은 문자열 값이라 기반 타입이 string인 것만 enum 후보다. init --l3와 같은 기준이다(별칭과 제네릭 제외).

## internal/lift/collect.go

- `collector.unit`: 내장 타입 이름이 되는 ID는 설계 검사가 막으므로 가리키지 않는다.

## internal/lift/dedupe.go

- `platformVariants`: 한 플랫폼의 값을 설계에 적으면 다른 플랫폼에서 틀리므로 내용이 다른 플랫폼 선언은 모두 뺀다.
- `relink`: 수집할 때는 다른 모듈의 어떤 선언이 초안에 남을지 몰라 코드 이름으로 두고, 남은 것만 나중에 ID로 바꾼다.
- `dedupe`: 초안 YAML에 같은 키가 두 번 나오면 설계를 읽을 수 없다. 에러는 ID가 Go 이름이고 enum은 go 블록이 달라 모듈 ID를 붙이지 않는다.

## internal/lift/funcs.go

- `collector.funcs`: 에러 ID는 모듈을 붙이지 않아, dedupe 전에 풀면 빠진 초안 에러 대신 같은 ID의 다른 모듈 에러를 가리킨다. 그래서 모듈과 Go 이름으로 들고 있다가 resolveFuncErrors가 푼다.
- `resolveFuncErrors`: 설계의 다른 에러와 ID가 겹치는 초안 에러는 검증에서 빠지므로 풀지 않는다. 반환하는 에러를 하나라도 풀지 못하면 에러 계약이 모자라므로 함수를 뺀다.

## internal/lift/lift.go

- `draftKey`: 설계는 경로 순으로 합쳐지고 중복 ID 진단은 뒤에 나온 쪽에 붙으므로, 초안이 언제나 마지막에 오도록 가장 뒤의 설계 경로에 이름을 덧붙인다.

## internal/lift/types.go

- `optionalField`: 생성 코드는 optional 필드에 omitempty를 붙이고 포인터·슬라이스가 아니면 포인터로 감싼다. 그래서 *T는 T로, []T와 bytes는 그대로 쓰고, 값 타입은 모양이 달라지므로 그대로 둔다.
- `collector.contract`: 생성 계약이 반환 끝에 error를 붙이므로 메서드는 반환 끝이 error여야 한다.
- `collector.fieldType`: *, [가 들어가면 YAML 평문이 될 수 없어 따옴표로 감싼다.

## internal/lift/validate.go

- `validate`: 초안 밖에 새 오류·경고가 생기면 어느 노드 탓인지 알 수 없어 오류로 끝낸다. 한 라운드는 진단이 난 노드를 모두 빼므로 라운드 수는 참조 연쇄의 깊이다. YAML 문법 오류처럼 첫 오류에서 멈추는 진단이면 노드를 하나씩만 빼게 되어 상한에서 끝낸다.

## internal/lift/values.go

- `collector.enums`: go.prefix를 비우면 타입 이름이 접두사가 되므로 설계로 적을 수 없다.

## internal/mcp/server.go

- `Server.callTool`: 쓰기는 사용자가 등록한 서버의 설계 디렉토리에만 한다. 도구 인자로 경로를 바꾸지 못한다.

## internal/model/decode_l4.go

- `merger.steps`: 빈 목록과 형식 오류(nil)를 구분한다.

## internal/model/index.go

- `initialisms`: staticcheck ST1003의 기본 목록이다.

## internal/rename/kinds.go

- `namespace`: depends_on과 타입 문자열이 묶음을 함께 가리키므로 묶음 안에서 ID가 겹칠 수 없다.

## internal/rename/run.go

- `yamlKeyword`: 따옴표 없이 쓰면 YAML이 문자열이 아닌 값(null, 불리언)으로 읽어, 참조 자리에서 참조가 빈 값이 되고 검사도 잡지 못한다.
- `buildSuffix`: 규칙은 go/build의 goodOSArchFile과 같아야 한다.
- `Run`: 경로를 ID와 같은 값으로 적어 둔 노드는 그 키가 이미 고정이다.
- `pinFor`: go.name은 일반 함수에만 쓴다. 핸들러·계약 함수의 코드 이름은 생성 결과 비교가 지킨다.
- `verify`: TS 파일은 ts_out 디렉토리가 없으면 Files에 빠지므로 따로 비교한다. TS 이름은 고정 키가 아니라 ID에서 나온다.
- `sameCode`: enum·핸들러 종류 파일은 ID로 이름을 지어, 파일 이름만 바뀐 것은 코드 이름에 영향이 없어 받는다.

## internal/serve/edit.go

- `Server.editDesign`: 버전 확인부터 쓰기까지 한 번에 하나만 해서 같은 버전의 두 번째 요청은 409가 된다. 화면이 본 상태 뒤로 설계 파일 내용이 바뀌었을 때만 거부하고 코드만 바뀐 버전은 받는다.

## internal/serve/gen.go

- `Server.genPreview`: 설계 대조를 다시 돌리므로 상태에 넣지 않고 요청할 때만 만든다.

## internal/serve/guard.go

- `Server.guard`: 루프백에서 들을 때 다른 사이트가 브라우저를 통해 보내는 요청을 막는다. Host가 루프백이 아니면 DNS rebinding으로, POST의 Origin이 Host와 다르면 CSRF로 본다.

## internal/serve/l3.go

- `Server.l3Draft`: 검증에 설계 대조를 다시 돌리므로 요청할 때만 만든다.
- `createFree`: O_EXCL이라 동시에 저장해도 덮어쓰지 않는다.

## internal/serve/projects.go

- `repoName`: worktree 폴더 이름(.worktrees/daemok)은 저장소를 알려 주지 못해 주 worktree의 폴더 이름을 쓴다.
- `samePath`: git은 심볼릭 링크를 푼 경로를 주므로 링크를 풀어 비교한다.
- `Server.projects`: worktree가 하나뿐이면 지금 연 것뿐이라 보이지 않는다.
- `Server.initDraft`: 화면 알림이 짧도록 코드 루트 기준 슬래시 경로로 준다.
- `Server.initWorktree`: 만든 뒤 실패하면 worktree와 브랜치를 지워 같은 이름으로 다시 할 수 있게 한다.

## internal/serve/server.go

- `Server.designSum`: 편집의 409 판정에 쓴다.
- `Server.refreshMu`: 늦게 끝난 옛 상태가 새 버전 번호로 나가지 않게 상태 만들기를 한 번에 하나로 한다.
- `New`: 화면이 프로젝트 이름을 보이도록 절대경로로 둔다. 첫 Poll이 반드시 상태를 만들도록 서명을 어떤 실제 서명과도 다른 값으로 둔다.
- `refreshBuilt`: 테스트가 상태 만들기를 겹치게 하려고 바꾼다.
- `Server.publish`: 그사이 다른 프로젝트를 열었으면 버려, 늦게 끝난 옛 프로젝트의 상태가 새 상태를 덮지 않게 한다.

## internal/serve/view.go

- `vSystem`: 노드 목록은 설계 순서를 지키려고 배열이다.
- `toView`: 실패 경로는 생성되는 Run 함수(`flowRun`)와 같은 규칙이어야 한다.
- `fileSources`: 생성 규칙 표의 원본과 같아야 한다.

## internal/workspace/workspace.go

- `Check`: 코드 루트가 없으면 대조할 코드가 없어 통과로 보이므로 진행하지 않는다. gen은 없는 루트에 처음 생성할 수 있어야 하므로 Run을 그대로 쓴다.
- `tsFile`: ts_out은 코드 루트 밖일 수 있어 scanGenerated가 찾지 않는다. 상위 디렉토리가 없으면 프론트 저장소가 없는 곳으로 보고 쓰지 않는다. 경고는 gen도 출력하도록 대조 진단이 아닌 diags에 넣는다.
- `scanGenerated`: 아직 없는 코드 루트는 처음 생성할 때 만든다.

## internal/yaml/block.go

- `parser.continuePlain`: 키나 목록 항목처럼 보이는 줄은 이어 붙이지 않아 들여쓰기 오류로 남는다.

## internal/yaml/flow.go

- `fc`: 여러 줄 [ ]를 한 스트림으로 이어 읽기 위해 위치를 바이트마다 붙인다.
- `flow.plain`: 플로우 문맥의 평문 스칼라에 ": "가 오면 대개 쉼표가 빠진 것이다.
