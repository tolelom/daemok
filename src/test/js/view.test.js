const test = require('node:test');
const assert = require('node:assert');
const view = require('../../main/resources/web/view.js');

function pkg(dir) {
  return { importPath: 'e.com/m/' + dir, dir, name: dir.split('/').pop(), files: 1 };
}

const shop = {
  project: 'shop',
  packages: ['cmd/shop', 'internal/cart/add', 'internal/cart/remove', 'internal/price', 'internal/stock/count', 'internal/stock/move', 'internal/stock'].map(pkg),
  dependencies: [
    { from: 'e.com/m/cmd/shop', to: 'e.com/m/internal/cart/add' },
    { from: 'e.com/m/cmd/shop', to: 'e.com/m/internal/cart/remove' },
    { from: 'e.com/m/internal/cart/add', to: 'e.com/m/internal/price' },
    { from: 'e.com/m/internal/cart/add', to: 'e.com/m/internal/stock/count' },
    { from: 'e.com/m/internal/stock/move', to: 'e.com/m/internal/stock/count' },
  ],
};

// 묶음을 하나도 펼치지 않으면 맨 위 디렉토리만 보이고, 그 사이 import는 개수가 붙은 화살표 하나로 합쳐진다.
test('collapsed top level aggregates edges between groups', () => {
  const tree = view.buildTree(shop.packages);
  const shown = view.visible(tree, new Set());
  assert.deepStrictEqual(shown.items.map((i) => i.id).sort(), ['cmd', 'internal']);
  assert.deepStrictEqual(view.edges(shop.dependencies, shown.ownerOf), [{ from: 'cmd', to: 'internal', count: 2 }]);
});

// 같은 묶음 안의 import는 묶음이 접혀 있으면 화살표가 아니다.
test('edges inside one collapsed group disappear', () => {
  const tree = view.buildTree(shop.packages);
  const shown = view.visible(tree, new Set(['internal']));
  const found = view.edges(shop.dependencies, shown.ownerOf);
  assert.ok(!found.some((e) => e.from === e.to));
  assert.deepStrictEqual(found, [
    { from: 'cmd', to: 'internal/cart', count: 2 },
    { from: 'internal/cart', to: 'internal/price', count: 1 },
    { from: 'internal/cart', to: 'internal/stock', count: 1 },
  ]);
});

// 펼친 묶음은 상자가 아니라 틀이 되고, 안의 항목은 그 틀을 부모로 갖는다. 패키지이면서 하위 패키지가 있는 디렉토리는 펼치면 자기 자신도 상자로 남는다.
test('expanded group becomes a frame and keeps its own package', () => {
  const tree = view.buildTree(shop.packages);
  const shown = view.visible(tree, new Set(['internal', 'internal/stock']));
  const stock = shown.items.filter((i) => i.parent === 'internal/stock').map((i) => i.id).sort();
  assert.deepStrictEqual(stock, ['internal/stock/count', 'internal/stock/move', 'pkg:internal/stock']);
  assert.ok(shown.frames.some((f) => f.id === 'internal/stock' && f.parent === 'internal'));
});

// 하위 패키지가 하나뿐인 디렉토리는 묶음이 아니라 그 패키지 상자로 바로 보인다.
test('single package directory is shown as the package', () => {
  const tree = view.buildTree(shop.packages);
  const shown = view.visible(tree, new Set());
  const cmd = shown.items.find((i) => i.id === 'cmd');
  assert.strictEqual(cmd.kind, 'package');
  assert.strictEqual(cmd.dir, 'cmd/shop');
});

// 처음에는 보이는 상자가 한도를 넘지 않는 선에서 큰 묶음부터 펼친다.
test('initial expansion opens the largest group within the limit', () => {
  const tree = view.buildTree(shop.packages);
  assert.deepStrictEqual([...view.initialExpanded(tree, 4)].sort(), ['internal']);
  assert.deepStrictEqual([...view.initialExpanded(tree, 1)], []);
});

// 프로젝트 루트 패키지는 맨 위에 그 패키지 상자로 보인다.
test('root package is a top level item', () => {
  const tree = view.buildTree([pkg('a'), { importPath: 'e.com/m', dir: '.', name: 'main', files: 1 }]);
  const shown = view.visible(tree, new Set());
  assert.deepStrictEqual(shown.items.map((i) => i.id).sort(), ['a', 'pkg:.']);
});

// 구현 관계도 import와 같은 방식으로 보이는 항목 사이에 합쳐지고, 종류가 붙는다.
test('implementations aggregate like imports with their kind', () => {
  const tree = view.buildTree(shop.packages);
  const shown = view.visible(tree, new Set());
  const impls = [
    { from: 'e.com/m/internal/cart/add', to: 'e.com/m/cmd/shop' },
    { from: 'e.com/m/internal/price', to: 'e.com/m/cmd/shop' },
  ];
  assert.deepStrictEqual(view.links({ ...shop, implementations: impls }, shown.ownerOf), [
    { from: 'cmd', to: 'internal', count: 2, kind: 'import' },
    { from: 'internal', to: 'cmd', count: 2, kind: 'implements' },
  ]);
});
