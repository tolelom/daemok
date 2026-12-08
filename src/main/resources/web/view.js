(function (exports) {
  function buildTree(packages) {
    const root = { path: '', children: new Map(), pkg: null };
    for (const pkg of packages) {
      if (pkg.dir === '.') {
        root.pkg = pkg;
        continue;
      }
      let node = root;
      for (const segment of pkg.dir.split('/')) {
        const path = node.path ? node.path + '/' + segment : segment;
        if (!node.children.has(segment)) node.children.set(segment, { path, children: new Map(), pkg: null });
        node = node.children.get(segment);
      }
      node.pkg = pkg;
    }
    return root;
  }

  function packagesUnder(node) {
    const found = node.pkg ? [node.pkg] : [];
    for (const child of node.children.values()) found.push(...packagesUnder(child));
    return found;
  }

  function relative(path, parent) {
    return parent ? path.slice(parent.length + 1) : path;
  }

  function visible(tree, expanded) {
    const shown = { items: [], frames: [], ownerOf: new Map() };
    if (tree.pkg) addPackage(shown, 'pkg:.', tree.pkg, tree.pkg.name, null);
    for (const child of tree.children.values()) addNode(shown, child, expanded, null);
    return shown;
  }

  function addNode(shown, node, expanded, parent) {
    const packages = packagesUnder(node);
    if (packages.length === 1) {
      addPackage(shown, node.path, packages[0], relative(packages[0].dir, parent), parent);
      return;
    }
    if (!expanded.has(node.path)) {
      shown.items.push({ id: node.path, kind: 'group', label: relative(node.path, parent), count: packages.length, parent });
      for (const pkg of packages) shown.ownerOf.set(pkg.importPath, node.path);
      return;
    }
    shown.frames.push({ id: node.path, label: relative(node.path, parent), parent });
    if (node.pkg) addPackage(shown, 'pkg:' + node.path, node.pkg, node.pkg.name, node.path);
    for (const child of node.children.values()) addNode(shown, child, expanded, node.path);
  }

  function addPackage(shown, id, pkg, label, parent) {
    shown.items.push({ id, kind: 'package', label, dir: pkg.dir, importPath: pkg.importPath, parent });
    shown.ownerOf.set(pkg.importPath, id);
  }

  function edges(dependencies, ownerOf) {
    const counts = new Map();
    for (const dependency of dependencies) {
      const from = ownerOf.get(dependency.from);
      const to = ownerOf.get(dependency.to);
      if (!from || !to || from === to) continue;
      const key = from + '\n' + to;
      counts.set(key, (counts.get(key) || 0) + 1);
    }
    return [...counts.entries()]
      .map(([key, count]) => {
        const [from, to] = key.split('\n');
        return { from, to, count };
      })
      .sort((a, b) => (a.from === b.from ? (a.to < b.to ? -1 : 1) : a.from < b.from ? -1 : 1));
  }

  function links(structure, ownerOf) {
    const imports = edges(structure.dependencies, ownerOf).map((link) => ({ ...link, kind: 'import' }));
    const implementations = edges(structure.implementations || [], ownerOf).map((link) => ({ ...link, kind: 'implements' }));
    return [...imports, ...implementations];
  }

  function initialExpanded(tree, limit) {
    const expanded = new Set();
    for (;;) {
      const groups = visible(tree, expanded).items.filter((i) => i.kind === 'group').sort((a, b) => b.count - a.count);
      const next = groups.find((g) => visible(tree, new Set([...expanded, g.id])).items.length <= limit);
      if (!next) return expanded;
      expanded.add(next.id);
    }
  }

  exports.buildTree = buildTree;
  exports.visible = visible;
  exports.edges = edges;
  exports.links = links;
  exports.initialExpanded = initialExpanded;
})(typeof module !== 'undefined' ? module.exports : (window.daemokView = {}));
