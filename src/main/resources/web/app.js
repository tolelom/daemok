(function () {
  const SVG = 'http://www.w3.org/2000/svg';
  const NODE_HEIGHT = 28;
  const NODE_PADDING = 14;
  const svg = document.getElementById('map');
  const viewport = document.getElementById('viewport');
  const view = { scale: 1, x: 0, y: 0 };
  const measure = document.createElement('canvas').getContext('2d');
  measure.font = '12px system-ui, sans-serif';

  function element(name, attributes) {
    const node = document.createElementNS(SVG, name);
    for (const [key, value] of Object.entries(attributes)) node.setAttribute(key, value);
    return node;
  }

  function label(pkg) {
    return pkg.dir === '.' ? pkg.name : pkg.dir;
  }

  function layout(structure) {
    const graph = new dagre.graphlib.Graph();
    graph.setGraph({ rankdir: 'TB', nodesep: 24, ranksep: 56, marginx: 24, marginy: 24 });
    graph.setDefaultEdgeLabel(() => ({}));
    for (const pkg of structure.packages) {
      const text = label(pkg);
      graph.setNode(pkg.importPath, { text, dir: pkg.dir, width: measure.measureText(text).width + NODE_PADDING * 2, height: NODE_HEIGHT });
    }
    for (const dependency of structure.dependencies) graph.setEdge(dependency.from, dependency.to);
    dagre.layout(graph);
    return graph;
  }

  function drawEdges(graph) {
    for (const edge of graph.edges()) {
      const points = graph.edge(edge).points.map((p) => p.x + ',' + p.y).join(' ');
      viewport.appendChild(element('polyline', { class: 'edge', points, 'marker-end': 'url(#arrow)' }));
    }
  }

  function drawNodes(graph) {
    for (const id of graph.nodes()) {
      const node = graph.node(id);
      const group = element('g', { class: 'node', transform: 'translate(' + (node.x - node.width / 2) + ',' + (node.y - node.height / 2) + ')' });
      group.appendChild(element('rect', { width: node.width, height: node.height, rx: 3 }));
      const text = element('text', { x: node.width / 2, y: node.height / 2 });
      text.textContent = node.text;
      group.appendChild(text);
      const title = element('title', {});
      title.textContent = id;
      group.appendChild(title);
      group.addEventListener('dblclick', () => window.daemokSend('select:' + node.dir));
      viewport.appendChild(group);
    }
  }

  function drawEmpty() {
    const text = element('text', { id: 'empty', x: svg.clientWidth / 2, y: svg.clientHeight / 2 });
    text.textContent = 'go.mod 아래에 Go 패키지가 없습니다';
    viewport.appendChild(text);
  }

  function fit(graph) {
    const size = graph.graph();
    const scale = Math.min(1, svg.clientWidth / size.width, svg.clientHeight / size.height);
    view.scale = scale;
    view.x = (svg.clientWidth - size.width * scale) / 2;
    view.y = Math.max(0, (svg.clientHeight - size.height * scale) / 2);
    apply();
  }

  function apply() {
    viewport.setAttribute('transform', 'translate(' + view.x + ',' + view.y + ') scale(' + view.scale + ')');
  }

  function render(structure) {
    document.getElementById('title').textContent = 'daemok · ' + structure.project;
    document.getElementById('counts').textContent = '패키지 ' + structure.packages.length + ' · import ' + structure.dependencies.length;
    viewport.replaceChildren();
    view.scale = 1; view.x = 0; view.y = 0; apply();
    if (structure.packages.length === 0) {
      drawEmpty();
      return;
    }
    const graph = layout(structure);
    drawEdges(graph);
    drawNodes(graph);
    fit(graph);
  }

  function enablePan() {
    let start = null;
    svg.addEventListener('mousedown', (event) => {
      start = { x: event.clientX - view.x, y: event.clientY - view.y };
      svg.classList.add('dragging');
    });
    window.addEventListener('mousemove', (event) => {
      if (!start) return;
      view.x = event.clientX - start.x;
      view.y = event.clientY - start.y;
      apply();
    });
    window.addEventListener('mouseup', () => {
      start = null;
      svg.classList.remove('dragging');
    });
  }

  function enableZoom() {
    svg.addEventListener('wheel', (event) => {
      event.preventDefault();
      const factor = event.deltaY < 0 ? 1.1 : 1 / 1.1;
      const scale = Math.min(4, Math.max(0.1, view.scale * factor));
      const box = svg.getBoundingClientRect();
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
