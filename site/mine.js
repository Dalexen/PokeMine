// A small top-down model of the poke-hole strategy. It follows the same steps as the mod: holes, ores, back, on.
(() => {
  const canvas = document.getElementById("mine");
  const ctx = canvas.getContext("2d");
  const spacing = document.getElementById("spacing"), depth = document.getElementById("depth");
  const out = { spacing: document.getElementById("spacing-out"), depth: document.getElementById("depth-out"), stat: document.getElementById("stat") };
  const still = matchMedia("(prefers-reduced-motion: reduce)");
  const ORES = [
    ["Coal", "#8b8f98", 5], ["Iron", "#e3b08f", 5], ["Copper", "#e07b4f", 4], ["Gold", "#f7d154", 3],
    ["Redstone", "#f0483e", 3], ["Lapis", "#4f7df0", 3], ["Diamond", "#5be0d0", 3], ["Emerald", "#3ddc84", 1],
  ];
  const ROWS = 23, MID = 11;
  let cell, cols, kind, shade, seen, found, miner, trail, dug, checked, steps, wait, visible = true;

  const at = (x, y) => y * cols + x;
  const inside = (x, y) => x >= 0 && y >= 0 && x < cols && y < ROWS;
  const around = (x, y) => [[x + 1, y], [x, y + 1], [x, y - 1], [x - 1, y]].filter(([a, b]) => inside(a, b));

  function reset() {
    const width = canvas.clientWidth, ratio = Math.min(2, devicePixelRatio || 1);
    cell = Math.max(9, Math.min(14, width / 80));
    cols = Math.floor(width / cell);
    cell = width / cols;
    canvas.width = Math.round(width * ratio);
    canvas.height = Math.round(cell * ROWS * ratio);
    canvas.style.height = cell * ROWS + "px";
    ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    const size = cols * ROWS;
    kind = new Int8Array(size).fill(-1); // -1 rock, -2 open, 0.. ore
    shade = Float32Array.from({ length: size }, Math.random);
    seen = new Uint8Array(size);
    found = ORES.map(() => 0);
    dug = checked = wait = 0;
    trail = [];
    const bag = ORES.flatMap(([, , weight], i) => Array(weight).fill(i));
    for (let n = Math.round(size / 95); n > 0; n--) {
      let x = 3 + Math.floor(Math.random() * (cols - 6)), y = Math.floor(Math.random() * ROWS);
      const ore = bag[Math.floor(Math.random() * bag.length)];
      for (let left = 2 + Math.floor(Math.random() * 5); left > 0; left--) {
        kind[at(x, y)] = ore;
        const next = around(x, y);
        [x, y] = next[Math.floor(Math.random() * next.length)];
      }
    }
    miner = [1, MID];
    open(0, MID); open(1, MID);
    steps = work();
    if (still.matches) { while (!steps.next().done); }
    draw();
  }

  function open(x, y) {
    const i = at(x, y), ore = kind[i];
    if (ore === -2) return;
    if (ore >= 0) found[ore]++;
    kind[i] = -2;
    dug++;
    for (const [a, b] of [[x, y], ...around(x, y)]) if (!seen[at(a, b)]) { seen[at(a, b)] = 1; checked++; }
  }

  // The way through open cells to the first one that fits.
  function path(fits) {
    const from = new Map([[at(...miner), null]]), queue = [miner];
    for (const here of queue) {
      if (fits(...here)) {
        const way = [];
        for (let p = here; p && p !== miner; p = from.get(at(...p))) way.unshift(p);
        return way;
      }
      for (const next of around(...here)) {
        if (kind[at(...next)] !== -2 || from.has(at(...next))) continue;
        from.set(at(...next), here);
        queue.push(next);
      }
    }
    return null;
  }

  function* walk(way) { for (const p of way) { miner = p; yield 1; } }

  function* ores(home) {
    let went = false;
    for (;;) {
      let target = null;
      const way = path((x, y) => {
        target = around(x, y).find(([a, b]) => kind[at(a, b)] >= 0 && Math.abs(a - home[0]) <= 9);
        return !!target;
      });
      if (!way) break;
      went = true;
      yield* walk(way);
      open(...target);
      yield 3;
    }
    if (went) yield* walk(path((x, y) => x === home[0] && y === home[1]) || []);
  }

  function* work() {
    for (let x = 1; x < cols - 1; x++) {
      const home = [x, MID];
      if ((x - 1) % +spacing.value === 0) {
        if ((x - 1) % 9 === 0) trail.push(x);
        for (const side of [-1, 1]) for (let d = 1; d <= +depth.value; d++) if (kind[at(x, MID + side * d)] !== -2) { open(x, MID + side * d); yield 2; }
      }
      yield* ores(home);
      open(x + 1, MID);
      yield 2;
      miner = [x + 1, MID];
      yield 1;
    }
  }

  function draw() {
    ctx.clearRect(0, 0, canvas.clientWidth, cell * ROWS);
    for (let y = 0; y < ROWS; y++) for (let x = 0; x < cols; x++) {
      const i = at(x, y), k = kind[i], s = shade[i];
      let color;
      if (k === -2) {
        const near = trail.some(t => Math.abs(t - x) + Math.abs(MID - y) < 7);
        color = near ? `hsl(34 ${22 + s * 6}% ${11 + s * 2}%)` : `hsl(220 10% ${7 + s * 1.5}%)`;
      } else color = seen[i] ? `hsl(220 6% ${34 + s * 7}%)` : `hsl(220 9% ${17 + s * 3.5}%)`;
      ctx.fillStyle = color;
      ctx.fillRect(x * cell, y * cell, cell + 0.5, cell + 0.5);
      if (k >= 0) {
        ctx.globalAlpha = seen[i] ? 1 : 0.16;
        ctx.fillStyle = ORES[k][1];
        const u = cell / 5;
        for (const [a, b, w, h] of [[1, 1, 1.4, 1], [2.8, 1.6, 1.2, 1.4], [0.9, 2.9, 1.5, 1.2], [3, 3.5, 1, 0.9]]) ctx.fillRect((x + 0) * cell + a * u, y * cell + b * u, w * u, h * u);
        ctx.globalAlpha = 1;
      }
    }
    ctx.fillStyle = "#ffc04d";
    for (const t of trail) ctx.fillRect(t * cell + cell * 0.35, MID * cell + cell * 0.35, cell * 0.3, cell * 0.3);
    const [mx, my] = miner;
    ctx.fillStyle = "#0b0c0e";
    ctx.fillRect(mx * cell - 1, my * cell - 1, cell + 2, cell + 2);
    ctx.fillStyle = "#4fd8c8";
    ctx.fillRect(mx * cell + 1, my * cell + 1, cell - 2, cell - 2);
    const total = found.reduce((a, b) => a + b, 0);
    out.stat.textContent = `${total} ores, ${(checked / Math.max(1, dug)).toFixed(1)} blocks checked for each one dug`;
  }

  let last = 0, budget = 0;
  function frame(now) {
    const passed = Math.min(100, now - last);
    last = now;
    if (visible && !still.matches) {
      budget += passed;
      let changed = false;
      while (budget > 0) {
        const step = steps.next();
        if (step.done) {
          wait += budget;
          budget = 0;
          if (wait > 3000) { reset(); changed = false; }
          break;
        }
        budget -= step.value * 24;
        changed = true;
      }
      if (changed) draw();
    }
    requestAnimationFrame(frame);
  }

  function labels() {
    out.spacing.textContent = `every ${spacing.value} blocks`;
    out.depth.textContent = `${depth.value} ${depth.value === "1" ? "block" : "blocks"} deep`;
  }
  for (const slider of [spacing, depth]) slider.addEventListener("input", () => { labels(); reset(); });
  let width = 0;
  new ResizeObserver(() => { if (canvas.clientWidth !== width) { width = canvas.clientWidth; reset(); } }).observe(canvas.parentElement);
  new IntersectionObserver(entries => { visible = entries[0].isIntersecting; }).observe(canvas);
  still.addEventListener("change", reset);
  labels();
  width = canvas.clientWidth;
  reset();
  requestAnimationFrame(frame);
})();
