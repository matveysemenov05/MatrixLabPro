// Полная автопроверка всех вычислительных модулей веб-версии MatrixLabPro
const fs = require('fs');
const path = require('path');
const vm = require('vm');

const noop = () => ({
  className: '', style: {}, textContent: '', innerHTML: '',
  appendChild() {}, insertBefore() {}, setAttribute() {}, addEventListener() {},
  classList: { add() {}, remove() {}, toggle() { return false; } }
});

const sandbox = {
  console, Math, Number, Array, Object, String, Boolean, RegExp, Error, JSON, Set, Map, isFinite, parseInt, parseFloat,
  localStorage: { getItem: () => null, setItem() {} },
  navigator: {},
  matchMedia: () => ({ matches: false }),
  document: { getElementById: () => noop(), querySelector: () => noop(), createElement: () => noop(), head: noop(), body: noop() },
  setTimeout, clearTimeout
};
sandbox.window = sandbox;
vm.createContext(sandbox);

const webDir = __dirname;
for (const file of ['math.js', 'app.js', 'web_plots.js', 'web_tools.js']) {
  vm.runInContext(fs.readFileSync(path.join(webDir, file), 'utf8'), sandbox, { filename: file });
}

vm.runInContext(`
let passed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
    console.log('PASS:', name);
  } catch (e) {
    console.error('FAIL:', name, '->', e.message || e);
    process.exitCode = 1;
  }
}
function assert(cond, msg) { if (!cond) throw new Error(msg || 'Assertion failed'); }
function assertClose(a, b, tol = 1e-5, msg = '') {
  if (!Number.isFinite(a) || Math.abs(a - b) > tol) throw new Error((msg ? msg + ': ' : '') + 'expected ' + b + ', got ' + a);
}
function assertMatClose(exp, act, tol = 1e-5) {
  assert(exp.length === act.length && exp[0].length === act[0].length, 'Matrix size mismatch');
  for (let i = 0; i < exp.length; i++)
    for (let j = 0; j < exp[0].length; j++)
      assertClose(act[i][j], exp[i][j], tol, '[' + i + '][' + j + ']');
}
function assertPolesMatch(exp, act, tol = 1e-3) {
  assert(exp.length === act.length, 'Pole count mismatch');
  const pool = [...act];
  for (const ep of exp) {
    let best = 0, bestD = Infinity;
    pool.forEach((p, idx) => { const d = p.minus(ep).abs(); if (d < bestD) { bestD = d; best = idx; } });
    assert(bestD <= tol, 'Missing pole ' + ep + ' (closest dist=' + bestD + ')');
    pool.splice(best, 1);
  }
}

test('1. Арифметика, A+B*C, det, inv, rank, trace, нормы, векторы', () => {
  const A = [[1, 2], [3, 4]], B = [[5, -1], [2, 3]];
  assertMatClose([[6, 1], [5, 7]], math.add(A, B));
  assertMatClose([[-4, 3], [1, 1]], math.subtract(A, B));
  assertMatClose([[9, 5], [23, 9]], math.multiply(A, B));
  assertMatClose([[7, 7], [0, 2]], math.add(A, math.multiply([[2, 0, 1], [1, 3, -1]], [[1, 2], [0, -1], [4, 1]])));
  assertClose(math.determinant(A), -2, 1e-9);
  assertClose(math.trace(A), 5, 1e-9);
  assertClose(math.norm(A), Math.sqrt(30), 1e-9);
  assert(math.spectralNorm(A) > 5.46 && math.spectralNorm(A) < 5.47);
  assertMatClose(math.identityMatrix(2), math.multiply(A, math.inverse(A)), 1e-8);
  assert(math.rank([[1, 2, 3], [2, 4, 6], [-1, -2, -3]]) === 1);
  assert(math.inverse([[1, 2], [2, 4]]) === null);
  assertClose(math.dotProduct([[1, 2, 3]], [[4, -5, 6]]), 12, 1e-9);
  assertMatClose([[27, 6, -13]], math.crossProduct([[1, 2, 3]], [[4, -5, 6]]));
});

test('2. СЛАУ (единственное, ФСР, несовместная), формулы и полином P(A)', () => {
  const r1 = solveLinearSystemFullReport([[2, 1], [1, -1]], [[5], [1]]);
  assert(r1.report.includes('ЕДИНСТВЕННОЕ'));
  assertMatClose([[2], [1]], r1.solMat);

  const r2 = solveLinearSystemFullReport([[1, 2], [2, 4]], [[3], [6]]);
  assert(r2.report.includes('ФСР') && r2.solMat !== null);

  const r3 = solveLinearSystemFullReport([[1, 2], [2, 4]], [[3], [5]]);
  assert(r3.report.includes('НЕСОВМЕСТНА') && r3.solMat === null);

  const A = [[2, 1], [1, 3]], B = [[1, 0], [2, -1]], C = [[0, 1], [1, 0]];
  assertMatClose(evaluateMatrixPolynomial(A, [2, -3, 5]), evaluateMatrixFormula('2*A^2 - 3*A + 5*I', A, B, C));
  assertMatClose([[0, 0], [0, 0]], evaluateMatrixPolynomial(A, [1, -5, 5]));
  assertMatClose(math.identityMatrix(2), evaluateMatrixFormula('A * inv(A)', A, B, C));
});

test('3. Спектр, собственные/присоед. векторы, ЖНФ и РЖНФ', () => {
  const rot = [[0, -2], [2, 0]];
  assertPolesMatch([new Complex(0, 2), new Complex(0, -2)], math.eigenvalues(rot), 1e-5);
  const [, rjGrid] = math.realJordanForm(rot);
  assert(rjGrid.length === 2);

  const j3 = [[2, 1, 0], [0, 2, 1], [0, 0, 2]];
  const e3 = math.eigenvalues(j3);
  assertPolesMatch([new Complex(2), new Complex(2), new Complex(2)], e3, 1e-3);
  const v3 = math.eigenvectorsWithDetails(j3, e3);
  assert(v3.length === 3 && v3.some(v => v.isAssociated));
  const [, jnfGrid] = math.jordanForm(j3);
  assert(jnfGrid.length === 3);
});

test('4. Высшие матричные функции: A^k, e^A, ln(A), √A, sin(A), cos(A)', () => {
  const A = [[0.6, 0.2], [-0.1, 0.8]];
  assertMatClose(math.multiply(math.multiply(A, A), A), math.matrixPower(A, 3), 1e-8);
  assertMatClose(math.identityMatrix(2), math.multiply(math.matrixPower(A, 2), math.matrixPower(A, -2)), 1e-7);

  const expA = math.matrixExponential(A);
  const expNegA = math.matrixExponential(math.multiplyScalar(A, -1));
  assertMatClose(math.identityMatrix(2), math.multiply(expA, expNegA), 1e-7);
  assertClose(math.determinant(expA), Math.exp(math.trace(A)), 1e-6);

  assertMatClose(A, math.matrixLog(expA), 1e-5);
  const sqA = math.matrixSqrt(A);
  assertMatClose(A, math.multiply(sqA, sqA), 1e-6);

  const [sinA, cosA] = math.matrixTrig(A);
  assertMatClose(math.identityMatrix(2), math.add(math.multiply(sinA, sinA), math.multiply(cosA, cosA)), 1e-7);
});

test('5. ТАУ: Фробениус, Аккерман (3 способа, SISO+MIMO), Люенбергер', () => {
  const A = [[1, 2, 0], [0, -1, 1], [2, 0, 3]], B = [[0], [0], [1]], C = [[1, 0, 0]];
  const [aT, bT, T] = math.frobeniusForm(A, B);
  const Tinv = math.inverse(T);
  assertMatClose(aT, math.multiply(math.multiply(Tinv, A), T), 1e-6);
  assertMatClose(bT, math.multiply(Tinv, B), 1e-6);

  const desK = [new Complex(-1), new Complex(-2, 1), new Complex(-2, -1)];
  for (const m of [0, 1, 2]) {
    const { kMat } = buildAckermannFormulaReport(A, B, desK, m);
    assertPolesMatch(desK, math.eigenvalues(math.subtract(A, math.multiply(B, kMat))), 1e-3);
  }

  const desL = [new Complex(-3), new Complex(-4, 2), new Complex(-4, -2)];
  const L = math.luenbergerObserver(A, C, desL);
  assertPolesMatch(desL, math.eigenvalues(math.subtract(A, math.multiply(L, C))), 1e-3);
});

test('6. ТАУ: Непрерывный LQR (CARE) и Дискретный LQR (DARE)', () => {
  const A = [[0, 1], [0, 0]], B = [[0], [1]], Q = [[1, 0], [0, 1]], R = [[1]];
  const [P, K] = math.solveLQR(A, B, Q, R);
  const AT = math.transpose(A), BT = math.transpose(B), Rinv = math.inverse(R);
  const resCare = math.add(math.subtract(math.add(math.multiply(AT, P), math.multiply(P, A)),
    math.multiply(math.multiply(math.multiply(math.multiply(P, B), Rinv), BT), P)), Q);
  assert(math.norm(resCare) < 1e-6, 'CARE residual=' + math.norm(resCare));
  assert(math.eigenvalues(math.subtract(A, math.multiply(B, K))).every(p => p.re < -1e-6));

  const dare = solveDiscreteLQR([[1, 1], [0, 1]], [[0.5], [1]], Q, R);
  assert(dare.relativeResidual < 1e-9 && dare.spectralRadius < 1);
});

test('7. ТАУ: Преобразование W(s) ⇄ (A, B, C) и Калман', () => {
  const ss = webTfToSs([0, 0, 2, 5], [1, 6, 11, 6]);
  assert(ss.n === 3);
  const tf = webSsToTf(ss.aCtrl, ss.bCtrl, ss.cCtrl);
  assertMatClose([[1, 6, 11, 6]], [tf.denCoeffs], 1e-5);
  assertMatClose([[0, 2, 5]], [tf.numCoeffs], 1e-5);

  const kalmanRep = math.fullBlockDiagramAnalysis([[-2, 1], [0, -3]], [[0], [1]], [[1, 0]]);
  assert(kalmanRep.includes('УПРАВЛЯЕМОСТИ') && kalmanRep.includes('НАБЛЮДАЕМОСТИ'));
});

console.log('\\nИТОГО ПРОЙДЕНО ТЕСТОВ:', passed, '/ 7');
`, sandbox);
