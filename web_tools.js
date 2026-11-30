// ============================================================================
// WEB_TOOLS.JS — ЗВЕНЬЯ (K1, K2), ПАРАМЕТР m, ПОШАГОВЫЕ РЕШЕНИЯ И ТРЕНАЖЁР
// ============================================================================
(function initWebToolsModule() {
  // --- ПОЛИНОМЫ И ПАРАМЕТРИЧЕСКИЙ ПАРСЕР 'm' ---
  const pTrim = (p) => { const i = p.findIndex(x => Math.abs(x) > 1e-10); return i === -1 ? [0] : p.slice(i); };
  const pMul = (a, b) => { const r = new Array(a.length + b.length - 1).fill(0); for (let i = 0; i < a.length; i++) for (let j = 0; j < b.length; j++) r[i + j] += a[i] * b[j]; return pTrim(r); };
  const pAdd = (a, b) => { const L = Math.max(a.length, b.length), r = new Array(L).fill(0); a.forEach((v, i) => r[L - a.length + i] += v); b.forEach((v, i) => r[L - b.length + i] += v); return pTrim(r); };
  const pSub = (a, b) => { const L = Math.max(a.length, b.length), r = new Array(L).fill(0); a.forEach((v, i) => r[L - a.length + i] += v); b.forEach((v, i) => r[L - b.length + i] -= v); return pTrim(r); };
  const parseLine = (raw) => { const pts = String(raw || "").replace(/[−–]/g, "-").split(/[,;\s]+/).filter(Boolean); return pts.length ? pts.map(parseSmartCell) : [0]; };

  function evalParamExpr(raw, mVal) {
    let s = String(raw || "").trim().replace(/[−–]/g, "-").replace(/,/g, ".").replace(/\s+/g, "").replace(/k/gi, "m");
    if (!s) return 0;
    s = s.replace(/(\d)(?=[mM(])/g, "$1*").replace(/([mM)])(?=[mM(0-9])/g, "$1*");
    let pos = 0;
    const peek = () => s[pos], eat = () => s[pos++];
    function parseE() {
      function parseF() {
        if (peek() === "+") { eat(); return parseF(); }
        if (peek() === "-") { eat(); return -parseF(); }
        let base = 0;
        if (peek() === "(") { eat(); base = parseE(); if (peek() === ")") eat(); }
        else if (peek() === "m" || peek() === "M") { eat(); base = mVal; }
        else { let st = pos; while (peek() && /[\d.]/.test(peek())) eat(); base = st === pos ? 0 : Number(s.slice(st, pos)); }
        while (peek() === "^") { eat(); base = Math.pow(base, parseF()); }
        return base;
      }
      function parseT() {
        let r = parseF();
        while (peek() === "*" || peek() === "/") { const op = eat(), rhs = parseF(); r = op === "*" ? r * rhs : (Math.abs(rhs) > 1e-15 ? r / rhs : NaN); }
        return r;
      }
      let v = parseT();
      while (peek() === "+" || peek() === "-") { const op = eat(), rhs = parseT(); v = op === "+" ? v + rhs : v - rhs; }
      return v;
    }
    try { return parseE(); } catch (_) { return NaN; }
  }

  function hurwitzCheck(coeffsRaw) {
    const cRaw = pTrim(coeffsRaw), n = cRaw.length - 1;
    if (n <= 0 || cRaw.some(v => !Number.isFinite(v)) || Math.abs(cRaw[0]) < 1e-10) return { stable: false, deltas: [] };
    const c = cRaw.map(v => v / cRaw[0]);
    const H = Array.from({ length: n }, (_, i) => Array.from({ length: n }, (_, j) => { const idx = 2 * j - i + 1; return idx >= 0 && idx <= n ? c[idx] : 0; }));
    const deltas = Array.from({ length: n }, (_, k) => {
      const sz = k + 1, sub = Array.from({ length: sz }, (_, r) => H[r].slice(0, sz));
      return math.determinant(sub);
    });
    const stable = c.every(v => v > 1e-8) && deltas.every(d => Number.isFinite(d) && d > 1e-8);
    return { stable, deltas };
  }

  // ==========================================================================
  // 1. СТРУКТУРНЫЕ СХЕМЫ (K1, K2) И ПАРАМЕТР m
  // ==========================================================================
  const bpSt = {
    tab: 0,
    n1: "1", d1: "1, 2, 1", n2: "1", d2: "1", conn: 2,
    polyExpr: "1, 3, m, 2", mMin: -10, mMax: 10, curM: 2
  };
  window._bpSt = bpSt;

  window.openWebBlocksParamModal = function() { renderBlocksParamModal(); };
  window._bpAct = function(fn) { fn(); renderBlocksParamModal(); };

  function renderBlocksParamModal() {
    let body = `
      <div class="quick-row" style="margin-top:0;margin-bottom:10px;">
        <button class="q-chip ${bpSt.tab===0?'q-cyan':''}" onclick="window._bpAct(()=>window._bpSt.tab=0)">🔗 Звенья K₁, K₂</button>
        <button class="q-chip ${bpSt.tab===1?'q-emerald':''}" onclick="window._bpAct(()=>window._bpSt.tab=1)">🎚️ Параметр m</button>
      </div>`;

    if (bpSt.tab === 0) {
      body += `
        <div style="font-size:11px;color:var(--text-dim);margin-bottom:6px;">Коэффициенты полиномов от старшей степени к младшей (через запятую или пробел):</div>
        <div class="dim-row">
          <div style="flex:1;"><div style="font-size:11px;color:var(--emerald);font-weight:700;">Числитель K₁(s):</div>
            <input class="pole-input" style="width:100%;border-color:var(--emerald);" value="${bpSt.n1}" oninput="window._bpSt.n1=this.value;window._updateBlocksLive()"/></div>
          <div style="flex:1;"><div style="font-size:11px;color:var(--cyan);font-weight:700;">Знаменатель K₁(s):</div>
            <input class="pole-input" style="width:100%;border-color:var(--cyan);" value="${bpSt.d1}" oninput="window._bpSt.d1=this.value;window._updateBlocksLive()"/></div>
        </div>
        <div class="dim-row">
          <div style="flex:1;"><div style="font-size:11px;color:var(--purple);font-weight:700;">Числитель K₂(s):</div>
            <input class="pole-input" style="width:100%;border-color:var(--purple);" value="${bpSt.n2}" oninput="window._bpSt.n2=this.value;window._updateBlocksLive()"/></div>
          <div style="flex:1;"><div style="font-size:11px;color:var(--amber);font-weight:700;">Знаменатель K₂(s):</div>
            <input class="pole-input" style="width:100%;border-color:var(--amber);" value="${bpSt.d2}" oninput="window._bpSt.d2=this.value;window._updateBlocksLive()"/></div>
        </div>
        <div class="quick-row" style="margin-bottom:10px;">
          <button class="q-chip ${bpSt.conn===0?'q-cyan':''}" onclick="window._bpAct(()=>window._bpSt.conn=0)">K₁·K₂</button>
          <button class="q-chip ${bpSt.conn===1?'q-cyan':''}" onclick="window._bpAct(()=>window._bpSt.conn=1)">K₁+K₂</button>
          <button class="q-chip ${bpSt.conn===2?'q-emerald':''}" onclick="window._bpAct(()=>window._bpSt.conn=2)">↺ ОС (−)</button>
          <button class="q-chip ${bpSt.conn===3?'q-purple':''}" onclick="window._bpAct(()=>window._bpSt.conn=3)">↺ ОС (+)</button>
        </div>
        <div id="webBlocksResultBox"></div>`;
    } else {
      body += `
        <div style="font-size:11px;color:var(--text-dim);margin-bottom:4px;">Характеристический многочлен D(s, m) — коэффициенты от sⁿ до s⁰ (используйте m):</div>
        <input class="pole-input" style="width:100%;border-color:var(--emerald);margin-bottom:8px;font-family:monospace;" value="${bpSt.polyExpr}" oninput="window._bpSt.polyExpr=this.value;window._updateParamFull()"/>
        <div class="quick-row" style="margin-bottom:8px;">
          <button class="q-chip ${bpSt.mMin===-10&&bpSt.mMax===10?'q-cyan':''}" onclick="window._bpAct(()=>{window._bpSt.mMin=-10;window._bpSt.mMax=10;window._bpSt.curM=Math.max(-10,Math.min(10,window._bpSt.curM));})">[-10; 10]</button>
          <button class="q-chip ${bpSt.mMin===-20&&bpSt.mMax===20?'q-cyan':''}" onclick="window._bpAct(()=>{window._bpSt.mMin=-20;window._bpSt.mMax=20;window._bpSt.curM=Math.max(-20,Math.min(20,window._bpSt.curM));})">[-20; 20]</button>
          <button class="q-chip ${bpSt.mMin===0&&bpSt.mMax===20?'q-cyan':''}" onclick="window._bpAct(()=>{window._bpSt.mMin=0;window._bpSt.mMax=20;window._bpSt.curM=Math.max(0,Math.min(20,window._bpSt.curM));})">[0; 20]</button>
          <button class="q-chip ${bpSt.mMin===-50&&bpSt.mMax===50?'q-cyan':''}" onclick="window._bpAct(()=>{window._bpSt.mMin=-50;window._bpSt.mMax=50;window._bpSt.curM=Math.max(-50,Math.min(50,window._bpSt.curM));})">[-50; 50]</button>
        </div>
        <div id="webParamZoneBanner"></div>
        <div style="display:flex;justify-content:space-between;align-items:center;margin:6px 0 4px;">
          <span id="webParamMLabel" style="color:var(--amber);font-weight:800;font-family:monospace;font-size:13.5px;"></span>
          <span id="webParamStatusBadge" style="font-weight:800;font-size:12px;"></span>
        </div>
        <canvas id="webParamStripCanvas" style="width:100%;height:14px;border-radius:7px;display:block;border:1px solid var(--border-col);"></canvas>
        <input id="webParamSlider" type="range" step="0.05" min="${bpSt.mMin}" max="${bpSt.mMax}" value="${bpSt.curM}" style="width:100%;margin:6px 0 8px;" oninput="window._bpSt.curM=+this.value;window._updateParamLive()"/>
        <div class="plot-canvas-wrap"><canvas id="webParamRootsCanvas"></canvas></div>
        <div id="webParamDetailsBox" style="margin-top:8px;"></div>`;
    }

    openWideModal("Структурные схемы и параметр m", body, `<button class="small-btn" onclick="closeModal()">Закрыть</button>`);
    if (bpSt.tab === 0) window._updateBlocksLive(); else window._updateParamFull();
  }

  window._updateBlocksLive = function() {
    const box = document.getElementById("webBlocksResultBox"); if (!box) return;
    const n1 = pTrim(parseLine(bpSt.n1)), d1 = pTrim(parseLine(bpSt.d1)), n2 = pTrim(parseLine(bpSt.n2)), d2 = pTrim(parseLine(bpSt.d2));
    const openN = pMul(n1, n2), openD = pMul(d1, d2);
    let title = "", resN = openN, resD = openD;
    if (bpSt.conn === 0) { title = "Последовательное W(s) = K₁·K₂"; }
    else if (bpSt.conn === 1) { title = "Параллельное W(s) = K₁ + K₂"; resN = pAdd(pMul(n1, d2), pMul(n2, d1)); }
    else if (bpSt.conn === 2) { title = "Замкнутая с ОС (−): Φ(s) = K₁ / (1 + K₁K₂)"; resN = pMul(n1, d2); resD = pAdd(openD, openN); }
    else { title = "Замкнутая с ОС (+): Φ(s) = K₁ / (1 − K₁K₂)"; resN = pMul(n1, d2); resD = pSub(openD, openN); }

    window._lastBlockOpen = [openN, openD]; window._lastBlockRes = [resN, resD];
    const { stable, deltas } = hurwitzCheck(resD), poles = window.webPolyRoots(resD);
    const fracCard = (hdr, num, den, col) => `
      <div style="background:#0A1120;border:1px solid ${col};border-radius:10px;padding:10px;text-align:center;margin-bottom:8px;">
        <div style="color:${col};font-size:11.5px;font-weight:700;margin-bottom:4px;">${hdr}</div>
        <div style="color:var(--emerald);font-family:monospace;font-weight:800;font-size:13.5px;">${formatPolyS(num)}</div>
        <div style="width:82%;height:1.4px;background:${col};margin:4px auto;"></div>
        <div style="color:var(--cyan);font-family:monospace;font-weight:800;font-size:13.5px;">${formatPolyS(den)}</div>
      </div>`;

    const vCol = stable ? "var(--emerald)" : "#F87171";
    box.innerHTML =
      (bpSt.conn >= 2 ? fracCard("Разомкнутая цепь W_раз(s) = K₁(s)·K₂(s):", openN, openD, "var(--purple)") : "") +
      fracCard(title, resN, resD, "var(--cyan)") +
      `<div style="background:${stable?'rgba(16,185,129,0.13)':'rgba(248,113,113,0.13)'};border:1px solid ${vCol};border-radius:10px;padding:9px;margin-bottom:8px;font-size:12px;">
        <div style="color:${vCol};font-weight:800;">${stable ? "✅ Итоговая система АСИМПТОТИЧЕСКИ УСТОЙЧИВА" : "❌ Итоговая система НЕУСТОЙЧИВА"}</div>
        ${deltas.length ? `<div style="font-family:monospace;font-size:11.5px;margin-top:3px;">Гурвиц: ${deltas.map((d, i) => prettifyWebMath(`Δ_${i+1}=${formatNumber(d)}`)).join(", ")}</div>` : ""}
        ${poles.length ? `<div style="font-family:monospace;font-size:11.5px;margin-top:2px;">Полюса: ${poles.join(", ")}</div>` : ""}
      </div>
      <div class="quick-row">
        ${bpSt.conn >= 2 ? `<button class="q-chip q-purple" style="height:38px;" onclick="window._loadBlockToMain(true)">➔ W_раз в (A,B,C)</button>` : ""}
        <button class="q-chip q-cyan" style="height:38px;" onclick="window._loadBlockToMain(false)">➔ Итог в (A,B,C)</button>
      </div>`;
  };

  window._loadBlockToMain = function(useOpen) {
    try {
      const [num, den] = useOpen ? window._lastBlockOpen : window._lastBlockRes;
      const ss = window.webTfToSs(num, den);
      closeModal();
      window.webLoadSystemToMain(ss.aCtrl, ss.bCtrl, ss.cCtrl, `Загружено ${useOpen ? "W_раз(s)" : "Φ(s)"} (n=${ss.n})`);
    } catch (e) { showToast(e.message || "Ошибка преобразования"); }
  };

  let cachedParamScan = { mask: [], intervals: [], tokens: [] };
  window._updateParamFull = function() {
    const tokens = bpSt.polyExpr.split(",").map(s => s.trim()).filter(Boolean);
    const evalAt = (m) => tokens.map(t => evalParamExpr(t, m));
    const check = (m) => hurwitzCheck(evalAt(m)).stable;
    const S = 320, mask = new Array(S), grid = Array.from({ length: S }, (_, i) => bpSt.mMin + (bpSt.mMax - bpSt.mMin) * i / (S - 1));
    for (let i = 0; i < S; i++) mask[i] = check(grid[i]);
    const refine = (a0, b0, aSt) => { let lo = a0, hi = b0; for (let k = 0; k < 14; k++) { const mid = (lo + hi) / 2; if (check(mid) === aSt) lo = mid; else hi = mid; } return (lo + hi) / 2; };
    const intervals = []; let inZ = false, sM = bpSt.mMin;
    for (let i = 0; i < S; i++) {
      if (mask[i] && !inZ) { sM = i === 0 ? bpSt.mMin : refine(grid[i - 1], grid[i], false); inZ = true; }
      else if (!mask[i] && inZ) { intervals.push([sM, refine(grid[i - 1], grid[i], true)]); inZ = false; }
    }
    if (inZ) intervals.push([sM, bpSt.mMax]);
    cachedParamScan = { mask, intervals, tokens };

    const ban = document.getElementById("webParamZoneBanner");
    if (ban) {
      const ok = intervals.length > 0, col = ok ? "var(--emerald)" : "#F87171";
      const txt = ok ? "m ∈ " + intervals.map(([a, b]) => `${Math.abs(a - bpSt.mMin) < 1e-2 ? "[" : "("}${formatNumber(a)} ; ${formatNumber(b)}${Math.abs(b - bpSt.mMax) < 1e-2 ? "]" : ")"}`).join("  ∪  ") : "";
      ban.innerHTML = `<div style="background:${ok?'rgba(16,185,129,0.14)':'rgba(248,113,113,0.14)'};border:1px solid ${col};border-radius:10px;padding:8px 10px;">
        <div style="color:${col};font-weight:800;font-size:12px;">${ok ? "✅ Область устойчивости по m:" : `❌ На [${bpSt.mMin}; ${bpSt.mMax}] область устойчивости не найдена`}</div>
        ${ok ? `<div style="font-family:monospace;font-weight:800;font-size:13.5px;margin-top:2px;">${txt}</div>` : ""}</div>`;
    }
    window._updateParamLive();
  };

  window._updateParamLive = function() {
    const { mask, tokens } = cachedParamScan;
    const coeffs = tokens.map(t => evalParamExpr(t, bpSt.curM));
    const { stable, deltas } = hurwitzCheck(coeffs);
    const roots = window.webPolyRoots(coeffs);
    window._lastParamCoeffs = coeffs;

    const lbl = document.getElementById("webParamMLabel"), stB = document.getElementById("webParamStatusBadge");
    if (lbl) lbl.textContent = `m = ${formatNumber(bpSt.curM)}`;
    if (stB) { stB.textContent = stable ? "🟩 УСТОЙЧИВА" : "🟥 НЕУСТОЙЧИВА"; stB.style.color = stable ? "var(--emerald)" : "#F87171"; }

    const strip = document.getElementById("webParamStripCanvas");
    if (strip && mask.length) {
      const w = Math.max(240, strip.clientWidth || 400); strip.width = w; strip.height = 14;
      const ctx = strip.getContext("2d"), segW = w / mask.length;
      for (let i = 0; i < mask.length; i++) { ctx.fillStyle = mask[i] ? "#10B981" : "rgba(239,68,68,0.65)"; ctx.fillRect(i * segW, 0, segW + 1, 14); }
      const mx = ((bpSt.curM - bpSt.mMin) / (bpSt.mMax - bpSt.mMin)) * w;
      ctx.fillStyle = "#fff"; ctx.fillRect(mx - 2, 0, 4, 14);
    }

    const rCan = document.getElementById("webParamRootsCanvas");
    if (rCan) {
      const light = document.body.classList.contains("light-theme"), dpr = Math.min(window.devicePixelRatio || 1, 2);
      const W = Math.max(260, rCan.parentElement.clientWidth - 10), H = 210;
      rCan.style.width = W + "px"; rCan.style.height = H + "px"; rCan.width = W * dpr; rCan.height = H * dpr;
      const ctx = rCan.getContext("2d"); ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      const cx = W / 2, cy = H / 2, rMax = Math.max(4, ...roots.map(r => Math.max(Math.abs(r.re), Math.abs(r.im)))) * 1.35;
      const sc = Math.min(W, H) * 0.43 / rMax, px = (re) => cx + re * sc, py = (im) => cy - im * sc;
      ctx.fillStyle = light ? "#F8FAFC" : "#0A1120"; ctx.fillRect(0, 0, W, H);
      ctx.fillStyle = "rgba(16,185,129,0.09)"; ctx.fillRect(0, 0, cx, H);
      ctx.strokeStyle = light ? "#475569" : "#7B8FA8"; ctx.lineWidth = 1.6;
      ctx.beginPath(); ctx.moveTo(0, cy); ctx.lineTo(W, cy); ctx.moveTo(cx, 0); ctx.lineTo(cx, H); ctx.stroke();
      roots.forEach(r => {
        const x = px(r.re), y = py(r.im), col = r.re < -1e-6 ? "#10B981" : "#EF4444", d = 6.5;
        ctx.fillStyle = col + "33"; ctx.beginPath(); ctx.arc(x, y, 11, 0, Math.PI * 2); ctx.fill();
        ctx.strokeStyle = col; ctx.lineWidth = 3; ctx.beginPath(); ctx.moveTo(x - d, y - d); ctx.lineTo(x + d, y + d); ctx.moveTo(x - d, y + d); ctx.lineTo(x + d, y - d); ctx.stroke();
      });
    }

    const detBox = document.getElementById("webParamDetailsBox");
    if (detBox) {
      detBox.innerHTML = `<div class="plot-info-bar" style="white-space:normal;line-height:1.5;font-weight:500;">
        <b style="color:var(--cyan);">D(s) = ${formatPolyS(coeffs)}</b><br>
        Гурвиц: <span style="color:${stable?'var(--emerald)':'#F87171'};">${deltas.map((d, i) => prettifyWebMath(`Δ_${i+1}=${formatNumber(d)}`)).join(" • ")}</span><br>
        Корни λ: ${roots.join(", ")}</div>
        <button class="q-chip q-emerald" style="width:100%;height:38px;" onclick="window._loadParamToMain()">➔ Загрузить систему при m = ${formatNumber(bpSt.curM)} в (A, B, C)</button>`;
    }
  };

  window._loadParamToMain = function() {
    try {
      const ss = window.webTfToSs([1], window._lastParamCoeffs);
      closeModal();
      window.webLoadSystemToMain(ss.aCtrl, ss.bCtrl, ss.cCtrl, `Загружено при m = ${formatNumber(bpSt.curM)}`);
    } catch (e) { showToast(e.message || "Ошибка загрузки"); }
  };

  // ==========================================================================
  // 2. ПОШАГОВЫЕ РЕШЕНИЯ (det, A⁻¹, ГРАМ–ШМИДТ)
  // ==========================================================================
  function stepDet(mat, name) {
    const n = mat.length; if (n !== mat[0].length) throw new Error("Нужна квадратная матрица!");
    const a = mat.map(r => [...r]), lines = [`ПОШАГОВОЕ ВЫЧИСЛЕНИЕ det(${name}) МЕТОДОМ ГАУССА:`, `Исходная матрица ${name}:\n${formatMatrixAligned(a, true)}`, "════════════════════════════════"];
    let sign = 1, step = 1;
    for (let k = 0; k < n; k++) {
      let pr = k; for (let i = k + 1; i < n; i++) if (Math.abs(a[i][k]) > Math.abs(a[pr][k])) pr = i;
      if (Math.abs(a[pr][k]) < 1e-10) { lines.push(`Шаг ${step}: Столбец ${k + 1} вырожден ➔ det(${name}) = 0`); return lines.join("\n"); }
      if (pr !== k) { [a[k], a[pr]] = [a[pr], a[k]]; sign = -sign; lines.push(`Шаг ${step++}: R_${k+1} ⇄ R_${pr+1} (знак det: ${sign>0?'+':'−'}):\n${formatMatrixAligned(a, true)}`); }
      const ops = [];
      for (let i = k + 1; i < n; i++) {
        const f = a[i][k] / a[k][k];
        if (Math.abs(f) > 1e-10) { ops.push(`• R_${i+1} ← R_${i+1} − (${formatSymbolic(f)})·R_${k+1}`); a[i][k] = 0; for (let j = k + 1; j < n; j++) a[i][j] -= f * a[k][j]; }
      }
      if (ops.length) lines.push(`Шаг ${step++}: Зануляем столбец ${k + 1} под диагональю:\n${ops.join("\n")}\n${formatMatrixAligned(a, true)}`);
    }
    let det = sign; const ds = a.map((r, i) => { det *= r[i]; return formatSymbolic(r[i]); }).join(" · ");
    lines.push("════════════════════════════════", `det(${name}) = ${sign < 0 ? "(−1) · " : ""}${ds} = ${formatSymbolic(det)}`, `✅ Итог: det(${name}) = ${formatNumber(det)}`);
    return lines.join("\n");
  }

  function stepInv(mat, name) {
    const n = mat.length; if (n !== mat[0].length) throw new Error("Нужна квадратная матрица!");
    const aug = mat.map((r, i) => [...r, ...Array.from({ length: n }, (_, j) => (i === j ? 1 : 0))]);
    const lines = [`ПОШАГОВОЕ НАХОЖДЕНИЕ ${name}⁻¹ ([ ${name} | I ] ➔ [ I | ${name}⁻¹ ]):`, formatMatrixAligned(aug, true), "════════════════════════════════"];
    let step = 1;
    for (let col = 0; col < n; col++) {
      let pr = col; for (let r = col + 1; r < n; r++) if (Math.abs(aug[r][col]) > Math.abs(aug[pr][col])) pr = r;
      if (Math.abs(aug[pr][col]) < 1e-10) { lines.push("❌ Матрица вырождена (det = 0)!"); return [lines.join("\n"), null]; }
      if (pr !== col) { [aug[col], aug[pr]] = [aug[pr], aug[col]]; lines.push(`Шаг ${step++}: R_${col+1} ⇄ R_${pr+1}:\n${formatMatrixAligned(aug, true)}`); }
      const pv = aug[col][col];
      if (Math.abs(pv - 1) > 1e-9) { for (let j = 0; j < 2 * n; j++) aug[col][j] /= pv; lines.push(`Шаг ${step++}: R_${col+1} ← R_${col+1} / (${formatSymbolic(pv)}):\n${formatMatrixAligned(aug, true)}`); }
      const ops = [];
      for (let r = 0; r < n; r++) {
        if (r === col) continue; const f = aug[r][col];
        if (Math.abs(f) > 1e-10) { ops.push(`• R_${r+1} ← R_${r+1} − (${formatSymbolic(f)})·R_${col+1}`); for (let j = 0; j < 2 * n; j++) aug[r][j] -= f * aug[col][j]; aug[r][col] = 0; }
      }
      if (ops.length) lines.push(`Шаг ${step++}: Зануляем столбец ${col + 1}:\n${ops.join("\n")}\n${formatMatrixAligned(aug, true)}`);
    }
    const inv = aug.map(r => r.slice(n).map(v => Math.abs(v) < 1e-10 ? 0 : v));
    lines.push("════════════════════════════════", `✅ Правая половина — обратная матрица ${name}⁻¹:\n${formatMatrixAligned(inv, true)}`);
    return [lines.join("\n"), inv];
  }

  function stepGramSchmidt(mat, name) {
    const rows = mat.length, cols = mat[0].length, uL = [], eL = [];
    const dot = (x, y) => x.reduce((s, v, i) => s + v * y[i], 0);
    const lines = [`ПОШАГОВАЯ ОРТОГОНАЛИЗАЦИЯ ГРАМА–ШМИДТА (${name}):`, formatMatrixAligned(mat, true), "════════════════════════════════"];
    for (let k = 0; k < cols; k++) {
      const ak = mat.map(r => r[k]), uk = [...ak], parts = [`a_${k+1}`];
      uL.forEach((uj, j) => {
        const pr = dot(ak, uj) / dot(uj, uj);
        if (Math.abs(pr) > 1e-10) { parts.push(`− (${formatSymbolic(pr)})·u_${j+1}`); for (let r = 0; r < rows; r++) uk[r] -= pr * uj[r]; }
      });
      const nm = Math.sqrt(dot(uk, uk));
      lines.push(`Шаг ${k + 1}: u_${k+1} = ${parts.join(" ")}`, `• u_${k+1} = [ ${uk.map(v => formatSymbolic(v)).join(", ")} ]ᵀ`);
      if (nm > 1e-9) { const ek = uk.map(v => v / nm); uL.push(uk); eL.push(ek); lines.push(`• ‖u_${k+1}‖ = ${formatNumber(nm)}`, `• e_${k+1} = [ ${ek.map(v => formatNumber(v)).join(", ")} ]ᵀ\n`); }
      else lines.push("⚠️ Линейно зависимый вектор (u = 0) — пропускаем.\n");
    }
    const qMat = eL.length ? Array.from({ length: rows }, (_, r) => eL.map(e => e[r])) : Array.from({ length: rows }, () => [0]);
    lines.push("════════════════════════════════", `✅ Ортонормированная матрица Q (QᵀQ = I):\n${formatMatrixAligned(qMat, false)}`);
    return [lines.join("\n"), qMat];
  }

  window.openWebStepByStepModal = function() {
    const nm = ["A", "B", "C"][state.selTab];
    openModal(`Пошаговое решение (${nm})`, `
      <div style="display:flex;flex-direction:column;gap:9px;">
        <button class="op-btn" style="flex:none;height:46px;" onclick="window._runWebStep(0)">📐 Определитель det(${nm}) по Гауссу</button>
        <button class="op-btn purple" style="flex:none;height:46px;" onclick="window._runWebStep(1)">🔄 Обратная ${nm}⁻¹ ([ ${nm} | I ] ➔ [ I | ${nm}⁻¹ ])</button>
        <button class="op-btn" style="flex:none;height:46px;border-color:var(--emerald);color:var(--emerald);" onclick="window._runWebStep(2)">📏 Ортогонализация Грама–Шмидта (Q)</button>
      </div>`, `<button class="small-btn" onclick="closeModal()">Отмена</button>`);
  };

  window._runWebStep = function(mode) {
    closeModal();
    const nm = ["A", "B", "C"][state.selTab], m = getParsedMatrix();
    try {
      if (mode === 0) showTextResult(`Пошаговый det(${nm})`, stepDet(m, nm));
      else if (mode === 1) { const [rep, inv] = stepInv(m, nm); showTextResult(`Пошаговая ${nm}⁻¹`, rep, inv); }
      else { const [rep, q] = stepGramSchmidt(m, nm); showTextResult(`Грам–Шмидт (${nm})`, rep, q); }
    } catch (e) { showTextResult("Ошибка", e.message, null, null, true); }
  };

  // ==========================================================================
  // 3. ТРЕНАЖЁР К ЭКЗАМЕНУ
  // ==========================================================================
  const trSt = { topic: 0, prob: null, fb: null, showSol: false, total: 0, ok: 0, streak: 0 };
  const ri = (a, b) => Math.floor(Math.random() * (b - a + 1)) + a;

  function genTrainerProb(t) {
    if (t === 0) {
      const n = Math.random() < 0.5 ? 2 : 3, m = Array.from({ length: n }, () => Array.from({ length: n }, () => ri(-4, 4)));
      const d = Math.round(math.determinant(m) || 0);
      return { prompt: `Вычислите определитель матрицы A (${n}×${n}):`, disp: formatMatrixAligned(m), yesNo: false, num: d, exp: stepDet(m, "A"), matA: m };
    }
    if (t === 1) {
      const l1 = ri(-5, 5); let l2 = ri(-5, 5); if (l2 === l1) l2 = l1 + 2;
      const k = [-2, -1, 1, 2][ri(0, 3)], p = [-1, 1][ri(0, 1)];
      const a = [[l1, k * (l2 - l1)], [0, l2]], P = [[1, 0], [p, 1]], Pi = [[1, 0], [-p, 1]];
      const m = math.multiply(math.multiply(P, a), Pi);
      return { prompt: "Найдите оба собственных числа A (через запятую, напр.: -2, 3):", disp: formatMatrixAligned(m), yesNo: false, roots: [Math.min(l1, l2), Math.max(l1, l2)], exp: `Tr(A)=${l1+l2}, det(A)=${l1*l2} ➔ корни λ₁=${l1}, λ₂=${l2}.`, matA: m };
    }
    if (t === 2) {
      const ctrl = Math.random() < 0.5;
      const a = ctrl ? [[ri(-3, 3), [-2,-1,1,2][ri(0,3)]], [ri(-3, 3), ri(-3, 3)]] : [[ri(-3, 3), 0], [0, ri(-3, 3)]];
      const b = ctrl ? [[0], [ri(1, 2)]] : [[ri(1, 2)], [0]];
      const wc = math.controllability(a, b), r = math.rank(wc);
      return { prompt: "Является ли система (A, B) ПОЛНОСТЬЮ управляемой?", disp: `A =\n${formatMatrixAligned(a)}\n\nB =\n${formatMatrixAligned(b)}`, yesNo: true, ans: r === 2, exp: `W_c = [B, AB]:\n${formatMatrixAligned(wc)}\nrank(W_c) = ${r} из 2 ➔ ${r===2?'Управляема ✅':'Неуправляема ❌'}`, matA: a };
    }
    const a1 = ri(1, 5), a2 = ri(1, 5), st = Math.random() < 0.5;
    const a3 = st ? ri(1, Math.max(1, a1 * a2 - 1)) : a1 * a2 + ri(1, 5);
    const d2 = a1 * a2 - a3, isOk = d2 > 0;
    return { prompt: "Устойчива ли система с характеристическим многочленом?", disp: `D(s) = s³ + ${a1}s² + ${a2}s + ${a3}`, yesNo: true, ans: isOk, exp: `Δ₂ = a₁·a₂ − a₃ = ${a1}·${a2} − ${a3} = ${d2} ➔ ${isOk?'Устойчива ✅':'Неустойчива ❌'}`, matA: [[0,1,0],[0,0,1],[-a3,-a2,-a1]] };
  }

  window.openWebTrainerModal = function() { if (!trSt.prob) trSt.prob = genTrainerProb(trSt.topic); renderWebTrainer(); };
  window._trNext = function(t = trSt.topic) { trSt.topic = t; trSt.prob = genTrainerProb(t); trSt.fb = null; trSt.showSol = false; renderWebTrainer(); };
  window._trSubmit = function(isOk) {
    if (!trSt.fb) { trSt.total++; if (isOk) { trSt.ok++; trSt.streak++; } else trSt.streak = 0; }
    trSt.fb = isOk ? [true, "✅ Верно! Отличная работа!"] : [false, "❌ Неверно. Нажмите «💡 Решение», чтобы увидеть разбор."];
    renderWebTrainer();
  };
  window._trCheckInp = function() {
    const raw = (document.getElementById("webTrInp")?.value || "").replace(/[−–]/g, "-"), p = trSt.prob;
    let ok = false;
    if (p.num !== undefined) { const v = parseSmartCell(raw); ok = Math.abs(v - p.num) < 1e-3; }
    else if (p.roots) { const ns = raw.split(/[,;\s]+/).map(Number).filter(Number.isFinite).sort((a,b)=>a-b); ok = ns.length === 2 && Math.abs(ns[0]-p.roots[0]) < 1e-3 && Math.abs(ns[1]-p.roots[1]) < 1e-3; }
    window._trSubmit(ok);
  };

  function renderWebTrainer() {
    const p = trSt.prob;
    openWideModal(`🎓 Тренажёр к экзамену  (✅ ${trSt.ok}/${trSt.total} • 🔥 ${trSt.streak})`, `
      <div class="quick-row" style="margin-top:0;margin-bottom:8px;">
        <button class="q-chip ${trSt.topic===0?'q-cyan':''}" onclick="window._trNext(0)">det(A)</button>
        <button class="q-chip ${trSt.topic===1?'q-purple':''}" onclick="window._trNext(1)">λ₁, λ₂</button>
        <button class="q-chip ${trSt.topic===2?'q-amber':''}" onclick="window._trNext(2)">Управл.</button>
        <button class="q-chip ${trSt.topic===3?'q-emerald':''}" onclick="window._trNext(3)">Гурвиц</button>
      </div>
      <div style="background:#0A1120;border:1px solid var(--border-col);border-radius:12px;padding:12px;margin-bottom:10px;">
        <div style="font-size:13px;font-weight:700;margin-bottom:8px;">${p.prompt}</div>
        <pre class="res-text" style="color:var(--cyan);font-size:14px;font-weight:700;margin:0;">${p.disp}</pre>
      </div>
      ${p.yesNo ? `<div class="quick-row" style="margin-bottom:8px;">
        <button class="q-chip q-emerald" style="height:42px;font-size:13px;" onclick="window._trSubmit(${p.ans})">✅ ДА</button>
        <button class="q-chip q-danger" style="flex:1;height:42px;font-size:13px;" onclick="window._trSubmit(${!p.ans})">❌ НЕТ</button>
      </div>` : `<div style="display:flex;gap:8px;margin-bottom:8px;">
        <input id="webTrInp" class="pole-input" style="flex:1;" placeholder="Введите ответ..." onkeydown="if(event.key==='Enter')window._trCheckInp()"/>
        <button class="scalar-go" style="flex:0 0 120px;height:40px;" onclick="window._trCheckInp()">Проверить</button>
      </div>`}
      ${trSt.fb ? `<div style="background:${trSt.fb[0]?'rgba(16,185,129,0.15)':'rgba(248,113,113,0.15)'};border:1px solid ${trSt.fb[0]?'var(--emerald)':'#F87171'};color:${trSt.fb[0]?'var(--emerald)':'#F87171'};border-radius:9px;padding:8px 10px;font-weight:700;margin-bottom:8px;">${trSt.fb[1]}</div>` : ""}
      <div class="quick-row" style="margin-bottom:8px;">
        <button class="q-chip q-amber" onclick="window._trToggleSol()">💡 Решение</button>
        <button class="q-chip q-purple" onclick="transferToTarget(0, window._trMatA);closeModal()">➔ в A</button>
        <button class="q-chip q-cyan" onclick="window._trNext()">🎲 Новая</button>
      </div>
      ${trSt.showSol ? `<pre class="res-text" style="background:#0A1120;border:1px solid var(--amber);border-radius:10px;padding:10px;">${prettifyWebMath(p.exp)}</pre>` : ""}`,
      `<button class="small-btn" onclick="closeModal()">Закрыть</button>`);
    window._trMatA = p.matA;
  }
  window._trToggleSol = () => { trSt.showSol = !trSt.showSol; renderWebTrainer(); };

  // ==========================================================================
  // 4. ПОДКЛЮЧАЕМ КНОПКИ В ОБЕ ВКЛАДКИ (АЛГЕБРА И ТАУ)
  // ==========================================================================
  const _prevRenderOps2 = renderOperationsPanel;
  renderOperationsPanel = function() {
    _prevRenderOps2();
    const panel = document.getElementById("operationsPanel");
    if (!panel) return;
    if (state.mainTab === 0 && !document.getElementById("webAlgebraToolsRow")) {
      const row = document.createElement("div");
      row.id = "webAlgebraToolsRow"; row.className = "btn-row"; row.style.marginTop = "8px";
      row.innerHTML = `
        <button class="op-btn" style="flex:1.25;" onclick="openWebStepByStepModal()">📝 Пошагово (det, A⁻¹, Грам–Шмидт)</button>
        <button class="op-btn purple" style="flex:0.75;" onclick="openWebTrainerModal()">🎓 Тренажёр</button>`;
      panel.appendChild(row);
    } else if (state.mainTab === 1 && !document.getElementById("webBlocksBtnRow")) {
      const row = document.createElement("div");
      row.id = "webBlocksBtnRow"; row.className = "btn-row";
      row.innerHTML = `<button class="op-btn purple" onclick="openWebBlocksParamModal()">🔗 Звенья (K₁, K₂) и Параметр m (обл. устойчивости)</button>`;
      panel.appendChild(row);
    }
  };
  renderAll();
})();