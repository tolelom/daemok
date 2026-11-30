// Package workspace는 설계 읽기, 설계 검사, 생성, 디스크의 생성 파일 대조를 묶는다.
// 명령, serve, mcp, 초안이 같은 진단 목록을 쓰도록 한 곳에 둔다.
package workspace

import (
	"bytes"
	"io/fs"
	"maps"
	"os"
	"path"
	"path/filepath"
	"slices"
	"sort"
	"strings"

	"github.com/tolelom/daemok/internal/check"
	"github.com/tolelom/daemok/internal/codescan"
	"github.com/tolelom/daemok/internal/gen/golang"
	"github.com/tolelom/daemok/internal/gen/ts"
	"github.com/tolelom/daemok/internal/gosrc"
	"github.com/tolelom/daemok/internal/model"
	"github.com/tolelom/daemok/internal/yaml"
)

type Plan struct {
	Write  []golang.File
	Delete []string
	Refuse []Refusal
}

type Refusal struct {
	Path   string
	Reason string
}

type Result struct {
	Model       *model.Model
	Diagnostics model.Diagnostics
	Fatal       bool
	Plan        *Plan
	Files       []golang.File
	Others      model.Diagnostics
	Code        model.Diagnostics
}

func Run(designDir, root string) Result {
	m, diags := model.Load(designDir)
	return run(m, diags, designDir, root)
}

func Check(designDir, root string) Result {
	if st, err := os.Stat(root); err != nil || !st.IsDir() {
		var diags model.Diagnostics
		diags.Errorf(yaml.Pos{File: root}, "코드 루트가 없다")
		return Result{Diagnostics: diags, Fatal: true}
	}
	return Run(designDir, root)
}

func RunSources(files map[string][]byte, designDir, root string) Result {
	m, diags := model.LoadSources(files)
	return run(m, diags, designDir, root)
}

func Load(designDir string) (*model.Model, model.Diagnostics) {
	m, diags := model.Load(designDir)
	return m, checkDesign(m, diags)
}

func LoadSources(files map[string][]byte) (*model.Model, model.Diagnostics) {
	m, diags := model.LoadSources(files)
	return m, checkDesign(m, diags)
}

func checkDesign(m *model.Model, diags model.Diagnostics) model.Diagnostics {
	if !diags.HasErrors() {
		diags = append(diags, check.Run(m)...)
	}
	diags.Sort()
	return diags
}

func run(m *model.Model, loaded model.Diagnostics, designDir, root string) Result {
	unreadable := loaded.HasErrors()
	diags := checkDesign(m, loaded)
	if diags.HasErrors() {
		return Result{Model: m, Diagnostics: diags, Fatal: unreadable}
	}
	files, err := golang.Generate(m)
	if err != nil {
		return generateFailed(m, diags, designDir, err)
	}
	existing, err := scanGenerated(root)
	if err != nil {
		return rootUnreadable(m, diags, root, err)
	}
	typescript := tsFile(m, root)
	diags = append(diags, typescript.warnings...)
	files, existing = typescript.addTo(files, existing)
	plan, fresh := planFiles(root, files, existing)
	scanned := codescan.Scan(m, root)
	return newResult(m, diags, fresh, scanned, plan, files)
}

func generateFailed(m *model.Model, diags model.Diagnostics, designDir string, err error) Result {
	diags.Errorf(yaml.Pos{File: designDir}, "생성할 수 없다: %v", err)
	diags.Sort()
	return Result{Model: m, Diagnostics: diags}
}

func rootUnreadable(m *model.Model, diags model.Diagnostics, root string, err error) Result {
	diags.Errorf(yaml.Pos{File: root}, "코드 루트를 읽을 수 없다: %v", err)
	diags.Sort()
	return Result{Model: m, Diagnostics: diags, Fatal: true}
}

func scanGenerated(root string) (map[string][]byte, error) {
	out := map[string][]byte{}
	if _, err := os.Stat(root); os.IsNotExist(err) {
		return out, nil
	}
	err := filepath.WalkDir(root, func(p string, d fs.DirEntry, err error) error {
		if err != nil {
			return err
		}
		if d.IsDir() {
			if p != root && SkipDir(d.Name()) {
				return filepath.SkipDir
			}
			return nil
		}
		if !strings.HasSuffix(p, ".go") || d.Type()&fs.ModeSymlink != 0 {
			return nil
		}
		src, generated, err := readGenerated(p)
		if err != nil || !generated {
			return err
		}
		rel, err := filepath.Rel(root, p)
		if err != nil {
			return err
		}
		out[filepath.ToSlash(rel)] = src
		return nil
	})
	return out, err
}

func SkipDir(name string) bool { return gosrc.SkipDir(name) }

func readGenerated(p string) (src []byte, generated bool, err error) {
	src, err = os.ReadFile(p)
	if err != nil {
		return nil, false, err
	}
	src = bytes.ReplaceAll(src, []byte("\r\n"), []byte("\n"))
	return src, golang.IsDaemokGenerated(src), nil
}

type tsOutput struct {
	file     *golang.File
	onDisk   []byte
	warnings model.Diagnostics
}

