// ============================================================================
// WEB_PLOTS.JS v4 — ВСЕ 6 ГРАФИКОВ С ПЛАВНЫМ PAN/WHEEL-ZOOM И ЖИВЫМИ ПОЛЗУНКАМИ
// ============================================================================
(function initWebPlotsModule() {
  if (typeof _baseParseRichSectionHtml === "function") {
    parseRichSectionHtml = function(reportText, symbolic = false, isExpMode = false) {
      return _baseParseRichSectionHtml(reportText, symbolic, isExpMode);
    };
  }

  const extraCss = document.createElement("style");
  extraCss.textContent = `
    .modal-box.modal-wide { max-width: 780px !important; }
    .plot-canvas-wrap {
      width: 100%; border-radius: 12px; overflow: hidden;
      background: #0A1120; border: 1px solid #1E2D45; padding: 4px; touch-action: none; user-select: none;
    }
    body.light-theme .plot-canvas-wrap { background: #F8FAFC !important; border-color: #CBD5E1 !important; }
    .plot-info-bar {
      border-radius: 9px; padding: 6px 10px; font-family: monospace; font-size: 12px;
      font-weight: 700; background: #0A1120; border: 1px solid #1E2D45; color: var(--text-white);
      margin-bottom: 6px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
    }
    body.light-theme .plot-info-bar,
    body.light-theme #modalBody div[style*="#0A1120"],
    body.light-theme #modalBody div[style*="#0C1424"],
    body.light-theme #modalBody pre[style*="#0A1120"] {
      background: #F1F5F9 !important; border-color: #CBD5E1 !important; color: #0F172A !important;
    }
    body.light-theme .toast {
      background: #FFFFFF !important; color: #0F172A !important;
      border-color: #0284C7 !important; box-shadow: 0 8px 24px rgba(15, 23, 42, 0.14) !important;
    }
  `;
  document.head.appendChild(extraCss);

  const _origCloseModal = closeModal;
  closeModal = function() {
    document.querySelector(".modal-box")?.classList.remove("modal-wide");
    _origCloseModal();
  };

  window.openWideModal = function(title, bodyHtml, footHtml) {
    document.querySelector(".modal-box")?.classList.add("modal-wide");
    openModal(title, bodyHtml, footHtml);
  };

  // --- ОБЩИЕ МАТЕМАТИЧЕСКИЕ ХЕЛПЕРЫ ---
  window.webCharPolyCoeffs = function(matA) {
    const n = matA.length; let b = math.identityMatrix(n); const out = [1.0];
    for (let k = 1; k <= n; k++) {
      const ab = math.multiply(matA, b), tr = ab.reduce((s, r, i) => s + r[i], 0), ck = -tr / k;
      const cl = Math.abs(ck) < 1e-9 ? 0 : (Math.abs(ck - Math.round(ck)) < 1e-6 ? Math.round(ck) : ck);
      out.push(cl);
      if (k < n) b = ab.map((r, ri) => r.map((v, ci) => v + (ri === ci ? cl : 0)));
    }
    return out;
  };

  window.webSsToTf = function(matA, matB, matC) {
    const n = matA.length, cleanB = math.trimZeroColsB(matB), cleanC = math.trimZeroRowsC(matC);
    const fMats = [], pCoeffs = new Array(n).fill(0); let fCur = math.identityMatrix(n);
    for (let k = 1; k <= n; k++) {
      fMats.push(fCur);
      const af = math.multiply(matA, fCur), tr = af.reduce((s, r, i) => s + r[i], 0), pk = -tr / k;
      pCoeffs[k - 1] = Math.abs(pk) < 1e-9 ? 0 : (Math.abs(pk - Math.round(pk)) < 1e-6 ? Math.round(pk) : pk);
      if (k < n) fCur = af.map((r, ri) => r.map((v, ci) => v + (ri === ci ? pCoeffs[k - 1] : 0)));
    }
    const denCoeffs = [1.0, ...pCoeffs], bCol = cleanB.map(r => [r[0]]), cRow = [cleanC[0]];
    const numCoeffs = fMats.map(f => {
      const v = math.multiply(math.multiply(cRow, f), bCol)[0][0];
      return Math.abs(v) < 1e-8 ? 0 : (Math.abs(v - Math.round(v)) < 1e-6 ? Math.round(v) : v);
    });
    return { numCoeffs, denCoeffs };
  };

  window.webTfToSs = function(numIn, denIn) {
    const fd = denIn.findIndex(v => Math.abs(v) > 1e-10);
    if (fd === -1) throw new Error("Знаменатель не может быть нулевым");
    const rawDen = denIn.slice(fd), n = rawDen.length - 1;
    if (n < 1 || n > 7) throw new Error(`Порядок n должен быть от 1 до 7 (сейчас ${n})`);
    const fn = numIn.findIndex(v => Math.abs(v) > 1e-10);
    const rawNum = fn === -1 ? [0] : numIn.slice(fn);
    if (rawNum.length - 1 > n) throw new Error("Степень числителя превышает степень знаменателя");
    const an = rawDen[0], mDen = rawDen.map(v => v / an);
    const padNum = Array.from({ length: n + 1 }, (_, i) => (i >= (n + 1) - rawNum.length ? rawNum[i - ((n + 1) - rawNum.length)] / an : 0));
    const aAsc = Array.from({ length: n }, (_, k) => mDen[n - k]), bAsc = Array.from({ length: n + 1 }, (_, k) => padNum[n - k]);
    const dVal = bAsc[n], betaAsc = Array.from({ length: n }, (_, k) => bAsc[k] - aAsc[k] * dVal);
    const aCtrl = Array.from({ length: n }, (_, i) => Array.from({ length: n }, (_, j) => (i < n - 1 ? (j === i + 1 ? 1 : 0) : (Math.abs(aAsc[j]) < 1e-12 ? 0 : -aAsc[j]))));
    const bCtrl = Array.from({ length: n }, (_, i) => [i === n - 1 ? 1 : 0]);
    const cCtrl = [Array.from({ length: n }, (_, j) => (Math.abs(betaAsc[j]) < 1e-12 ? 0 : betaAsc[j]))];
    return { n, aCtrl, bCtrl, cCtrl };
  };

  window.webPolyRoots = function(coeffsRaw) {
    const idx = coeffsRaw.findIndex(v => Math.abs(v) > 1e-9);
    if (idx === -1) return [];
    const p = coeffsRaw.slice(idx), deg = p.length - 1;
    if (deg <= 0 || !Number.isFinite(p[0]) || Math.abs(p[0]) < 1e-10) return [];
    const mon = p.map(v => v / p[0]);
    if (deg === 1) return [new Complex(-mon[1], 0)];
    const comp = Array.from({ length: deg }, (_, r) =>
      Array.from({ length: deg }, (_, c) => (r < deg - 1 ? (c === r + 1 ? 1 : 0) : -mon[deg - c]))
    );
    try { return math.eigenvalues(comp); } catch (_) { return []; }
  };

  window.webLoadSystemToMain = function(aMat, bMat, cMat, msg) {
    pushUndoState();
    const n = Math.min(7, Math.max(2, aMat.length)), m = Math.min(7, Math.max(1, bMat[0].length)), k = Math.min(7, Math.max(1, cMat.length));
    state.tauN = n; state.tauM = m; state.tauK = k;
    state.algDim[0] = { r: n, c: n }; state.algDim[1] = { r: n, c: m }; state.algDim[2] = { r: k, c: n };
    for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) state.matrices[0][i][j] = formatNumber(aMat[i][j], 5);
    for (let i = 0; i < n; i++) for (let j = 0; j < m; j++) state.matrices[1][i][j] = formatNumber(bMat[i][j], 5);
    for (let i = 0; i < k; i++) for (let j = 0; j < n; j++) state.matrices[2][i][j] = formatNumber(cMat[i][j], 5);
    state.mainTab = 1; state.selTab = 0;
    saveMatricesToStorage(); renderAll();
    if (msg) showToast(msg);
  };

  const pasteBtn = document.getElementById("btnPasteMat");
  if (pasteBtn) {
    pasteBtn.onclick = async () => {
      const raw = (await navigator.clipboard?.readText?.().catch(() => null)) || prompt("Вставьте числа матрицы (поддерживается формат MATLAB с ';'):");
      if (!raw) return;
      const rows = raw.replace(/[−–—]/g, '-').replace(/;/g, '\n').replace(/[\[\]]/g, '\n')
        .split(/\r?\n/).map(l => l.match(/[+-]?\d+(?:[./]\d+)?/g)).filter(Boolean);
      if (!rows.length) return showToast("Не удалось распознать числа");
      pushUndoState();
      const nr = Math.min(7, rows.length), nc = Math.min(7, Math.max(...rows.map(r => r.length)));
      for (let i = 0; i < nr; i++) for (let j = 0; j < nc; j++) state.matrices[state.selTab][i][j] = rows[i][j] || "0";
      setDims(state.selTab, nr, nc); saveMatricesToStorage();
      showToast(`Вставлено (${nr}×${nc})`);
    };
  }

  // --- БИБЛИОТЕКА ПРИМЕРОВ (📚) И MATLAB/PYTHON (💻) ---
  const WEB_PRESETS = [
    { title: "Пружина–масса–демпфер", sub: "Колебательное звено 2-го порядка с комплексно-сопряжёнными полюсами", badge: "2×2 • Устойчива", a: [[0,1],[-4,-1.2]], b: [[0],[1]], c: [[1,0]] },
    { title: "Перевёрнутый маятник на тележке", sub: "Линеаризованная модель 4-го порядка с неустойчивой модой", badge: "4×4 • Неустойчива", a: [[0,1,0,0],[0,-0.1,3,0],[0,0,0,1],[0,-0.5,30,0]], b: [[0],[1],[0],[3]], c: [[0,0,1,0]] },
    { title: "Двигатель постоянного тока", sub: "Электромеханическая модель 3-го порядка (угол, скорость, ток)", badge: "3×3 • Эл/мех", a: [[0,1,0],[0,-2,1.5],[0,-1,-5]], b: [[0],[0],[2]], c: [[1,0,0]] },
    { title: "Каноническая система Калмана", sub: "Частично управляемая и частично наблюдаемая система (подпространства T₁–T₄)", badge: "4×4 • Калман", a: [[-1,0,0,0],[0,-2,0,0],[0,0,-3,0],[0,0,0,-4]], b: [[1],[1],[0],[0]], c: [[1,0,1,0]] },
    { title: "Система с жордановой клеткой", sub: "Матрица с кратным собственным значением (λ = 2, кратность 2)", badge: "3×3 • ЖНФ", a: [[2,1,0],[0,2,0],[0,0,1]], b: [[0],[1],[1]], c: [[1,0,1]] },
    { title: "Неустойчивый осциллятор", sub: "Система 2-го порядка с расходящимися колебаниями (λ = 0.4 ± 2i)", badge: "2×2 • Осциллятор", a: [[0.4,2],[-2,0.4]], b: [[0],[1]], c: [[1,0]] }
  ];

  window.openWebPresetsModal = function() {
    const html = WEB_PRESETS.map((p, idx) => `
      <div onclick="window._applyWebPreset(${idx})" style="cursor:pointer;background:#0C1424;border:1px solid var(--border-col);border-radius:12px;padding:11px;margin-bottom:8px;">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;">
          <span style="color:var(--cyan);font-weight:800;font-size:13px;">${p.title}</span>
          <span style="background:rgba(182,154,255,0.18);color:var(--purple);padding:2px 7px;border-radius:6px;font-size:10.5px;font-weight:700;">${p.badge}</span>
        </div>
        <div style="color:var(--text-dim);font-size:11.5px;margin-top:4px;">${p.sub}</div>
      </div>`).join("");
    openModal("📚 Библиотека систем (ТАУ)", html, `<button class="small-btn" onclick="closeModal()">Закрыть</button>`);
  };
  window._applyWebPreset = function(idx) {
    const p = WEB_PRESETS[idx]; if (!p) return;
    closeModal(); window.webLoadSystemToMain(p.a, p.b, p.c, `📚 Загружено: ${p.title}`);
  };

  let codeMode = 0, codeAll = true;
  window.openWebCodeModal = function() {
    const matToMatlab = (nm, idx) => `${nm} = [${getParsedMatrix(idx).map(r => r.map(v => formatNumber(v, 5)).join(" ")).join("; ")}];`;
    const matToPy = (nm, idx) => `${nm} = np.array([\n    ${getParsedMatrix(idx).map(r => "[" + r.map(v => formatNumber(v, 5)).join(", ") + "]").join(",\n    ")}\n], dtype=float)`;
    const curName = ["A", "B", "C"][state.selTab];
    const code = codeMode === 0
      ? (codeAll ? [matToMatlab("A",0), matToMatlab("B",1), matToMatlab("C",2), "sys = ss(A, B, C, 0);"].join("\n") : matToMatlab(curName, state.selTab))
      : (codeAll ? ["import numpy as np", matToPy("A",0), matToPy("B",1), matToPy("C",2)].join("\n") : "import numpy as np\n" + matToPy(curName, state.selTab));
    window._lastExportCode = code;
    openModal("💻 Код для MATLAB / Python", `
      <div class="quick-row" style="margin-bottom:8px;">
        <button class="q-chip ${codeMode===0?'q-cyan':''}" onclick="window._setCodeMode(0)">MATLAB</button>
        <button class="q-chip ${codeMode===1?'q-purple':''}" onclick="window._setCodeMode(1)">Python (NumPy)</button>
      </div>
      <label style="display:flex;align-items:center;gap:8px;font-size:12.5px;margin-bottom:8px;cursor:pointer;">
        <input type="checkbox" ${codeAll?'checked':''} onchange="window._setCodeAll(this.checked)"/> Всю систему (A, B, C) сразу
      </label>
      <pre class="res-text" style="background:#0A1120;border:1px solid var(--border-col);padding:10px;border-radius:10px;color:${codeMode===0?'var(--cyan)':'var(--purple)'};">${code}</pre>
      <p style="font-size:11px;color:var(--text-dim);margin:6px 0 0;">Подсказка: кнопка «📋 Встав.» также понимает матрицы MATLAB с «;» между строками.</p>`,
      `<button class="small-btn" onclick="closeModal()">Закрыть</button>
       <button class="op-btn" style="height:36px;flex:0 0 130px;" onclick="navigator.clipboard?.writeText(window._lastExportCode);showToast('Код скопирован!');closeModal()">📋 Копировать</button>`);
  };
  window._setCodeMode = (m) => { codeMode = m; openWebCodeModal(); };
  window._setCodeAll = (a) => { codeAll = a; openWebCodeModal(); };

  const themeBtn = document.getElementById("btnThemeToggle");
  if (themeBtn && themeBtn.parentElement && !document.getElementById("btnPresetsWeb")) {
    const bPre = document.createElement("button");
    bPre.id = "btnPresetsWeb"; bPre.className = "history-btn"; bPre.style.padding = "8px 10px";
    bPre.title = "Библиотека систем"; bPre.textContent = "📚"; bPre.onclick = openWebPresetsModal;
    const bCode = document.createElement("button");
    bCode.id = "btnCodeWeb"; bCode.className = "history-btn"; bCode.style.padding = "8px 10px";
    bCode.title = "Код MATLAB / Python"; bCode.textContent = "💻"; bCode.onclick = openWebCodeModal;
    themeBtn.parentElement.insertBefore(bPre, themeBtn);
    themeBtn.parentElement.insertBefore(bCode, themeBtn);
  }

  // --- ХЕЛПЕРЫ ОСЕЙ, CANVAS И УНИВЕРСАЛЬНЫХ ЖЕСТОВ ---
  function niceStep(range, target = 5) {
    if (!Number.isFinite(range) || range <= 1e-12) return 1;
    const rough = range / Math.max(2, target), exp = Math.floor(Math.log10(rough)), frac = rough / Math.pow(10, exp);
    const nf = frac <= 1.2 ? 1 : frac <= 2.4 ? 2 : frac <= 5.5 ? 5 : 10;
    return nf * Math.pow(10, exp);
  }
  function niceTicks(minV, maxV, step) {
    if (step <= 0 || !Number.isFinite(minV) || !Number.isFinite(maxV)) return [];
    const s = Math.ceil(minV / step - 1e-9), e = Math.floor(maxV / step + 1e-9);
    if (e - s > 36) return [];
    const arr = []; for (let k = s; k <= e; k++) { const v = k * step; arr.push(Math.abs(v) < step * 1e-6 ? 0 : v); }
    return arr;
  }
  function fmtTick(v) {
    if (!Number.isFinite(v)) return "";
    if (Math.abs(v) < 1e-9) return "0";
    const r = Math.round(v);
    return Math.abs(v - r) < 1e-6 && Math.abs(r) < 1e6 ? String(r) : formatNumber(v);
  }
  function getPlotTheme() {
    const light = document.body.classList.contains("light-theme");
    return {
      bg: light ? "#F8FAFC" : "#0A1120", grid: light ? "#CBD5E1" : "#1E2D45",
      axis: light ? "#475569" : "#7B8FA8", text: light ? "#334155" : "#9BABC5",
      cyan: light ? "#0284C7" : "#54E5E5", purple: light ? "#6D28D9" : "#B69AFF",
      emerald: light ? "#059669" : "#10B981", amber: light ? "#D97706" : "#FFD166", red: "#EF4444"
    };
  }
  function prepCanvas(canvas, cssH) {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const cssW = Math.max(280, (canvas.parentElement?.clientWidth || 480) - 10);
    const tw = Math.round(cssW * dpr), th = Math.round(cssH * dpr);
    if (canvas.width !== tw || canvas.height !== th) {
      canvas.style.width = cssW + "px"; canvas.style.height = cssH + "px";
      canvas.width = tw; canvas.height = th;
    }
    const ctx = canvas.getContext("2d");
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    return { ctx, W: cssW, H: cssH };
  }

  function attachSmoothGestures(canvas, callbacks) {
    canvas._gCb = callbacks;
    canvas.style.cursor = callbacks.isPan() ? "grab" : "crosshair";
    if (canvas._gBound) return;
    canvas._gBound = true;

    let dragging = false, lx = 0, ly = 0, pinchD = 0;
    const relPos = (clientX, clientY) => {
      const r = canvas.getBoundingClientRect();
      return { x: clientX - r.left, y: clientY - r.top };
    };

    canvas.addEventListener("pointerdown", (e) => {
      if (e.pointerType === "mouse" && e.button !== 0) return;
      e.preventDefault();
      try { canvas.setPointerCapture(e.pointerId); } catch (_) {}
      dragging = true;
      const p = relPos(e.clientX, e.clientY); lx = p.x; ly = p.y;
      if (canvas._gCb.isPan()) canvas.style.cursor = "grabbing";
      else canvas._gCb.onPick(p.x, p.y);
    });

    canvas.addEventListener("pointermove", (e) => {
      if (!dragging) return;
      e.preventDefault();
      const p = relPos(e.clientX, e.clientY);
      const dx = p.x - lx, dy = p.y - ly;
      lx = p.x; ly = p.y;
      if (canvas._gCb.isPan()) { if (dx !== 0 || dy !== 0) canvas._gCb.onPan(dx, dy); }
      else canvas._gCb.onPick(p.x, p.y);
    });

    const endDrag = () => {
      if (!dragging) return;
      dragging = false;
      canvas.style.cursor = canvas._gCb?.isPan() ? "grab" : "crosshair";
    };
    canvas.addEventListener("pointerup", endDrag);
    canvas.addEventListener("pointercancel", endDrag);

    canvas.addEventListener("wheel", (e) => {
      e.preventDefault();
      e.stopPropagation();
      canvas._gCb.onZoom(e.deltaY < 0 ? 1.22 : 1 / 1.22);
    }, { passive: false });

    canvas.addEventListener("touchstart", (e) => {
      if (e.touches.length >= 2) {
        e.preventDefault(); dragging = false;
        pinchD = Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY);
      }
    }, { passive: false });
    canvas.addEventListener("touchmove", (e) => {
      if (e.touches.length >= 2) {
        e.preventDefault();
        const nd = Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY);
        if (pinchD > 10 && nd > 10) canvas._gCb.onZoom(nd / pinchD);
        pinchD = nd;
      }
    }, { passive: false });
    canvas.addEventListener("touchend", () => { pinchD = 0; });
  }

  // --- МОДУЛЬ «📈 ГРАФИКИ ТАУ» ---
  const pSt = {
    tab: 0, tEnd: 10, free: false, panMode: true,
    showOpen: true, showClosed: true, showNyq: false,
    xZoom: 1, yZoom: 1, panT: 0, panY: 0, selIdx: null,
    pzZoom: 1, pzRe: 0, pzIm: 0, pzUnit: true, pzDamp: true, pzSel: null,
    bodeZoom: 1, bodeCenter: 0,
    nyqZoom: 1, nyqRe: 0, nyqIm: 0
  };
  let cache = { step: null, pz: null, freq: null };
  window._pSt = pSt;

  function computeCaches() {
    const matA = getParsedMatrix(0), matB = getParsedMatrix(1), matC = getParsedMatrix(2), n = matA.length;
    const steps = 360, dt = pSt.tEnd / steps, times = Array.from({ length: steps + 1 }, (_, i) => i * dt);
    const bCol = Array.from({ length: n }, (_, r) => (matB[r] ? matB[r][0] : 0));
    const cRow = Array.from({ length: n }, (_, c) => (matC[0] ? matC[0][c] : (c === 0 ? 1 : 0)));
    const hasB = bCol.some(v => Math.abs(v) > 1e-12);
    const effB = hasB ? bCol.map(v => [v]) : Array.from({ length: n }, (_, r) => [r === n - 1 ? 1 : 0]);
    const runSys = (aSys, bVec) => {
      const aug = Array.from({ length: n + 1 }, (_, r) => Array.from({ length: n + 1 }, (_, c) =>
        r < n && c < n ? aSys[r][c] * dt : (r < n && c === n ? bVec[r] * dt : 0)));
      const expA = math.matrixExponential(aug);
      if (!expA) return new Array(steps + 1).fill(0);
      let x = Array.from({ length: n }, (_, i) => (pSt.free && i === 0 ? 1 : 0));
      const u = pSt.free ? 0 : 1, out = new Array(steps + 1).fill(0);
      for (let k = 0; k <= steps; k++) {
        let y = 0; for (let j = 0; j < n; j++) y += cRow[j] * x[j];
        out[k] = Number.isFinite(y) ? Math.max(-1e6, Math.min(1e6, y)) : 1e6;
        if (k < steps) {
          const nx = new Array(n).fill(0);
          for (let i = 0; i < n; i++) {
            let s = expA[i][n] * u; for (let j = 0; j < n; j++) s += expA[i][j] * x[j];
            nx[i] = Number.isFinite(s) ? Math.max(-1e6, Math.min(1e6, s)) : 1e6;
          }
          x = nx;
        }
      }
      return out;
    };
    const yOpen = runSys(matA, hasB ? bCol : effB.map(r => r[0]));
    let kGain = null, yClosed = null;
    if (hasB) {
      try { kGain = math.solveLQR(matA, effB, math.identityMatrix(n), [[1]])[1]; } catch (_) {}
      if (!kGain) {
        try {
          const eigs = math.eigenvalues(matA), flags = math.getControllableModeFlags(matA, effB, eigs);
          let neg = -1.5;
          kGain = math.ackermann(matA, effB, eigs.map((e, i) => flags[i] ? new Complex((neg -= 0.8), 0) : e));
        } catch (_) {}
      }
      if (kGain) { const aCl = math.subtract(matA, math.multiply(effB, kGain)); if (aCl) yClosed = runSys(aCl, bCol); }
    }
    const ref = yClosed || yOpen, yInf = ref[steps];
    let pkI = 0; for (let i = 1; i < ref.length; i++) if (Math.abs(ref[i]) > Math.abs(ref[pkI])) pkI = i;
    const os = (!pSt.free && Math.abs(yInf) > 1e-4 && Math.abs(yInf) < 1e4) ? Math.max(0, (Math.abs(ref[pkI]) - Math.abs(yInf)) / Math.abs(yInf) * 100) : null;
    const band = Math.max(0.05 * Math.abs(yInf), 0.02 * Math.max(...ref.map(Math.abs), 1));
    let lastOut = -1; for (let i = steps; i >= 0; i--) if (Math.abs(ref[i] - yInf) > band) { lastOut = i; break; }
    cache.step = { times, yOpen, yClosed, kGain, yInf, os, tp: lastOut === -1 ? 0 : (lastOut < steps ? times[lastOut + 1] : null) };

    const openP = math.eigenvalues(matA);
    let zeros = [], clP = [];
    try { zeros = window.webPolyRoots(window.webSsToTf(matA, matB, matC).numCoeffs); } catch (_) {}
    if (kGain && hasB) { try { clP = math.eigenvalues(math.subtract(matA, math.multiply(effB, kGain))); } catch (_) {} }
    cache.pz = { openP, zeros, clP };

    try {
      const tf = window.webSsToTf(matA, matB, matC), cnt = 320, logMin = -2.5, logMax = 2.5;
      const omegas = Array.from({ length: cnt }, (_, i) => Math.pow(10, logMin + (logMax - logMin) * i / (cnt - 1)));
      const magsDb = new Array(cnt), phases = new Array(cnt), wVals = new Array(cnt);
      const evalP = (cs, s) => cs.reduce((r, c) => r.times(s).plus(new Complex(c, 0)), new Complex(0, 0));
      let prevPh = 0;
      for (let i = 0; i < cnt; i++) {
        const jw = new Complex(0, omegas[i]), num = evalP(tf.numCoeffs, jw), den = evalP(tf.denCoeffs, jw);
        const w = den.abs() > 1e-12 ? num.div(den) : new Complex(0, 0);
        wVals[i] = w; magsDb[i] = 20 * Math.log10(Math.max(1e-6, w.abs()));
        let ph = Math.atan2(w.im, w.re) * 180 / Math.PI;
        if (i > 0) { while (ph - prevPh > 180) ph -= 360; while (ph - prevPh < -180) ph += 360; }
        prevPh = ph; phases[i] = ph;
      }
      let pm = null, wc = null, gm = null, wp = null;
      for (let i = 0; i < cnt - 1; i++) {
        if ((magsDb[i] >= 0 && magsDb[i + 1] <= 0) || (magsDb[i] <= 0 && magsDb[i + 1] >= 0)) {
          const f = Math.abs(magsDb[i]) / (Math.abs(magsDb[i]) + Math.abs(magsDb[i + 1]) + 1e-12);
          wc = omegas[i] + f * (omegas[i + 1] - omegas[i]); pm = 180 + phases[i] + f * (phases[i + 1] - phases[i]);
        }
        if ((phases[i] >= -180 && phases[i + 1] <= -180) || (phases[i] <= -180 && phases[i + 1] >= -180)) {
          const f = Math.abs(phases[i] + 180) / (Math.abs(phases[i] + 180) + Math.abs(phases[i + 1] + 180) + 1e-12);
          wp = omegas[i] + f * (omegas[i + 1] - omegas[i]); gm = -(magsDb[i] + f * (magsDb[i + 1] - magsDb[i]));
        }
      }
      cache.freq = { omegas, logMin, logMax, magsDb, phases, wVals, pm, wc, gm, wp };
    } catch (_) { cache.freq = null; }
  }

  window.openWebTauPlotsModal = function() {
    pSt.selIdx = null; pSt.pzSel = null;
    computeCaches();
    renderWebTauPlotsModal();
  };
  window._pAction = function(fn, recompute = false) { fn(); if (recompute) computeCaches(); renderWebTauPlotsModal(); };

  function renderWebTauPlotsModal() {
    let controls = "", sliderHtml = "", footHtml = "";
    if (pSt.tab === 0) {
      const sim = cache.step;
      controls = `
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${!pSt.free?'q-emerald':''}" onclick="window._pAction(()=>{window._pSt.free=false;window._pSt.selIdx=null;},true)">Скачок u=1</button>
          <button class="q-chip ${pSt.free?'q-cyan':''}" onclick="window._pAction(()=>{window._pSt.free=true;window._pSt.selIdx=null;},true)">Своб. x₀</button>
          <button class="q-chip ${pSt.tEnd===5?'q-amber':''}" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.tEnd=5;window._pSt.panT=0;window._pSt.xZoom=1;},true)">5с</button>
          <button class="q-chip ${pSt.tEnd===10?'q-amber':''}" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.tEnd=10;window._pSt.panT=0;window._pSt.xZoom=1;},true)">10с</button>
          <button class="q-chip ${pSt.tEnd===20?'q-amber':''}" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.tEnd=20;window._pSt.panT=0;window._pSt.xZoom=1;},true)">20с</button>
        </div>
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${pSt.panMode?'q-cyan':''}" onclick="window._pAction(()=>window._pSt.panMode=true)">✋ Двигать</button>
          <button class="q-chip ${!pSt.panMode?'q-amber':''}" onclick="window._pAction(()=>window._pSt.panMode=false)">🎯 Курсор</button>
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>{window._pSt.xZoom=Math.max(0.4,window._pSt.xZoom/1.4);window._pSt.yZoom=Math.max(0.2,window._pSt.yZoom/1.3);})">−</button>
          <button class="q-chip q-emerald" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.xZoom=1;window._pSt.yZoom=1;window._pSt.panT=0;window._pSt.panY=0;window._pSt.selIdx=null;})">1:1</button>
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>{window._pSt.xZoom=Math.min(25,window._pSt.xZoom*1.4);window._pSt.yZoom=Math.min(25,window._pSt.yZoom*1.3);})">+</button>
        </div>
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${pSt.showOpen?'q-danger':''}" style="flex:1;" onclick="window._pAction(()=>window._pSt.showOpen=!window._pSt.showOpen)">${pSt.showOpen?'🔴 Разомкнутая':'⚪ Разомкнутая'}</button>
          <button class="q-chip ${pSt.showClosed?'q-emerald':''}" style="flex:1;" onclick="window._pAction(()=>window._pSt.showClosed=!window._pSt.showClosed)">${pSt.showClosed?'🟢 С регулятором':'⚪ С регулятором'}</button>
        </div>`;
      footHtml = `<div class="plot-info-bar" style="white-space:normal;line-height:1.5;font-weight:500;">
        <b style="color:var(--cyan);">Показатели качества:</b> y(∞) ≈ ${formatNumber(sim.yInf)}` +
        (sim.os !== null ? `  •  σ ≈ ${formatNumber(sim.os)}%` : "") +
        `  •  t_p ≈ ${sim.tp !== null ? formatNumber(sim.tp) + "с" : ">" + pSt.tEnd + "с"}` +
        (sim.kGain ? `<br><span style="color:var(--emerald);">Авто-регулятор K = [ ${sim.kGain[0].map(v => formatNumber(v)).join(", ")} ]</span>` : "") + `</div>`;
    } else if (pSt.tab === 1) {
      const { openP, zeros, clP } = cache.pz;
      controls = `
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${pSt.panMode?'q-cyan':''}" onclick="window._pAction(()=>window._pSt.panMode=true)">✋ Двигать</button>
          <button class="q-chip ${!pSt.panMode?'q-amber':''}" onclick="window._pAction(()=>window._pSt.panMode=false)">🎯 Выбор</button>
          <button class="q-chip ${pSt.pzUnit?'q-amber':''}" style="flex:0.7;" onclick="window._pAction(()=>window._pSt.pzUnit=!window._pSt.pzUnit)">|z|=1</button>
          <button class="q-chip ${pSt.pzDamp?'q-emerald':''}" style="flex:0.7;" onclick="window._pAction(()=>window._pSt.pzDamp=!window._pSt.pzDamp)">Лучи ζ</button>
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>window._pSt.pzZoom=Math.max(0.1,window._pSt.pzZoom*0.7))">−</button>
          <button class="q-chip q-emerald" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.pzZoom=1;window._pSt.pzRe=0;window._pSt.pzIm=0;})">1:1</button>
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>window._pSt.pzZoom=Math.min(40,window._pSt.pzZoom*1.45))">+</button>
        </div>`;
      footHtml = `<div class="plot-info-bar" style="white-space:normal;font-weight:500;">✕ Полюса A: ${openP.join(", ")}<br>○ Нули W(s): ${zeros.length ? zeros.join(", ") : "нет"}` + (clP.length ? `<br>● Полюса LQR: ${clP.join(", ")}` : "") + `</div>`;
    } else {
      const fd = cache.freq;
      controls = `
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${!pSt.showNyq?'q-purple':''}" onclick="window._pAction(()=>{window._pSt.showNyq=false;window._pSt.selIdx=null;})">ЛАЧХ / ЛФЧХ (Боде)</button>
          <button class="q-chip ${pSt.showNyq?'q-cyan':''}" onclick="window._pAction(()=>{window._pSt.showNyq=true;window._pSt.selIdx=Math.floor((window._freqLen||320)/2);})">Годограф Найквиста</button>
        </div>
        <div class="quick-row" style="margin-bottom:6px;">
          <button class="q-chip ${pSt.panMode?'q-cyan':''}" onclick="window._pAction(()=>window._pSt.panMode=true)">✋ Двигать</button>
          <button class="q-chip ${!pSt.panMode?'q-amber':''}" onclick="window._pAction(()=>window._pSt.panMode=false)">🎯 Курсор</button>
          ${pSt.showNyq ? `<button class="q-chip q-danger" style="flex:0.85;" onclick="window._pAction(()=>{window._pSt.nyqRe=-1;window._pSt.nyqIm=0;window._pSt.nyqZoom=8;})">🎯 (-1,0)</button>` : ""}
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>{if(window._pSt.showNyq)window._pSt.nyqZoom=Math.max(0.1,window._pSt.nyqZoom*0.65);else window._pSt.bodeZoom=Math.max(0.5,window._pSt.bodeZoom/1.4);})">−</button>
          <button class="q-chip q-emerald" style="flex:0.5;" onclick="window._pAction(()=>{window._pSt.nyqZoom=1;window._pSt.nyqRe=0;window._pSt.nyqIm=0;window._pSt.bodeZoom=1;window._pSt.bodeCenter=0;window._pSt.selIdx=null;})">1:1</button>
          <button class="q-chip" style="flex:0.4;" onclick="window._pAction(()=>{if(window._pSt.showNyq)window._pSt.nyqZoom=Math.min(150,window._pSt.nyqZoom*1.55);else window._pSt.bodeZoom=Math.min(12,window._pSt.bodeZoom*1.4);})">+</button>
        </div>`;
      if (fd) {
        window._freqLen = fd.omegas.length;
        if (pSt.showNyq) {
          sliderHtml = `<div style="display:flex;align-items:center;gap:8px;margin:8px 0;">
            <span style="color:var(--amber);font-weight:800;font-size:12px;">ω:</span>
            <input id="webNyqSlider" type="range" min="0" max="${fd.omegas.length - 1}" value="${pSt.selIdx ?? Math.floor(fd.omegas.length / 2)}" style="flex:1;cursor:pointer;"/>
          </div>`;
        }
        footHtml = `<div class="plot-info-bar" style="white-space:normal;font-weight:500;">
          <b style="color:var(--cyan);">Запасы устойчивости:</b> GM = ${fd.gm !== null ? formatNumber(fd.gm) + " дБ" : "∞"}  •  PM = ${fd.pm !== null ? formatNumber(fd.pm) + "°" : "∞"}</div>`;
      }
    }

    openWideModal("📈 Интерактивные графики ТАУ", `
      <div class="quick-row" style="margin-top:0;margin-bottom:8px;">
        <button class="q-chip ${pSt.tab===0?'q-emerald':''}" onclick="window._pAction(()=>{window._pSt.tab=0;window._pSt.selIdx=null;})">📈 y(t)</button>
        <button class="q-chip ${pSt.tab===1?'q-cyan':''}" onclick="window._pAction(()=>{window._pSt.tab=1;})">🎯 Полюса</button>
        <button class="q-chip ${pSt.tab===2?'q-purple':''}" onclick="window._pAction(()=>{window._pSt.tab=2;window._pSt.selIdx=null;})">〰️ Боде / Найкв.</button>
      </div>
      ${controls}
      <div class="plot-info-bar" id="webPlotReadout">✋ Тяните мышкой • Колёсико — масштаб</div>
      <div class="plot-canvas-wrap"><canvas id="webMainPlotCanvas"></canvas></div>
      ${sliderHtml}
      <div style="margin-top:8px;">${footHtml}</div>`,
      `<button class="small-btn" onclick="closeModal()">Закрыть</button>`
    );

    const nyqSl = document.getElementById("webNyqSlider");
    if (nyqSl) {
      nyqSl.addEventListener("input", () => {
        pSt.selIdx = Number(nyqSl.value);
        drawCurrentTauPlot();
      });
    }
    drawCurrentTauPlot();
  }

  function drawCurrentTauPlot() {
    const canvas = document.getElementById("webMainPlotCanvas");
    const readout = document.getElementById("webPlotReadout");
    if (!canvas) return;
    const th = getPlotTheme();

    if (pSt.tab === 0) {
      const sim = cache.step;
      const { ctx, W, H } = prepCanvas(canvas, 300);
      const padL = 52, padR = 14, padT = 16, padB = 30, pw = W - padL - padR, ph = H - padT - padB;
      const clMax = (pSt.showClosed && sim.yClosed) ? Math.max(...sim.yClosed.map(Math.abs), 0) : 0;
      const opMax = pSt.showOpen ? Math.max(...sim.yOpen.map(Math.abs), 1) : 0;
      const lim = (pSt.showClosed && sim.yClosed && opMax > Math.max(2, clMax * 4)) ? Math.max(1.5, clMax * 2.2) : Math.max(0.5, opMax, clMax);
      const allY = [...(pSt.showOpen ? sim.yOpen.map(v => Math.max(-lim, Math.min(lim, v))) : []), ...((pSt.showClosed && sim.yClosed) ? sim.yClosed.map(v => Math.max(-lim, Math.min(lim, v))) : []), 0];
      let rMin = Math.min(...allY), rMax = Math.max(...allY);
      if (Math.abs(rMax - rMin) < 1e-4) { rMin -= 1; rMax += 1; }
      const visW = pSt.tEnd / pSt.xZoom, tStart = pSt.panT, tEndV = tStart + visW;
      const yHalf = ((rMax - rMin) / 2) * 1.15 / pSt.yZoom, yMid = (rMin + rMax) / 2 + pSt.panY;
      const yMin = yMid - yHalf, yMax = yMid + yHalf;
      const mx = (t) => padL + ((t - tStart) / visW) * pw;
      const my = (y) => padT + ((yMax - y) / (yMax - yMin)) * ph;

      ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
      ctx.font = "11px monospace"; ctx.fillStyle = th.text;
      for (const yv of niceTicks(yMin, yMax, niceStep(yMax - yMin, 5))) {
        const py = my(yv);
        ctx.strokeStyle = th.grid; ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(padL, py); ctx.lineTo(padL + pw, py); ctx.stroke();
        ctx.strokeStyle = th.axis; ctx.beginPath(); ctx.moveTo(padL - 4, py); ctx.lineTo(padL + 2, py); ctx.stroke();
        ctx.textAlign = "right"; ctx.fillText(fmtTick(yv), padL - 7, py + 4);
      }
      for (const xv of niceTicks(tStart, tEndV, niceStep(visW, 6))) {
        const px = mx(xv);
        ctx.strokeStyle = th.grid; ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(px, padT); ctx.lineTo(px, padT + ph); ctx.stroke();
        ctx.strokeStyle = th.axis; ctx.beginPath(); ctx.moveTo(px, padT + ph - 2); ctx.lineTo(px, padT + ph + 4); ctx.stroke();
        ctx.textAlign = "center"; ctx.fillText(fmtTick(xv) + "с", px, H - 8);
      }
      ctx.strokeStyle = th.axis; ctx.lineWidth = 1.6;
      ctx.beginPath(); ctx.moveTo(padL, padT); ctx.lineTo(padL, padT + ph); ctx.lineTo(padL + pw, padT + ph); ctx.stroke();

      ctx.save(); ctx.beginPath(); ctx.rect(padL, padT, pw, ph); ctx.clip();
      if (!pSt.free && Math.abs(sim.yInf) < 1e4) {
        const b = Math.max(0.05 * Math.abs(sim.yInf), 0.02 * Math.max(...(sim.yClosed || sim.yOpen).map(Math.abs), 1));
        ctx.fillStyle = "rgba(16,185,129,0.12)";
        ctx.fillRect(padL, my(sim.yInf + b), pw, my(sim.yInf - b) - my(sim.yInf + b));
      }
      const drawArr = (arr, col, lw) => {
        ctx.strokeStyle = col; ctx.lineWidth = lw; ctx.beginPath(); let st = false;
        for (let i = 0; i < arr.length; i++) {
          const x = mx(sim.times[i]), y = my(Math.max(yMin - yHalf * 6, Math.min(yMax + yHalf * 6, arr[i])));
          if (!st) { ctx.moveTo(x, y); st = true; } else ctx.lineTo(x, y);
        }
        ctx.stroke();
      };
      if (pSt.showOpen) drawArr(sim.yOpen, th.red, 2.2);
      if (pSt.showClosed && sim.yClosed) drawArr(sim.yClosed, th.emerald, 3);
      if (pSt.selIdx !== null) {
        const cx = mx(sim.times[pSt.selIdx]);
        ctx.strokeStyle = th.amber; ctx.setLineDash([5, 4]); ctx.lineWidth = 1.5;
        ctx.beginPath(); ctx.moveTo(cx, padT); ctx.lineTo(cx, padT + ph); ctx.stroke(); ctx.setLineDash([]);
        const dot = (y, col) => { ctx.fillStyle = col; ctx.beginPath(); ctx.arc(cx, my(y), 5, 0, Math.PI * 2); ctx.fill(); };
        if (pSt.showOpen) dot(sim.yOpen[pSt.selIdx], th.red);
        if (pSt.showClosed && sim.yClosed) dot(sim.yClosed[pSt.selIdx], th.emerald);
      }
      ctx.restore();

      readout.textContent = pSt.selIdx !== null
        ? `🎯 t = ${formatNumber(sim.times[pSt.selIdx])}с  |  🔴 ${formatNumber(sim.yOpen[pSt.selIdx])}` + (sim.yClosed ? `  |  🟢 ${formatNumber(sim.yClosed[pSt.selIdx])}` : "")
        : `✋ Тяните график мышкой • Колёсико — зум (×${formatNumber(pSt.xZoom)})`;

      attachSmoothGestures(canvas, {
        isPan: () => pSt.panMode,
        onPan: (dx, dy) => {
          const vw = pSt.tEnd / pSt.xZoom;
          pSt.panT = Math.max(-pSt.tEnd * 0.6, Math.min(pSt.tEnd * 1.1, pSt.panT - (dx / pw) * vw));
          pSt.panY += (dy / ph) * (yMax - yMin);
          drawCurrentTauPlot();
        },
        onPick: (x) => {
          const vw = pSt.tEnd / pSt.xZoom, t = pSt.panT + Math.max(0, Math.min(1, (x - padL) / pw)) * vw;
          pSt.selIdx = Math.max(0, Math.min(sim.times.length - 1, Math.round((t / pSt.tEnd) * (sim.times.length - 1))));
          drawCurrentTauPlot();
        },
        onZoom: (z) => {
          const vw = pSt.tEnd / pSt.xZoom, mid = pSt.panT + vw / 2;
          pSt.xZoom = Math.max(0.4, Math.min(25, pSt.xZoom * z));
          pSt.yZoom = Math.max(0.2, Math.min(25, pSt.yZoom * z));
          const nw = pSt.tEnd / pSt.xZoom;
          pSt.panT = mid - nw / 2;
          drawCurrentTauPlot();
        }
      });
    } else if (pSt.tab === 1) {
      const { openP, zeros, clP } = cache.pz;
      const pts = [
        ...openP.map(p => ({ t: p.re < -1e-6 ? "Полюс A (уст.)" : "Полюс A (неуст.)", v: p, c: p.re < -1e-6 ? th.cyan : th.red })),
        ...zeros.map(z => ({ t: "Ноль W(s)", v: z, c: th.amber })),
        ...clP.map(p => ({ t: "Полюс LQR", v: p, c: th.emerald }))
      ];
      if (!pSt.pzSel && pts.length) pSt.pzSel = pts[0];
      const baseR = Math.max(2.2, Math.max(...pts.map(p => Math.max(Math.abs(p.v.re), Math.abs(p.v.im))), 2) * 1.3);
      const R = Math.max(0.15, baseR / pSt.pzZoom);
      const { ctx, W, H } = prepCanvas(canvas, 310);
      const cx = W / 2, cy = H / 2, sc = Math.min(W, H) * 0.44 / R;
      const px = (re) => cx + (re - pSt.pzRe) * sc, py = (im) => cy - (im - pSt.pzIm) * sc;
      const x0 = px(0), y0 = py(0);

      ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
      const spX = Math.max(0, Math.min(W, x0));
      ctx.fillStyle = "rgba(16,185,129,0.08)"; ctx.fillRect(0, 0, spX, H);
      ctx.fillStyle = "rgba(239,68,68,0.04)"; ctx.fillRect(spX, 0, W - spX, H);

      const step = niceStep(R * 2, 6), xLblY = Math.max(18, Math.min(H - 22, y0)), yLblX = Math.max(6, Math.min(W - 46, x0));
      ctx.font = "11px monospace"; ctx.fillStyle = th.text;
      for (const xv of niceTicks(pSt.pzRe - cx / sc, pSt.pzRe + cx / sc, step)) { const x = px(xv); ctx.strokeStyle = th.grid; ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, H); ctx.stroke(); if (Math.abs(xv) > 1e-9) { ctx.strokeStyle = th.axis; ctx.beginPath(); ctx.moveTo(x, xLblY - 4); ctx.lineTo(x, xLblY + 4); ctx.stroke(); ctx.textAlign = "center"; ctx.fillText(fmtTick(xv), x, xLblY + 16); } }
      for (const yv of niceTicks(pSt.pzIm - cy / sc, pSt.pzIm + cy / sc, step)) { const y = py(yv); ctx.strokeStyle = th.grid; ctx.lineWidth = 1; ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); if (Math.abs(yv) > 1e-9) { ctx.strokeStyle = th.axis; ctx.beginPath(); ctx.moveTo(yLblX - 4, y); ctx.lineTo(yLblX + 4, y); ctx.stroke(); ctx.textAlign = "left"; ctx.fillText(fmtTick(yv) + "i", yLblX + 7, y + 4); } }
      if (pSt.pzDamp) {
        ctx.strokeStyle = "rgba(16,185,129,0.35)"; ctx.setLineDash([5, 5]);
        for (const deg of [45, 60]) { const rad = deg * Math.PI / 180, len = Math.max(W, H) * 2; ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(x0 - Math.cos(rad) * len, y0 - Math.sin(rad) * len); ctx.moveTo(x0, y0); ctx.lineTo(x0 - Math.cos(rad) * len, y0 + Math.sin(rad) * len); ctx.stroke(); }
        ctx.setLineDash([]);
      }
      if (pSt.pzUnit) { ctx.strokeStyle = th.amber; ctx.setLineDash([6, 5]); ctx.lineWidth = 1.4; ctx.beginPath(); ctx.arc(x0, y0, sc, 0, Math.PI * 2); ctx.stroke(); ctx.setLineDash([]); }
      ctx.strokeStyle = th.axis; ctx.lineWidth = 1.8; ctx.beginPath(); ctx.moveTo(0, y0); ctx.lineTo(W, y0); ctx.moveTo(x0, 0); ctx.lineTo(x0, H); ctx.stroke();

      zeros.forEach(z => { ctx.strokeStyle = th.amber; ctx.lineWidth = 2.6; ctx.beginPath(); ctx.arc(px(z.re), py(z.im), 6.5, 0, Math.PI * 2); ctx.stroke(); });
      clP.forEach(p => { ctx.fillStyle = th.emerald; ctx.beginPath(); ctx.arc(px(p.re), py(p.im), 5, 0, Math.PI * 2); ctx.fill(); });
      openP.forEach(p => { const x = px(p.re), y = py(p.im), d = 6.5; ctx.strokeStyle = p.re < -1e-6 ? th.cyan : th.red; ctx.lineWidth = 3; ctx.beginPath(); ctx.moveTo(x - d, y - d); ctx.lineTo(x + d, y + d); ctx.moveTo(x - d, y + d); ctx.lineTo(x + d, y - d); ctx.stroke(); });
      if (pSt.pzSel) {
        const sx = px(pSt.pzSel.v.re), sy = py(pSt.pzSel.v.im);
        ctx.fillStyle = pSt.pzSel.c + "44"; ctx.beginPath(); ctx.arc(sx, sy, 13, 0, Math.PI * 2); ctx.fill();
        const wn = pSt.pzSel.v.abs(), zeta = wn > 1e-9 ? -pSt.pzSel.v.re / wn : 0;
        readout.textContent = `🎯 ${pSt.pzSel.t}: λ = ${pSt.pzSel.v}  |  |λ| = ${formatNumber(wn)}  |  ζ = ${formatNumber(zeta)}`;
      }
      attachSmoothGestures(canvas, {
        isPan: () => pSt.panMode,
        onPan: (dx, dy) => { pSt.pzRe -= dx / sc; pSt.pzIm += dy / sc; drawCurrentTauPlot(); },
        onPick: (x, y) => {
          let best = null, bd = Infinity;
          for (const pt of pts) { const d = Math.hypot(px(pt.v.re) - x, py(pt.v.im) - y); if (d < bd) { bd = d; best = pt; } }
          if (best) { pSt.pzSel = best; drawCurrentTauPlot(); }
        },
        onZoom: (z) => { pSt.pzZoom = Math.max(0.1, Math.min(40, pSt.pzZoom * z)); drawCurrentTauPlot(); }
      });
    } else {
      const fd = cache.freq;
      if (!fd) { readout.textContent = "⚠️ Введите ненулевые A, B и C"; return; }
      const { ctx, W, H } = prepCanvas(canvas, 320);

      if (!pSt.showNyq) {
        const padL = 52, padR = 14, padT = 14, padB = 26, pw = W - padL - padR;
        const midY = (H - padB) / 2 + 4, hTop = midY - padT - 8, top2 = midY + 8, hBot = H - padB - top2;
        const span = (fd.logMax - fd.logMin) / pSt.bodeZoom, lMin = pSt.bodeCenter - span / 2;
        const mx = (lw) => padL + ((lw - lMin) / span) * pw;

        ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
        ctx.font = "11px monospace"; ctx.fillStyle = th.text;
        for (let dec = -4; dec <= 4; dec++) {
          const x = mx(dec);
          if (x >= padL && x <= padL + pw) { ctx.strokeStyle = th.grid; ctx.lineWidth = 1.2; ctx.beginPath(); ctx.moveTo(x, padT); ctx.lineTo(x, H - padB); ctx.stroke(); ctx.textAlign = "center"; ctx.fillText(String(Math.pow(10, dec)), x, H - 6); }
          for (const sub of [2, 3, 5]) { const xs = mx(dec + Math.log10(sub)); if (xs >= padL && xs <= padL + pw) { ctx.strokeStyle = th.grid; ctx.globalAlpha = 0.4; ctx.beginPath(); ctx.moveTo(xs, padT); ctx.lineTo(xs, H - padB); ctx.stroke(); ctx.globalAlpha = 1; } }
        }
        const dbMin = Math.floor(Math.max(-100, Math.min(...fd.magsDb)) / 20) * 20;
        const dbMax = Math.max(dbMin + 20, Math.ceil(Math.min(100, Math.max(...fd.magsDb)) / 20) * 20);
        const mDb = (v) => padT + ((dbMax - Math.max(dbMin, Math.min(dbMax, v))) / (dbMax - dbMin)) * hTop;
        for (const dv of niceTicks(dbMin, dbMax, dbMax - dbMin > 100 ? 40 : 20)) { const py = mDb(dv); ctx.strokeStyle = Math.abs(dv) < 1e-6 ? th.amber : th.grid; ctx.beginPath(); ctx.moveTo(padL, py); ctx.lineTo(padL + pw, py); ctx.stroke(); ctx.textAlign = "right"; ctx.fillText(dv + "дБ", padL - 6, py + 4); }
        const phMin = Math.floor(Math.min(-180, ...fd.phases) / 45) * 45, phMax = Math.ceil(Math.max(0, ...fd.phases) / 45) * 45;
        const mPh = (v) => top2 + ((phMax - Math.max(phMin, Math.min(phMax, v))) / (phMax - phMin)) * hBot;
        for (const pv of niceTicks(phMin, phMax, phMax - phMin > 225 ? 90 : 45)) { const py = mPh(pv); ctx.strokeStyle = Math.abs(pv + 180) < 1e-6 ? th.red : th.grid; ctx.beginPath(); ctx.moveTo(padL, py); ctx.lineTo(padL + pw, py); ctx.stroke(); ctx.textAlign = "right"; ctx.fillText(pv + "°", padL - 6, py + 4); }
        ctx.save(); ctx.beginPath(); ctx.rect(padL, padT, pw, H - padT - padB); ctx.clip();
        ctx.strokeStyle = th.cyan; ctx.lineWidth = 2.6; ctx.beginPath(); fd.omegas.forEach((w, i) => { const x = mx(Math.log10(w)), y = mDb(fd.magsDb[i]); i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y); }); ctx.stroke();
        ctx.strokeStyle = th.purple; ctx.lineWidth = 2.6; ctx.beginPath(); fd.omegas.forEach((w, i) => { const x = mx(Math.log10(w)), y = mPh(fd.phases[i]); i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y); }); ctx.stroke();
        if (pSt.selIdx !== null) {
          const cx = mx(Math.log10(fd.omegas[pSt.selIdx]));
          ctx.strokeStyle = th.amber; ctx.setLineDash([5, 4]); ctx.beginPath(); ctx.moveTo(cx, padT); ctx.lineTo(cx, H - padB); ctx.stroke(); ctx.setLineDash([]);
          ctx.fillStyle = th.cyan; ctx.beginPath(); ctx.arc(cx, mDb(fd.magsDb[pSt.selIdx]), 5, 0, Math.PI * 2); ctx.fill();
          ctx.fillStyle = th.purple; ctx.beginPath(); ctx.arc(cx, mPh(fd.phases[pSt.selIdx]), 5, 0, Math.PI * 2); ctx.fill();
        }
        ctx.restore();
        readout.textContent = pSt.selIdx !== null
          ? `🎯 ω = ${formatNumber(fd.omegas[pSt.selIdx])} рад/с  |  L = ${formatNumber(fd.magsDb[pSt.selIdx])} дБ  |  φ = ${formatNumber(fd.phases[pSt.selIdx])}°`
          : "✋ Тяните Боде влево/вправо • Колёсико — масштаб по ω";
        attachSmoothGestures(canvas, {
          isPan: () => pSt.panMode,
          onPan: (dx) => { pSt.bodeCenter = Math.max(-4, Math.min(4, pSt.bodeCenter - (dx / pw) * span)); drawCurrentTauPlot(); },
          onPick: (x) => { const lw = lMin + Math.max(0, Math.min(1, (x - padL) / pw)) * span; pSt.selIdx = Math.max(0, Math.min(fd.omegas.length - 1, Math.round(((lw - fd.logMin) / (fd.logMax - fd.logMin)) * (fd.omegas.length - 1)))); drawCurrentTauPlot(); },
          onZoom: (z) => { pSt.bodeZoom = Math.max(0.5, Math.min(12, pSt.bodeZoom * z)); drawCurrentTauPlot(); }
        });
      } else {
        const baseR = Math.max(1.6, Math.min(12, Math.max(...fd.wVals.map(z => z.abs()), 1.6)) * 1.2);
        const R = Math.max(0.06, baseR / pSt.nyqZoom), cx = W / 2, cy = H / 2, sc = Math.min(W, H) * 0.44 / R;
        const px = (re) => Math.max(-4000, Math.min(4000, cx + (re - pSt.nyqRe) * sc));
        const py = (im) => Math.max(-4000, Math.min(4000, cy - (im - pSt.nyqIm) * sc));
        const x0 = px(0), y0 = py(0), step = niceStep(R * 2, 6);
        const xLblY = Math.max(18, Math.min(H - 22, y0)), yLblX = Math.max(6, Math.min(W - 46, x0));

        ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
        ctx.font = "11px monospace"; ctx.fillStyle = th.text;
        for (const xv of niceTicks(pSt.nyqRe - cx / sc, pSt.nyqRe + cx / sc, step)) { const x = px(xv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, H); ctx.stroke(); if (Math.abs(xv) > 1e-9) { ctx.textAlign = "center"; ctx.fillText(fmtTick(xv), x, xLblY + 16); } }
        for (const yv of niceTicks(pSt.nyqIm - cy / sc, pSt.nyqIm + cy / sc, step)) { const y = py(yv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); if (Math.abs(yv) > 1e-9) { ctx.textAlign = "left"; ctx.fillText(fmtTick(yv) + "i", yLblX + 7, y + 4); } }
        ctx.strokeStyle = th.amber; ctx.setLineDash([6, 5]); ctx.beginPath(); ctx.arc(x0, y0, sc, 0, Math.PI * 2); ctx.stroke(); ctx.setLineDash([]);
        ctx.strokeStyle = th.axis; ctx.lineWidth = 1.8; ctx.beginPath(); ctx.moveTo(0, y0); ctx.lineTo(W, y0); ctx.moveTo(x0, 0); ctx.lineTo(x0, H); ctx.stroke();

        ctx.strokeStyle = th.cyan; ctx.lineWidth = 2.8; ctx.beginPath(); let st = false;
        fd.wVals.forEach(z => { if (Math.abs(z.re - pSt.nyqRe) > R * 40 && Math.abs(z.im - pSt.nyqIm) > R * 40) return; const x = px(z.re), y = py(z.im); if (!st) { ctx.moveTo(x, y); st = true; } else ctx.lineTo(x, y); }); ctx.stroke();
        ctx.strokeStyle = th.cyan; ctx.globalAlpha = 0.35; ctx.lineWidth = 1.8; ctx.setLineDash([5, 5]); ctx.beginPath(); st = false;
        fd.wVals.forEach(z => { if (Math.abs(z.re - pSt.nyqRe) > R * 40 && Math.abs(z.im - pSt.nyqIm) > R * 40) return; const x = px(z.re), y = py(-z.im); if (!st) { ctx.moveTo(x, y); st = true; } else ctx.lineTo(x, y); }); ctx.stroke(); ctx.setLineDash([]); ctx.globalAlpha = 1;

        ctx.fillStyle = th.red; ctx.beginPath(); ctx.arc(px(-1), py(0), 6, 0, Math.PI * 2); ctx.fill();
        ctx.textAlign = "center"; ctx.fillText("(-1,0)", px(-1), py(0) - 10);
        if (pSt.selIdx !== null) {
          const z = fd.wVals[pSt.selIdx], sx = px(z.re), sy = py(z.im);
          ctx.strokeStyle = th.amber; ctx.lineWidth = 1.4; ctx.setLineDash([5, 4]); ctx.beginPath(); ctx.moveTo(x0, y0); ctx.lineTo(sx, sy); ctx.stroke(); ctx.setLineDash([]);
          ctx.fillStyle = th.amber; ctx.beginPath(); ctx.arc(sx, sy, 6.5, 0, Math.PI * 2); ctx.fill();
          ctx.fillStyle = "#fff"; ctx.beginPath(); ctx.arc(sx, sy, 2.8, 0, Math.PI * 2); ctx.fill();
          const sl = document.getElementById("webNyqSlider"); if (sl && Number(sl.value) !== pSt.selIdx) sl.value = pSt.selIdx;
        }
        readout.textContent = pSt.selIdx !== null
          ? `🎯 ω = ${formatNumber(fd.omegas[pSt.selIdx])}  |  W(jω) = ${fd.wVals[pSt.selIdx]}  |  |W| = ${formatNumber(fd.wVals[pSt.selIdx].abs())}`
          : "✋ Тяните годограф мышкой • Колёсико — зум • Ползунок ω внизу";
        attachSmoothGestures(canvas, {
          isPan: () => pSt.panMode,
          onPan: (dx, dy) => { pSt.nyqRe -= dx / sc; pSt.nyqIm += dy / sc; drawCurrentTauPlot(); },
          onPick: (x, y) => {
            let best = 0, bd = Infinity;
            fd.wVals.forEach((z, i) => { const d = Math.hypot(px(z.re) - x, py(z.im) - y); if (d < bd) { bd = d; best = i; } });
            pSt.selIdx = best; drawCurrentTauPlot();
          },
          onZoom: (z) => { pSt.nyqZoom = Math.max(0.1, Math.min(150, pSt.nyqZoom * z)); drawCurrentTauPlot(); }
        });
      }
    }
  }

  // --- МОДУЛЬ «🧪 ЛАБОРАТОРИЯ ТАУ» (ПОЛНЫЙ PAN + WHEEL-ZOOM НА ВСЕХ 3 ВКЛАДКАХ!) ---
  const labSt = {
    tab: 0, rPhase: 3.2, pPan: false, pCx: 0, pCy: 0, field: true, seeds: [],
    mComp: true, mIdx: 60, mZoom: 1, mCx: 0, mCy: 0,
    noise: 0.08, stab: true, errView: false, oZoom: 1, oPanT: 0, oPanY: 0
  };
  let labCache = { mikh: null, obs: null };
  window._labSt = labSt;

  function computeLabCaches() {
    const matA = getParsedMatrix(0), matB = getParsedMatrix(1), matC = getParsedMatrix(2), n = matA.length;
    const coeffs = window.webCharPolyCoeffs(matA), eigs = math.eigenvalues(matA);
    const wMax = Math.max(2, ...eigs.map(e => e.abs())) * 3.5, cnt = 300;
    const omegas = Array.from({ length: cnt }, (_, i) => wMax * Math.pow(i / (cnt - 1), 2));
    const pts = omegas.map(w => coeffs.reduce((r, c) => r.times(new Complex(0, w)).plus(new Complex(c, 0)), new Complex(0, 0)));
    labCache.mikh = { n, omegas, pts, stable: eigs.every(e => e.re < -1e-7) && pts[0].re > 1e-6 };

    const cRow = Array.from({ length: n }, (_, j) => (matC[0] ? matC[0][j] : (j === 0 ? 1 : 0)));
    const bCol = Array.from({ length: n }, (_, r) => (matB[r] ? matB[r][0] : 0)), hasB = bCol.some(v => Math.abs(v) > 1e-12);
    const maxE = Math.max(1.5, ...eigs.map(e => Math.abs(e.re)));
    const obsPoles = Array.from({ length: n }, (_, i) => new Complex(-(maxE * 1.6 + 1.5 + i * 0.7), 0));
    let lGain = null; try { lGain = math.luenbergerObserver(matA, [cRow], obsPoles); } catch (_) {}
    let kGain = null; if (labSt.stab && hasB) { try { kGain = math.solveLQR(matA, bCol.map(v => [v]), math.identityMatrix(n), [[1]])[1]; } catch (_) {} }
    if (!lGain) { labCache.obs = null; return; }
    const steps = 240, tEnd = 8, dt = tEnd / steps, times = Array.from({ length: steps + 1 }, (_, i) => i * dt);
    let x = Array.from({ length: n }, (_, i) => (i === 0 ? 1 : 0)), xh = Array.from({ length: n }, (_, i) => (i === 0 ? -0.8 : 0));
    const yT = [], yM = [], yE = [];
    let seed = 42; const rnd = () => { seed = (seed * 1664525 + 1013904223) % 4294967296; return (seed / 4294967296) * 2 - 1; };
    for (let k = 0; k <= steps; k++) {
      const yt = x.reduce((s, v, i) => s + cRow[i] * v, 0), yh = xh.reduce((s, v, i) => s + cRow[i] * v, 0);
      const nz = rnd() * labSt.noise; yT.push(yt); yM.push(yt + nz); yE.push(yh);
      if (k < steps) for (let sub = 0; sub < 4; sub++) {
        const h = dt / 4, u = kGain ? Math.max(-1e3, Math.min(1e3, 1 - xh.reduce((s, v, i) => s + kGain[0][i] * v, 0))) : (hasB ? 1 : 0);
        const innov = (x.reduce((s, v, i) => s + cRow[i] * v, 0) + nz) - xh.reduce((s, v, i) => s + cRow[i] * v, 0);
        const nx = x.map((_, i) => x[i] + h * (matA[i].reduce((s, a, j) => s + a * x[j], 0) + bCol[i] * u));
        const nxh = xh.map((_, i) => xh[i] + h * (matA[i].reduce((s, a, j) => s + a * xh[j], 0) + bCol[i] * u + lGain[i][0] * innov));
        x = nx.map(v => Math.max(-1e4, Math.min(1e4, v))); xh = nxh.map(v => Math.max(-1e4, Math.min(1e4, v)));
      }
    }
    labCache.obs = { times, tEnd, yT, yM, yE, errs: yT.map((v, i) => v - yE[i]), lGain };
  }

  window.openWebLabModal = function() {
    labSt.seeds = []; labSt.pCx = 0; labSt.pCy = 0; labSt.mZoom = 1; labSt.mCx = 0; labSt.mCy = 0; labSt.oZoom = 1; labSt.oPanT = 0; labSt.oPanY = 0;
    computeLabCaches(); renderWebLabModal();
  };
  window._lAction = function(fn, recompute = false) { fn(); if (recompute) computeLabCaches(); renderWebLabModal(); };

  function renderWebLabModal() {
    let subCtrl = "", extraHtml = "";
    if (labSt.tab === 0) {
      subCtrl = `<div class="quick-row" style="margin-bottom:6px;">
        <button class="q-chip ${!labSt.pPan?'q-amber':''}" onclick="window._lAction(()=>window._labSt.pPan=false)">👆 Запуск x(t)</button>
        <button class="q-chip ${labSt.pPan?'q-cyan':''}" onclick="window._lAction(()=>window._labSt.pPan=true)">✋ Двигать</button>
        <button class="q-chip" style="flex:0.4;" onclick="window._lAction(()=>window._labSt.rPhase=Math.min(20,window._labSt.rPhase*1.4))">−</button>
        <button class="q-chip q-cyan" style="flex:0.45;" onclick="window._lAction(()=>{window._labSt.rPhase=3.2;window._labSt.pCx=0;window._labSt.pCy=0;})">1:1</button>
        <button class="q-chip" style="flex:0.4;" onclick="window._lAction(()=>window._labSt.rPhase=Math.max(0.6,window._labSt.rPhase/1.4))">+</button>
        <button class="q-chip ${labSt.field?'q-emerald':''}" style="flex:0.75;" onclick="window._lAction(()=>window._labSt.field=!window._labSt.field)">Поле ↗</button>
        <button class="q-chip q-danger" style="flex:0.85;" onclick="window._lAction(()=>window._labSt.seeds=[])">🧹 (${labSt.seeds.length})</button>
      </div>`;
    } else if (labSt.tab === 1) {
      const cnt = labCache.mikh.pts.length;
      subCtrl = `<div class="quick-row" style="margin-bottom:6px;">
        <button class="q-chip ${labSt.mComp?'q-purple':''}" onclick="window._lAction(()=>window._labSt.mComp=true)">Лог-сжатие</button>
        <button class="q-chip ${!labSt.mComp?'q-cyan':''}" onclick="window._lAction(()=>window._labSt.mComp=false)">Линейный</button>
        <button class="q-chip" style="flex:0.4;" onclick="window._lAction(()=>window._labSt.mZoom=Math.max(0.3,window._labSt.mZoom/1.4))">−</button>
        <button class="q-chip q-emerald" style="flex:0.5;" onclick="window._lAction(()=>{window._labSt.mZoom=1;window._labSt.mCx=0;window._labSt.mCy=0;})">1:1</button>
        <button class="q-chip" style="flex:0.4;" onclick="window._lAction(()=>window._labSt.mZoom=Math.min(15,window._labSt.mZoom*1.4))">+</button>
      </div>`;
      extraHtml = `<div style="display:flex;align-items:center;gap:8px;margin-top:8px;">
        <span style="color:var(--amber);font-weight:800;font-size:12px;">ω:</span>
        <input id="webMikhSlider" type="range" min="0" max="${cnt - 1}" value="${labSt.mIdx}" style="flex:1;cursor:pointer;"/>
      </div>`;
    } else {
      subCtrl = `<div class="quick-row" style="margin-bottom:6px;">
        <button class="q-chip ${labSt.noise===0?'q-cyan':''}" onclick="window._lAction(()=>window._labSt.noise=0,true)">Шум 0%</button>
        <button class="q-chip ${labSt.noise===0.08?'q-amber':''}" onclick="window._lAction(()=>window._labSt.noise=0.08,true)">Шум 8%</button>
        <button class="q-chip ${labSt.noise===0.2?'q-danger':''}" style="flex:1;" onclick="window._lAction(()=>window._labSt.noise=0.2,true)">Шум 20%</button>
        <button class="q-chip ${labSt.stab?'q-emerald':''}" onclick="window._lAction(()=>window._labSt.stab=!window._labSt.stab,true)">${labSt.stab?'🔒 LQR':'🔓 Разомкн.'}</button>
        <button class="q-chip q-purple" onclick="window._lAction(()=>window._labSt.errView=!window._labSt.errView)">${labSt.errView?'📉 Ошибка':'📈 y и ŷ'}</button>
        <button class="q-chip q-cyan" style="flex:0.5;" onclick="window._lAction(()=>{window._labSt.oZoom=1;window._labSt.oPanT=0;window._labSt.oPanY=0;})">1:1</button>
      </div>`;
      if (labCache.obs) {
        extraHtml = `<div class="plot-info-bar" style="margin-top:8px;font-weight:500;">Матрица наблюдателя L = [ ${labCache.obs.lGain.map(r => formatNumber(r[0])).join(", ")} ]ᵀ</div>`;
      }
    }

    openWideModal("Лаборатория ТАУ", `
      <div class="quick-row" style="margin-top:0;margin-bottom:8px;">
        <button class="q-chip ${labSt.tab===0?'q-cyan':''}" onclick="window._lAction(()=>window._labSt.tab=0)">🌀 Фазовый 2×2</button>
        <button class="q-chip ${labSt.tab===1?'q-purple':''}" onclick="window._lAction(()=>window._labSt.tab=1)">🐌 Михайлов</button>
        <button class="q-chip ${labSt.tab===2?'q-amber':''}" onclick="window._lAction(()=>window._labSt.tab=2)">📡 Наблюдатель</button>
      </div>
      <div class="plot-info-bar" id="webLabHeader"></div>
      ${subCtrl}
      <div class="plot-canvas-wrap"><canvas id="webLabCanvas"></canvas></div>
      ${extraHtml}`,
      `<button class="small-btn" onclick="closeModal()">Закрыть</button>`
    );

    const mikhSl = document.getElementById("webMikhSlider");
    if (mikhSl) {
      mikhSl.addEventListener("input", () => {
        labSt.mIdx = Number(mikhSl.value);
        drawLabCanvas();
      });
    }
    drawLabCanvas();
  }

  function drawLabCanvas() {
    const canvas = document.getElementById("webLabCanvas"), hdr = document.getElementById("webLabHeader");
    if (!canvas) return;
    const th = getPlotTheme(), matA = getParsedMatrix(0);

    if (labSt.tab === 0) {
      const a11 = matA[0][0], a12 = matA[0][1], a21 = matA[1][0], a22 = matA[1][1];
      const tr = a11 + a22, det = a11 * a22 - a12 * a21, disc = tr * tr - 4 * det;
      const typeTxt = Math.abs(det) < 1e-8 ? "Вырожденная (det=0)" : det < 0 ? "Седло (неустойчива)" : disc < -1e-7 ? (Math.abs(tr) < 1e-6 ? "Центр" : tr < 0 ? "Устойчивый фокус" : "Неустойчивый фокус") : (tr < 0 ? "Устойчивый узел" : "Неустойчивый узел");
      hdr.textContent = `🌀 ${typeTxt}  •  Tr=${formatNumber(tr)}, det=${formatNumber(det)}  •  Колёсико — зум`;

      const { ctx, W, H } = prepCanvas(canvas, 310);
      const cx = W / 2, cy = H / 2, sc = Math.min(W, H) * 0.44 / labSt.rPhase;
      const px = (x) => cx + (x - labSt.pCx) * sc, py = (y) => cy - (y - labSt.pCy) * sc;
      const x0 = px(0), y0 = py(0);
      ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
      ctx.font = "11px monospace"; ctx.fillStyle = th.text;
      const step = niceStep(labSt.rPhase * 2, 6), xLblY = Math.max(18, Math.min(H - 22, y0)), yLblX = Math.max(6, Math.min(W - 40, x0));
      for (const xv of niceTicks(labSt.pCx - cx / sc, labSt.pCx + cx / sc, step)) { const x = px(xv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, H); ctx.stroke(); if (Math.abs(xv) > 1e-9) { ctx.textAlign = "center"; ctx.fillText(fmtTick(xv), x, xLblY + 16); } }
      for (const yv of niceTicks(labSt.pCy - cy / sc, labSt.pCy + cy / sc, step)) { const y = py(yv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(W, y); ctx.stroke(); if (Math.abs(yv) > 1e-9) { ctx.textAlign = "left"; ctx.fillText(fmtTick(yv), yLblX + 7, y + 4); } }
      ctx.strokeStyle = th.axis; ctx.lineWidth = 1.6; ctx.beginPath(); ctx.moveTo(0, y0); ctx.lineTo(W, y0); ctx.moveTo(x0, 0); ctx.lineTo(x0, H); ctx.stroke();

      if (labSt.field) {
        ctx.strokeStyle = th.axis; ctx.globalAlpha = 0.45; ctx.lineWidth = 1.3;
        for (let ix = 0; ix < 11; ix++) for (let iy = 0; iy < 9; iy++) {
          const gx = (labSt.pCx - cx / sc) + (2 * cx / sc) * (ix + 0.5) / 11;
          const gy = (labSt.pCy - cy / sc) + (2 * cy / sc) * (iy + 0.5) / 9;
          const dx = a11 * gx + a12 * gy, dy = a21 * gx + a22 * gy, nm = Math.hypot(dx, dy);
          if (nm < 1e-9) continue;
          const ux = dx / nm, uy = -dy / nm, sx = px(gx) - ux * 6, sy = py(gy) - uy * 6, ex = px(gx) + ux * 7, ey = py(gy) + uy * 7;
          ctx.beginPath(); ctx.moveTo(sx, sy); ctx.lineTo(ex, ey);
          ctx.moveTo(ex, ey); ctx.lineTo(ex - ux * 4 - uy * 2.5, ey - uy * 4 + ux * 2.5);
          ctx.moveTo(ex, ey); ctx.lineTo(ex - ux * 4 + uy * 2.5, ey - uy * 4 - ux * 2.5); ctx.stroke();
        }
        ctx.globalAlpha = 1;
      }

      if (disc >= -1e-6) {
        const l1 = (tr + Math.sqrt(Math.max(0, disc))) / 2, l2 = (tr - Math.sqrt(Math.max(0, disc))) / 2;
        [l1, l2].forEach((lam, idx) => {
          let vx = Math.abs(a12) >= Math.abs(a11 - lam) ? a12 : lam - a22;
          let vy = Math.abs(a12) >= Math.abs(a11 - lam) ? lam - a11 : a21;
          const l = Math.hypot(vx, vy); if (l < 1e-9) return;
          vx /= l; vy /= l; const len = Math.max(W, H) * 2;
          ctx.strokeStyle = idx === 0 ? th.purple : th.amber; ctx.setLineDash([7, 5]); ctx.lineWidth = 1.6;
          ctx.beginPath(); ctx.moveTo(x0 - vx * len, y0 + vy * len); ctx.lineTo(x0 + vx * len, y0 - vy * len); ctx.stroke(); ctx.setLineDash([]);
        });
      }

      const traceOrb = (sx0, sy0, col, lw, isUser) => {
        const dt = Math.min(0.04, Math.max(0.005, 0.04 / Math.max(1, Math.hypot(a11, a12) + Math.hypot(a21, a22))));
        for (const sgn of [-1, 1]) {
          ctx.strokeStyle = col; ctx.globalAlpha = sgn === 1 ? 1 : 0.35; ctx.lineWidth = lw; ctx.beginPath();
          let x = sx0, y = sy0; ctx.moveTo(px(x), py(y));
          for (let k = 0; k < 220; k++) {
            const h = dt * sgn, k1x = a11*x + a12*y, k1y = a21*x + a22*y;
            const k2x = a11*(x+0.5*h*k1x) + a12*(y+0.5*h*k1y), k2y = a21*(x+0.5*h*k1x) + a22*(y+0.5*h*k1y);
            x += h * k2x; y += h * k2y;
            if (!Number.isFinite(x) || Math.hypot(x - labSt.pCx, y - labSt.pCy) > labSt.rPhase * 4.5) break;
            ctx.lineTo(px(x), py(y));
          }
          ctx.stroke();
        }
        ctx.globalAlpha = 1;
        if (isUser) { ctx.fillStyle = th.amber; ctx.beginPath(); ctx.arc(px(sx0), py(sy0), 5.5, 0, Math.PI * 2); ctx.fill(); }
      };
      for (let k = 0; k < 8; k++) { const ang = k * Math.PI / 4 + 0.15; traceOrb(2.2 * Math.cos(ang), 2.2 * Math.sin(ang), th.cyan, 1.8, false); }
      labSt.seeds.forEach(([sx, sy]) => traceOrb(sx, sy, th.amber, 2.8, true));
      ctx.fillStyle = th.emerald; ctx.beginPath(); ctx.arc(x0, y0, 5, 0, Math.PI * 2); ctx.fill();

      attachSmoothGestures(canvas, {
        isPan: () => labSt.pPan,
        onPan: (dx, dy) => { labSt.pCx -= dx / sc; labSt.pCy += dy / sc; drawLabCanvas(); },
        onPick: (x, y) => {
          const nx = labSt.pCx + (x - cx) / sc, ny = labSt.pCy + (cy - y) / sc;
          const last = labSt.seeds[labSt.seeds.length - 1];
          if (!last || Math.hypot(last[0] - nx, last[1] - ny) > labSt.rPhase * 0.12) {
            labSt.seeds.push([nx, ny]); if (labSt.seeds.length > 16) labSt.seeds.shift();
            drawLabCanvas();
          }
        },
        onZoom: (z) => { labSt.rPhase = Math.max(0.6, Math.min(20, labSt.rPhase / z)); drawLabCanvas(); }
      });
    } else if (labSt.tab === 1) {
      const { n, omegas, pts, stable } = labCache.mikh;
      const idx = Math.min(pts.length - 1, Math.max(0, labSt.mIdx)), curPt = pts[idx];
      hdr.textContent = `${stable ? "✅ Михайлов ВЫПОЛНЕН (Устойчива)" : "❌ Михайлов НАРУШЕН (Неустойчива)"}  •  n=${n} (${n*90}°)  •  ω=${formatNumber(omegas[idx])}: ${curPt}`;

      const { ctx, W, H } = prepCanvas(canvas, 290);
      const cx = W / 2 + labSt.mCx, cy = H / 2 + labSt.mCy, rMaxPx = Math.min(W, H) * 0.43 * labSt.mZoom;
      const baseS = Math.max(1, Math.abs(pts[0].re)), maxLog = Math.log(1 + Math.max(...pts.map(z => z.abs())) / baseS);
      const maxLin = Math.max(1, ...pts.slice(0, Math.floor(pts.length * 0.65)).map(z => z.abs()));
      const mapP = (z) => {
        const r = z.abs(); if (r < 1e-12) return [cx, cy];
        const nr = labSt.mComp ? Math.log(1 + r / baseS) / Math.max(1e-6, maxLog) : Math.min(3, r / maxLin);
        const a = Math.atan2(z.im, z.re);
        return [cx + nr * rMaxPx * Math.cos(a), cy - nr * rMaxPx * Math.sin(a)];
      };
      ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
      ctx.strokeStyle = th.grid; ctx.setLineDash([5, 5]);
      ctx.beginPath(); ctx.arc(cx, cy, rMaxPx * 0.5, 0, Math.PI * 2); ctx.arc(cx, cy, rMaxPx, 0, Math.PI * 2); ctx.stroke(); ctx.setLineDash([]);
      ctx.strokeStyle = th.axis; ctx.lineWidth = 1.6; ctx.beginPath(); ctx.moveTo(0, cy); ctx.lineTo(W, cy); ctx.moveTo(cx, 0); ctx.lineTo(cx, H); ctx.stroke();
      ctx.font = "12px monospace"; ctx.fillStyle = th.text; ctx.textAlign = "center";
      ctx.fillText("I", cx + rMaxPx * 0.7, cy - rMaxPx * 0.65); ctx.fillText("II", cx - rMaxPx * 0.7, cy - rMaxPx * 0.65);
      ctx.fillText("III", cx - rMaxPx * 0.7, cy + rMaxPx * 0.75); ctx.fillText("IV", cx + rMaxPx * 0.7, cy + rMaxPx * 0.75);

      ctx.strokeStyle = th.purple; ctx.lineWidth = 3; ctx.beginPath();
      pts.forEach((z, i) => { const [x, y] = mapP(z); i === 0 ? ctx.moveTo(x, y) : ctx.lineTo(x, y); }); ctx.stroke();
      const [sx, sy] = mapP(curPt), [x0, y0] = mapP(pts[0]);
      ctx.strokeStyle = th.amber; ctx.lineWidth = 1.4; ctx.setLineDash([5, 4]); ctx.beginPath(); ctx.moveTo(cx, cy); ctx.lineTo(sx, sy); ctx.stroke(); ctx.setLineDash([]);
      ctx.fillStyle = th.emerald; ctx.beginPath(); ctx.arc(x0, y0, 5.5, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = th.red; ctx.beginPath(); ctx.arc(cx, cy, 4.5, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = th.amber; ctx.beginPath(); ctx.arc(sx, sy, 6.5, 0, Math.PI * 2); ctx.fill();
      ctx.fillStyle = "#fff"; ctx.beginPath(); ctx.arc(sx, sy, 2.6, 0, Math.PI * 2); ctx.fill();

      attachSmoothGestures(canvas, {
        isPan: () => true,
        onPan: (dx, dy) => { labSt.mCx += dx; labSt.mCy += dy; drawLabCanvas(); },
        onPick: () => {},
        onZoom: (z) => { labSt.mZoom = Math.max(0.3, Math.min(15, labSt.mZoom * z)); drawLabCanvas(); }
      });
    } else {
      const ob = labCache.obs;
      if (!ob) { hdr.textContent = "⚠️ Система (A, C) не полностью наблюдаема — введите ненулевую C"; return; }
      const { ctx, W, H } = prepCanvas(canvas, 275);
      const padL = 50, padR = 14, padT = 14, padB = 28, pw = W - padL - padR, ph = H - padT - padB;
      const allV = labSt.errView ? [...ob.errs, 0] : [...ob.yT, ...ob.yE, ...ob.yM, 0];
      let rMin = Math.max(-50, Math.min(...allV)), rMax = Math.min(50, Math.max(...allV));
      if (Math.abs(rMax - rMin) < 0.2) { rMin -= 0.5; rMax += 0.5; }
      const visW = ob.tEnd / labSt.oZoom, tStart = labSt.oPanT, tEndV = tStart + visW;
      const yHalf = ((rMax - rMin) / 2) * 1.15 / labSt.oZoom, yMid = (rMin + rMax) / 2 + labSt.oPanY;
      const yMin = yMid - yHalf, yMax = yMid + yHalf;
      const mx = (t) => padL + ((t - tStart) / visW) * pw, my = (y) => padT + ((yMax - Math.max(yMin - yHalf * 4, Math.min(yMax + yHalf * 4, y))) / (yMax - yMin)) * ph;

      ctx.fillStyle = th.bg; ctx.fillRect(0, 0, W, H);
      ctx.font = "11px monospace"; ctx.fillStyle = th.text;
      for (const yv of niceTicks(yMin, yMax, niceStep(yMax - yMin, 5))) { const py = my(yv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(padL, py); ctx.lineTo(padL + pw, py); ctx.stroke(); ctx.textAlign = "right"; ctx.fillText(fmtTick(yv), padL - 6, py + 4); }
      for (const xv of niceTicks(tStart, tEndV, niceStep(visW, 5))) { const px = mx(xv); ctx.strokeStyle = th.grid; ctx.beginPath(); ctx.moveTo(px, padT); ctx.lineTo(px, padT + ph); ctx.stroke(); ctx.textAlign = "center"; ctx.fillText(fmtTick(xv) + "с", px, H - 6); }
      ctx.strokeStyle = th.axis; ctx.lineWidth = 1.6; ctx.beginPath(); ctx.moveTo(padL, padT); ctx.lineTo(padL, padT + ph); ctx.lineTo(padL + pw, padT + ph); ctx.stroke();

      ctx.save(); ctx.beginPath(); ctx.rect(padL, padT, pw, ph); ctx.clip();
      if (labSt.errView) {
        ctx.strokeStyle = th.red; ctx.lineWidth = 2.8; ctx.beginPath();
        ob.errs.forEach((v, i) => i === 0 ? ctx.moveTo(mx(ob.times[i]), my(v)) : ctx.lineTo(mx(ob.times[i]), my(v))); ctx.stroke();
      } else {
        if (labSt.noise > 0) { ctx.fillStyle = th.text; ctx.globalAlpha = 0.55; for (let i = 0; i < ob.yM.length; i += 2) { ctx.beginPath(); ctx.arc(mx(ob.times[i]), my(ob.yM[i]), 2.5, 0, Math.PI * 2); ctx.fill(); } ctx.globalAlpha = 1; }
        ctx.strokeStyle = th.cyan; ctx.lineWidth = 3; ctx.beginPath(); ob.yT.forEach((v, i) => i === 0 ? ctx.moveTo(mx(ob.times[i]), my(v)) : ctx.lineTo(mx(ob.times[i]), my(v))); ctx.stroke();
        ctx.strokeStyle = th.amber; ctx.lineWidth = 2.5; ctx.setLineDash([7, 4]); ctx.beginPath(); ob.yE.forEach((v, i) => i === 0 ? ctx.moveTo(mx(ob.times[i]), my(v)) : ctx.lineTo(mx(ob.times[i]), my(v))); ctx.stroke(); ctx.setLineDash([]);
      }
      ctx.restore();
      hdr.textContent = labSt.errView ? "🔴 Ошибка наблюдения e(t) = y(t) − ŷ(t) • Колёсико — зум" : "🔵 Истинное y(t)   🟠 Оценка ŷ(t)   ⚪ Шум • Тяните мышкой";

      attachSmoothGestures(canvas, {
        isPan: () => true,
        onPan: (dx, dy) => { labSt.oPanT -= (dx / pw) * visW; labSt.oPanY += (dy / ph) * (yMax - yMin); drawLabCanvas(); },
        onPick: () => {},
        onZoom: (z) => { const mid = labSt.oPanT + visW / 2; labSt.oZoom = Math.max(0.5, Math.min(15, labSt.oZoom * z)); labSt.oPanT = mid - (ob.tEnd / labSt.oZoom) / 2; drawLabCanvas(); }
      });
    }
  }

  const _prevRenderOps = renderOperationsPanel;
  renderOperationsPanel = function() {
    _prevRenderOps();
    if (state.mainTab === 1) {
      const panel = document.getElementById("operationsPanel");
      if (panel && !document.getElementById("webPlotsBtnRow")) {
        const div = document.createElement("div");
        div.id = "webPlotsBtnRow";
        div.innerHTML = `
          <div class="sec-header" style="margin-top:10px;">Графики, Лаборатория и Структурные схемы</div>
          <div class="btn-row">
            <button class="op-btn purple" onclick="openWebTauPlotsModal()">📈 Графики ТАУ: y(t), Полюса, Боде / Найквист</button>
          </div>
          <div class="btn-row">
            <button class="op-btn" onclick="openWebLabModal()">🧪 Лаборатория: Фазовый портрет, Михайлов, Наблюдатель</button>
          </div>`;
        panel.appendChild(div);
      }
    }
  };
  renderAll();
})();