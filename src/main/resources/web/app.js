(function () {
  const SVG = 'http://www.w3.org/2000/svg';
  const NODE_HEIGHT = 28;
  const NODE_PADDING = 14;
  const FRAME_LABEL = 20;
  const INITIAL_ITEMS = 12;
  const map = document.getElementById('map');
  const canvas = document.getElementById('canvas');
  const graphSvg = document.getElementById('graph');
  const viewport = document.getElementById('viewport');
  const empty = document.getElementById('empty');
  const view = { scale: 1, x: 0, y: 0 };
  const state = { structure: null, tree: null, expanded: new Set(), pinned: null };
  const measure = document.createElement('canvas').getContext('2d');
  measure.font = '12px system-ui, sans-serif';
  let frame = 0;

  function element(name, attributes) {
    const node = document.createElementNS(SVG, name);
    for (const [key, value] of Object.entries(attributes)) node.setAttribute(key, value);
    return node;
  }

  function itemText(item) {
    return item.kind === 'group' ? item.label + '  ' + item.count : item.label;
  }

  function layout(shown, links) {
    const graph = new dagre.graphlib.Graph({ compound: true, multigraph: true });
    graph.setGraph({ rankdir: 'TB', nodesep: 24, ranksep: 56, marginx: 24, marginy: 24 + FRAME_LABEL });
    graph.setDefaultEdgeLabel(() => ({}));
    for (const frameInfo of shown.frames) graph.setNode(frameInfo.id, { frame: frameInfo });
    for (const item of shown.items) {
      graph.setNode(item.id, { item, width: measure.measureText(itemText(item)).width + NODE_PADDING * 2, height: NODE_HEIGHT });
    }
    for (const node of [...shown.frames, ...shown.items]) {
      if (node.parent) graph.setParent(node.id, node.parent);
    }
    for (const link of links) graph.setEdge(link.from, link.to, { count: link.count, kind: link.kind }, link.kind);
    dagre.layout(graph);
    return graph;
  }

  function drawFrames(graph, shown) {
    for (const frameInfo of shown.frames) {
      const box = graph.node(frameInfo.id);
      const group = element('g', { class: 'frame', 'data-id': frameInfo.id });
      group.appendChild(element('rect', { x: box.x - box.width / 2, y: box.y - box.height / 2 - FRAME_LABEL, width: box.width, height: box.height + FRAME_LABEL, rx: 4 }));
      const label = element('text', { class: 'frame-label', x: box.x - box.width / 2 + 8, y: box.y - box.height / 2 - FRAME_LABEL / 2 });
      label.textContent = '▾ ' + frameInfo.label;
      label.addEventListener('click', (event) => {
        event.stopPropagation();
        collapse(frameInfo.id);
      });
      group.appendChild(label);
      viewport.appendChild(group);
    }
  }

  function drawEdges(graph) {
    for (const edge of graph.edges()) {
      const info = graph.edge(edge);
      const group = element('g', { class: 'edge ' + info.kind, 'data-from': edge.v, 'data-to': edge.w });
      group.appendChild(element('polyline', { points: info.points.map((p) => p.x + ',' + p.y).join(' '), 'marker-end': info.kind === 'implements' ? 'url(#hollow)' : 'url(#arrow)' }));
      if (info.count > 1) {
        const middle = info.points[Math.floor(info.points.length / 2)];
        const text = element('text', { class: 'edge-count', x: middle.x + 4, y: middle.y });
        text.textContent = info.count;
        group.appendChild(text);
      }
      viewport.appendChild(group);
    }
  }

  function drawItems(graph, shown) {
    for (const item of shown.items) {
      const node = graph.node(item.id);
      const group = element('g', { class: 'node ' + item.kind, 'data-id': item.id, transform: 'translate(' + (node.x - node.width / 2) + ',' + (node.y - node.height / 2) + ')' });
      group.appendChild(element('rect', { width: node.width, height: node.height, rx: 3 }));
      const text = element('text', { x: node.width / 2, y: node.height / 2 });
      text.textContent = itemText(item);
      group.appendChild(text);
      const title = element('title', {});
      title.textContent = item.kind === 'group' ? item.id + ' (패키지 ' + item.count + ')' : item.importPath;
      group.appendChild(title);
      group.addEventListener('mouseenter', () => focus(item.id));
      group.addEventListener('mouseleave', () => focus(state.pinned));
      group.addEventListener('mousedown', (event) => event.stopPropagation());
      group.addEventListener('click', (event) => {
        event.stopPropagation();
        if (item.kind === 'group') expand(item.id);
        else pin(item.id);
      });
      if (item.kind === 'package') group.addEventListener('dblclick', () => window.daemokSend('select:' + item.dir));
      viewport.appendChild(group);
    }
  }

  function focus(id) {
    const related = new Set(id ? [id] : []);
    for (const edge of viewport.querySelectorAll('.edge')) {
      const hit = id && (edge.dataset.from === id || edge.dataset.to === id);
      edge.classList.toggle('focus', !!hit);
      edge.classList.toggle('dim', !!id && !hit);
      if (hit) {
        related.add(edge.dataset.from);
        related.add(edge.dataset.to);
      }
    }
    for (const node of viewport.querySelectorAll('.node')) node.classList.toggle('dim', !!id && !related.has(node.dataset.id));
  }

  function pin(id) {
    state.pinned = state.pinned === id ? null : id;
    focus(state.pinned);
  }

  function expand(id) {
    state.expanded.add(id);
    draw();
  }

  function collapse(id) {
    for (const path of [...state.expanded]) {
      if (path === id || path.startsWith(id + '/')) state.expanded.delete(path);
    }
    draw();
  }

  function fit(graph) {
    const size = graph.graph();
    graphSvg.setAttribute('width', size.width);
    graphSvg.setAttribute('height', size.height);
    const scale = Math.min(1, map.clientWidth / size.width, map.clientHeight / size.height);
    view.scale = scale;
    view.x = (map.clientWidth - size.width * scale) / 2;
    view.y = Math.max(0, (map.clientHeight - size.height * scale) / 2);
    apply();
  }

  function apply() {
    if (frame) return;
    frame = requestAnimationFrame(() => {
      frame = 0;
      canvas.style.transform = 'translate(' + view.x + 'px,' + view.y + 'px) scale(' + view.scale + ')';
    });
  }

  function draw() {
    viewport.replaceChildren();
    state.pinned = null;
    const shown = daemokView.visible(state.tree, state.expanded);
    const links = daemokView.links(state.structure, shown.ownerOf);
    const graph = layout(shown, links);
    drawFrames(graph, shown);
    drawEdges(graph);
    drawItems(graph, shown);
    fit(graph);
  }

  function render(structure) {
    state.structure = structure;
    document.getElementById('title').textContent = 'daemok · ' + structure.project;
    const implementations = structure.implementations || [];
    document.getElementById('counts').textContent = '패키지 ' + structure.packages.length + ' · import ' + structure.dependencies.length +
      (structure.indexing ? ' · 인덱싱 중이라 구현 관계는 빠짐' : ' · 구현 ' + implementations.length);
    viewport.replaceChildren();
    empty.style.display = structure.packages.length === 0 ? 'flex' : 'none';
    if (structure.packages.length === 0) return;
    state.tree = daemokView.buildTree(structure.packages);
    state.expanded = daemokView.initialExpanded(state.tree, INITIAL_ITEMS);
    draw();
  }

  function enablePan() {
    let start = null;
    map.addEventListener('mousedown', (event) => {
      start = { x: event.clientX - view.x, y: event.clientY - view.y };
      map.classList.add('dragging');
    });
    window.addEventListener('mousemove', (event) => {
      if (!start) return;
      view.x = event.clientX - start.x;
      view.y = event.clientY - start.y;
      apply();
    });
    window.addEventListener('mouseup', () => {
      start = null;
      map.classList.remove('dragging');
    });
    map.addEventListener('click', () => pin(null));
  }

  function enableZoom() {
    map.addEventListener('wheel', (event) => {
      event.preventDefault();
      const factor = event.deltaY < 0 ? 1.1 : 1 / 1.1;
      const scale = Math.min(4, Math.max(0.1, view.scale * factor));
      const box = map.getBoundingClientRect();
      const cx = event.clientX - box.left;
      const cy = event.clientY - box.top;
      view.x = cx - (cx - view.x) * (scale / view.scale);
      view.y = cy - (cy - view.y) * (scale / view.scale);
      view.scale = scale;
      apply();
    }, { passive: false });
  }

  function enableRefresh() {
    document.getElementById('refresh').addEventListener('click', () => {
      document.getElementById('counts').textContent = '읽는 중';
      window.daemokSend('refresh').then((json) => render(JSON.parse(json)));
    });
  }

  enablePan();
  enableZoom();
  enableRefresh();
  window.daemok = { render };
})();