func tsFile(m *model.Model, root string) tsOutput {
	content, ok := ts.Generate(m)
	if !ok {
		return tsOutput{}
	}
	p := path.Clean(m.TSOut)
	full := filepath.Join(root, filepath.FromSlash(p))
	if st, err := os.Stat(filepath.Dir(full)); err != nil || !st.IsDir() {
		var warnings model.Diagnostics
		warnings.Warnf(m.TSOutPos, "ts_out 디렉토리가 없어 TS 파일을 쓰지 않는다: %s", p)
		return tsOutput{warnings: warnings}
	}
	out := tsOutput{file: &golang.File{Path: p, Content: content}}
	if src, generated, err := readGenerated(full); err == nil && generated {
		out.onDisk = src
	}
	return out
}

func (t tsOutput) addTo(files []golang.File, existing map[string][]byte) ([]golang.File, map[string][]byte) {
	if t.file == nil {
		return files, existing
	}
	existing = maps.Clone(existing)
	if t.onDisk != nil {
		existing[t.file.Path] = t.onDisk
	}
	return append(slices.Clone(files), *t.file), existing
}

func planFiles(root string, files []golang.File, existing map[string][]byte) (*Plan, model.Diagnostics) {
	var fresh model.Diagnostics
	plan := &Plan{}
	for _, f := range files {
		pos := yaml.Pos{File: filepath.Join(root, filepath.FromSlash(f.Path))}
		if kind := blocked(root, f.Path); kind != notBlocked {
			plan.Refuse = append(plan.Refuse, Refusal{
				Path:   f.Path,
				Reason: kind.reason(),
			})
			fresh.Errorf(pos, kind.diagnostic(), f.Path)
			continue
		}
		content, generated := existing[f.Path]
		switch {
		case !generated:
			plan.Write = append(plan.Write, f)
			fresh.Errorf(pos, "생성 파일이 없다: %s (daemok gen)", f.Path)
		case !bytes.Equal(content, f.Content):
			plan.Write = append(plan.Write, f)
			fresh.Errorf(pos, "생성 파일이 설계와 다르다: %s (daemok gen)", f.Path)
		}
	}
	for _, p := range staleFiles(files, existing) {
		plan.Delete = append(plan.Delete, p)
		fresh.Errorf(yaml.Pos{File: filepath.Join(root, filepath.FromSlash(p))}, "설계에 없는 생성 파일: %s (daemok gen)", p)
	}
	return plan, fresh
}

func blocked(root, slashPath string) blockKind {
	p := root
	parts := strings.Split(slashPath, "/")
	for i, el := range parts {
		p = filepath.Join(p, el)
		st, err := os.Lstat(p)
		if err != nil {
			return notBlocked
		}
		if st.Mode()&os.ModeSymlink != 0 {
			return blockedBySymlink
		}
		if i == len(parts)-1 {
			if st.IsDir() {
				return blockedByDirectory
			}
			if !hasHeader(p) {
				return blockedByHandwritten
			}
		}
	}
	return notBlocked
}

type blockKind int

const (
	notBlocked blockKind = iota
	blockedBySymlink
	blockedByDirectory
	blockedByHandwritten
)

func (k blockKind) reason() string {
	switch k {
	case blockedBySymlink:
		return "심볼릭 링크"
	case blockedByDirectory:
		return "디렉토리"
	default:
		return "생성 헤더가 없는 파일"
	}
}

func (k blockKind) diagnostic() string {
	switch k {
	case blockedBySymlink:
		return "생성 경로에 심볼릭 링크가 있다: %s"
	case blockedByDirectory:
		return "생성 경로에 디렉토리가 있다: %s"
	default:
		return "생성 헤더가 없는 파일이 생성 경로에 있다: %s"
	}
}

func hasHeader(p string) bool {
	_, generated, err := readGenerated(p)
	return err == nil && generated
}

func staleFiles(files []golang.File, existing map[string][]byte) []string {
	out := map[string]bool{}
	for _, f := range files {
		out[f.Path] = true
	}
	var stale []string
	for p := range existing {
		if !out[p] {
			stale = append(stale, p)
		}
	}
	sort.Strings(stale)
	return stale
}

func newResult(m *model.Model, diags, fresh, scanned model.Diagnostics, plan *Plan, files []golang.File) Result {
	others := append(slices.Clone(diags), scanned...)
	others.Sort()
	all := append(slices.Clone(others), fresh...)
	all.Sort()
	code := append(slices.Clone(fresh), scanned...)
	return Result{
		Model:       m,
		Diagnostics: all,
		Plan:        plan,
		Files:       files,
		Others:      others,
		Code:        code,
	}
}

func Apply(root string, plan *Plan) error {
	for _, f := range plan.Write {
		p := filepath.Join(root, filepath.FromSlash(f.Path))
		if err := os.MkdirAll(filepath.Dir(p), 0o755); err != nil {
			return err
		}
		if err := os.WriteFile(p, f.Content, 0o644); err != nil {
			return err
		}
	}
	for _, d := range plan.Delete {
		p := filepath.Join(root, filepath.FromSlash(d))
		if err := os.Remove(p); err != nil {
			return err
		}
		removeEmptyDirs(root, filepath.Dir(p))
	}
	return nil
}

func removeEmptyDirs(root, dir string) {
	rootAbs, _ := filepath.Abs(root)
	for {
		abs, _ := filepath.Abs(dir)
		if abs == rootAbs || !strings.HasPrefix(abs, rootAbs+string(filepath.Separator)) {
			return
		}
		if entries, err := os.ReadDir(dir); err != nil || len(entries) > 0 {
			return
		}
		if os.Remove(dir) != nil {
			return
		}
		dir = filepath.Dir(dir)
	}
}

func DefaultDesignDir(root string) string { return filepath.Join(root, "design") }
