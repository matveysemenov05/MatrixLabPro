package com.example.matrixlabpro

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round

// ============================================================================
// 1. ВЫЧИСЛЕНИЕ ПОЛИНОМА ОТ МАТРИЧНОГО АРГУМЕНТА P(A) (СХЕМА ГОРНЕРА)
// ============================================================================
fun evaluateMatrixPolynomial(
    math: MatrixMath,
    mat: Array<DoubleArray>,
    coeffsHighToLow: DoubleArray
): Array<DoubleArray> {
    val n = mat.size
    require(n > 0 && mat.all { it.size == n }) { "Полином определён только для квадратных матриц!" }
    require(coeffsHighToLow.isNotEmpty()) { "Введите хотя бы один коэффициент полинома" }
    val id = math.identityMatrix(n)
    var res = math.multiplyScalar(id, coeffsHighToLow[0])
    for (i in 1 until coeffsHighToLow.size) {
        val prod = math.multiply(res, mat) ?: throw ArithmeticException("Переполнение при вычислении P(A)")
        res = math.add(prod, math.multiplyScalar(id, coeffsHighToLow[i]))
            ?: throw ArithmeticException("Ошибка сложения в схеме Горнера")
    }
    return res
}

@Composable
fun MatrixPolynomialDialog(
    math: MatrixMath,
    activeName: String,
    activeData: List<List<String>>,
    onDismiss: () -> Unit,
    onResult: (title: String, report: String, mat: Array<DoubleArray>) -> Unit
) {
    var coeffInput by remember { mutableStateOf("2, -3, 5") }
    val coeffs = remember(coeffInput) {
        val parts = coeffInput.replace('−', '-').replace('–', '-')
            .split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
        if (parts.isEmpty()) doubleArrayOf(0.0) else DoubleArray(parts.size) { parseSmartCell(parts[it]) ?: 0.0 }
    }
    val previewFormula = remember(coeffs, activeName) {
        val deg = coeffs.size - 1
        val terms = mutableListOf<String>()
        coeffs.forEachIndexed { i, v ->
            val p = deg - i
            if (abs(v) < 1e-9) return@forEachIndexed
            val sgn = when {
                v < 0 && terms.isNotEmpty() -> " − "
                v < 0 -> "−"
                terms.isNotEmpty() -> " + "
                else -> ""
            }
            val mag = formatSymbolic(abs(v))
            val term = when (p) {
                0 -> "${mag}·I"
                1 -> if (mag == "1") activeName else "${mag}·$activeName"
                else -> if (mag == "1") "$activeName${toSuperscript(p.toString())}" else "${mag}·$activeName${toSuperscript(p.toString())}"
            }
            terms.add(sgn + term)
        }
        "P($activeName) = " + (if (terms.isEmpty()) "0" else terms.joinToString(""))
    }

    val fieldBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0A1120)
    val borderCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Полином от матрицы P($activeName)", color = TextWhite, fontSize = 17.5.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Введите коэффициенты от старшей степени к младшей (через запятую или пробел):", color = TextDim, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(fieldBg)
                        .border(1.2.dp, AccentCyan, RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    BasicTextField(
                        value = coeffInput,
                        onValueChange = { coeffInput = it },
                        textStyle = TextStyle(color = TextWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                        singleLine = true,
                        cursorBrush = SolidColor(AccentCyan),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(fieldBg)
                        .border(1.dp, borderCol, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(previewFormula, color = AccentEmerald, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val m = parse(activeData)
                    val res = evaluateMatrixPolynomial(math, m, coeffs)
                    val rep = buildString {
                        appendLine("ВЫЧИСЛЕНИЕ ПОЛИНОМА ОТ МАТРИЦЫ (СХЕМА ГОРНЕРА):")
                        appendLine(previewFormula)
                        appendLine("Степень полинома: d = ${coeffs.size - 1}")
                        appendLine("════════════════════════════════")
                        appendLine("Результат P($activeName) (${res.size}×${res[0].size}):")
                        append(formatMatrixAligned(res, false))
                    }
                    onResult("Полином $previewFormula", rep, res)
                    onDismiss()
                } catch (e: Exception) {
                    onResult("Ошибка P($activeName)", e.message ?: "Ошибка вычисления полинома", arrayOf(doubleArrayOf(0.0)))
                }
            }) { Text("Вычислить", color = AccentCyan, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextDim) } },
        containerColor = CardDark
    )
}

// ============================================================================
// 2. ДИСКРЕТНОЕ LQR-УПРАВЛЕНИЕ (DARE — АЛГОРИТМ УДВОЕНИЯ SDA)
// ============================================================================
data class DiscreteLqrResult(
    val pMat: Array<DoubleArray>,
    val kMat: Array<DoubleArray>,
    val closedLoop: Array<DoubleArray>,
    val closedPoles: List<Complex>,
    val spectralRadius: Double,
    val relativeResidual: Double
)

fun solveDiscreteLQR(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matQ: Array<DoubleArray>,
    matR: Array<DoubleArray>
): DiscreteLqrResult {
    val n = matA.size
    require(n > 0 && matA.all { it.size == n }) { "Матрица A должна быть квадратной n×n" }
    require(matB.size == n && matB[0].isNotEmpty()) { "Матрица B должна иметь $n строк" }
    val m = matB[0].size
    require(matQ.size == n && matQ.all { it.size == n }) { "Матрица Q должна быть размера ${n}×$n" }
    require(matR.size == m && matR.all { it.size == m }) { "Матрица R должна быть размера ${m}×$m" }

    val rInv = math.inverse(matR) ?: throw ArithmeticException("Матрица R вырождена (требуется R > 0)")
    val id = math.identityMatrix(n)

    var ak = Array(n) { matA[it].clone() }
    var gk = math.multiply(math.multiply(matB, rInv)!!, math.transpose(matB))!!
    var hk = Array(n) { matQ[it].clone() }

    var converged = false
    for (iter in 0 until 60) {
        val gh = math.multiply(gk, hk) ?: throw ArithmeticException("Переполнение в итерации DARE")
        val invIgh = math.inverse(math.add(id, gh)!!) ?: throw ArithmeticException("Вырождение (I + G·H) в DARE")
        val akNext = math.multiply(math.multiply(ak, invIgh)!!, ak)!!
        val akT = math.transpose(ak)
        val gkNext = math.add(gk, math.multiply(math.multiply(math.multiply(ak, invIgh)!!, gk)!!, akT)!!)!!
        val hkNext = math.add(hk, math.multiply(math.multiply(math.multiply(akT, hk)!!, invIgh)!!, ak)!!)!!

        val delta = math.norm(math.subtract(hkNext, hk)!!)
        val scale = max(1.0, math.norm(hkNext))
        ak = akNext; gk = gkNext; hk = hkNext
        if (delta <= 1e-11 * scale) { converged = true; break }
    }
    if (!converged) throw ArithmeticException("Дискретное уравнение Риккати (DARE) не сошлось — проверьте стабилизируемость (A,B) и Q ≥ 0, R > 0.")

    val pMat = Array(n) { i -> DoubleArray(n) { j -> 0.5 * (hk[i][j] + hk[j][i]) } }
    val bT = math.transpose(matB)
    val aT = math.transpose(matA)
    val btP = math.multiply(bT, pMat)!!
    val sMat = math.add(matR, math.multiply(btP, matB)!!)!!
    val sInv = math.inverse(sMat) ?: throw ArithmeticException("Матрица R + BᵀPB необратима")
    val kMat = math.multiply(math.multiply(sInv, btP)!!, matA)!!

    val atPa = math.multiply(math.multiply(aT, pMat)!!, matA)!!
    val atPbK = math.multiply(math.multiply(math.multiply(aT, pMat)!!, matB)!!, kMat)!!
    val rhs = math.subtract(math.add(matQ, atPa)!!, atPbK)!!
    val relRes = math.norm(math.subtract(pMat, rhs)!!) / max(1.0, math.norm(pMat))
    if (!relRes.isFinite() || relRes > 1e-4) {
        throw ArithmeticException("Высокая невязка DARE ($relRes) — проверьте матрицы Q ≥ 0 и R > 0")
    }

    val cl = math.subtract(matA, math.multiply(matB, kMat)!!)!!
    val poles = math.eigenvalues(cl)
    val rho = poles.maxOfOrNull { it.abs() } ?: 0.0

    return DiscreteLqrResult(pMat, kMat, cl, poles, rho, relRes)
}

@Composable
fun DiscreteLqrDialog(
    context: Context,
    math: MatrixMath,
    initN: Int,
    initM: Int,
    initA: List<List<String>>,
    initB: List<List<String>>,
    onDismiss: () -> Unit,
    onResult: (title: String, report: String, kMat: Array<DoubleArray>) -> Unit,
    onClosedLoop: ((aOpen: Array<DoubleArray>, aClosed: Array<DoubleArray>) -> Unit)? = null
) {
    var n by remember { mutableIntStateOf(initN) }
    var m by remember { mutableIntStateOf(initM) }
    var aIn by remember { mutableStateOf(resizeMatrix(initA, initN, initN)) }
    var bIn by remember { mutableStateOf(resizeMatrix(initB, initN, initM)) }
    var qIn by remember { mutableStateOf(identityStringGrid(initN)) }
    var rIn by remember { mutableStateOf(identityStringGrid(initM)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Дискретный LQR (DARE)", color = TextWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.heightIn(max = 580.dp).verticalScroll(rememberScrollState())) {
                Text("x(k+1) = Ax(k) + Bu(k),  u(k) = −Kx(k)", color = TextDim, fontSize = 11.5.sp)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text("n:", color = AccentCyan, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        CounterButton("−", n > 2) { n--; aIn = resizeMatrix(aIn, n, n); bIn = resizeMatrix(bIn, n, m); qIn = resizeIdentityMatrix(qIn, n) }
                        Text("$n", color = TextWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                        CounterButton("+", n < 7) { n++; aIn = resizeMatrix(aIn, n, n); bIn = resizeMatrix(bIn, n, m); qIn = resizeIdentityMatrix(qIn, n) }
                    }
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text("m:", color = AccentPurple, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        CounterButton("−", m > 1) { m--; bIn = resizeMatrix(bIn, n, m); rIn = resizeIdentityMatrix(rIn, m) }
                        Text("$m", color = TextWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp))
                        CounterButton("+", m < 7) { m++; bIn = resizeMatrix(bIn, n, m); rIn = resizeIdentityMatrix(rIn, m) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("A (${n}×$n)", color = AccentCyan, fontWeight = FontWeight.Bold)
                MatrixGridInput(n, n, aIn, AccentCyan, 42.dp, 12.sp) { r, c, v -> aIn = aIn.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, o -> if (j == c) v else o } else row } }
                Spacer(Modifier.height(6.dp))
                Text("B (${n}×$m)", color = AccentPurple, fontWeight = FontWeight.Bold)
                MatrixGridInput(n, m, bIn, AccentPurple, 42.dp, 12.sp) { r, c, v -> bIn = bIn.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, o -> if (j == c) v else o } else row } }
                Spacer(Modifier.height(6.dp))
                Text("Q (${n}×$n, Q ≥ 0)", color = AccentAmber, fontWeight = FontWeight.Bold)
                MatrixGridInput(n, n, qIn, AccentAmber, 42.dp, 12.sp) { r, c, v -> qIn = qIn.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, o -> if (j == c) v else o } else row } }
                Spacer(Modifier.height(6.dp))
                Text("R (${m}×$m, R > 0)", color = AccentPurple, fontWeight = FontWeight.Bold)
                MatrixGridInput(m, m, rIn, AccentPurple, 42.dp, 12.sp) { r, c, v -> rIn = rIn.mapIndexed { i, row -> if (i == r) row.mapIndexed { j, o -> if (j == c) v else o } else row } }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                try {
                    val aParsed = parse(aIn)
                    val res = solveDiscreteLQR(math, aParsed, parse(bIn), parse(qIn), parse(rIn))
                    val stableStr = if (res.spectralRadius < 1.0 - 1e-6) "✅ Замкнутая система АСИМПТОТИЧЕСКИ УСТОЙЧИВА (ρ < 1)" else "⚠️ ρ(A−BK) ≥ 1"
                    val rep = buildString {
                        appendLine("ДИСКРЕТНАЯ ЗАДАЧА LQR (УРАВНЕНИЕ РИККАТИ DARE):")
                        appendLine("P = Q + AᵀPA − AᵀPB·(R + BᵀPB)⁻¹·BᵀPA")
                        appendLine("════════════════════════════════")
                        appendLine("1) Решение уравнения Риккати P (${n}×$n):")
                        appendLine(formatMatrixAligned(res.pMat))
                        appendLine("════════════════════════════════")
                        appendLine("2) Оптимальная матрица усиления K = (R + BᵀPB)⁻¹ BᵀPA (${m}×$n):")
                        appendLine(formatMatrixAligned(res.kMat))
                        appendLine("Закон управления: u(k) = −K·x(k)")
                        appendLine("════════════════════════════════")
                        appendLine("3) Замкнутая система A − BK:")
                        appendLine(formatMatrixAligned(res.closedLoop))
                        appendLine("Полюса (A − BK): { ${res.closedPoles.joinToString(", ")} }")
                        appendLine("Спектральный радиус: ρ(A − BK) = ${formatNumber(res.spectralRadius)}")
                        append(stableStr)
                    }
                    onClosedLoop?.invoke(aParsed, res.closedLoop)
                    onResult("Дискретный LQR (DARE)", rep, res.kMat)
                    onDismiss()
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "Ошибка расчёта DLQR", Toast.LENGTH_LONG).show()
                }
            }) { Text("Рассчитать", color = AccentCyan, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextDim) } },
        containerColor = CardDark
    )
}

// ============================================================================
// 3. МОДАЛЬНОЕ УПРАВЛЕНИЕ: 3 СПОСОБА (ПО СТОЛБЦАМ | ФРОБЕНИУС | СРАЗУ ВСЕ)
// ============================================================================
private fun pickTargetSubset(pending: MutableList<Complex>, count: Int): List<Complex> {
    if (count <= 0 || pending.isEmpty()) return emptyList()
    val reals = mutableListOf<Complex>()
    val pairs = mutableListOf<Pair<Complex, Complex>>()
    val used = BooleanArray(pending.size)
    for (i in pending.indices) {
        if (used[i]) continue
        val p = pending[i]
        if (abs(p.im) < 1e-5) {
            reals.add(p); used[i] = true
        } else {
            val conjIdx = (i + 1 until pending.size).firstOrNull { j ->
                !used[j] && abs(pending[j].re - p.re) < 1e-4 && abs(pending[j].im + p.im) < 1e-4
            }
            if (conjIdx != null) {
                pairs.add(Pair(p, pending[conjIdx])); used[i] = true; used[conjIdx] = true
            } else {
                reals.add(p); used[i] = true
            }
        }
    }
    val chosen = mutableListOf<Complex>()
    var rem = count
    if (rem % 2 == 1 && reals.isNotEmpty()) { chosen.add(reals.removeAt(0)); rem-- }
    while (rem >= 2 && pairs.isNotEmpty()) { val (a, b) = pairs.removeAt(0); chosen.add(a); chosen.add(b); rem -= 2 }
    while (rem >= 1 && reals.isNotEmpty()) { chosen.add(reals.removeAt(0)); rem-- }
    while (rem >= 2 && pairs.isNotEmpty()) { val (a, b) = pairs.removeAt(0); chosen.add(a); chosen.add(b); rem -= 2 }
    for (ch in chosen) {
        val idx = pending.indexOfFirst { (it - ch).abs() < 1e-6 }
        if (idx != -1) pending.removeAt(idx)
    }
    return chosen
}

private fun cleanIntegerVector(v: DoubleArray): DoubleArray {
    val maxAbs = v.maxOfOrNull { abs(it) } ?: return v
    if (maxAbs < 1e-9) return v
    val firstNz = v.firstOrNull { abs(it) > 1e-4 * maxAbs } ?: 1.0
    val signFlip = if (firstNz < 0.0) -1.0 else 1.0
    val base = DoubleArray(v.size) { i -> v[i] * signFlip }
    val minNz = base.filter { abs(it) > 1e-4 * maxAbs }.minOfOrNull { abs(it) } ?: 1.0
    val norm = DoubleArray(v.size) { i -> base[i] / minNz }
    for (mult in 1..12) {
        val cand = DoubleArray(v.size) { i -> norm[i] * mult }
        if (cand.all { abs(it - round(it)) < 1e-3 }) {
            return DoubleArray(v.size) { i ->
                val r = round(cand[i])
                if (abs(r) < 1e-9) 0.0 else r
            }
        }
    }
    return norm
}

private fun buildLeftEigenTransform(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    movedModes: List<Complex>
): Pair<List<Pair<Complex, DoubleArray>>, Pair<Array<DoubleArray>, Array<DoubleArray>>>? {
    if (movedModes.any { abs(it.im) > 1e-4 }) return null
    val n = matA.size
    val aT = math.transpose(matA)
    val rows = mutableListOf<DoubleArray>()
    val eigPairs = mutableListOf<Pair<Complex, DoubleArray>>()

    for (lam in movedModes) {
        val shifted = Array(n) { r -> DoubleArray(n) { c -> aT[r][c] - if (r == c) lam.re else 0.0 } }
        val basis = math.realNullspaceBasis(shifted)
        var picked: DoubleArray? = null
        for (rawV in basis) {
            val cv = cleanIntegerVector(rawV)
            val test = Array(rows.size + 1) { r -> if (r < rows.size) rows[r] else cv }
            if (math.rank(test) > rows.size) { picked = cv; break }
        }
        if (picked == null) return null
        rows.add(picked)
        eigPairs.add(Pair(lam, picked))
    }

    val order = if (rows.size == 1) (1 until n).toList() + listOf(0) else (0 until n).toList()
    for (k in order) {
        if (rows.size == n) break
        val eRow = DoubleArray(n) { c -> if (c == k) 1.0 else 0.0 }
        val test = Array(rows.size + 1) { r -> if (r < rows.size) rows[r] else eRow }
        if (math.rank(test) > rows.size) rows.add(eRow)
    }
    if (rows.size != n) return null
    val pInv = Array(n) { r -> rows[r] }
    val pMat = math.inverse(pInv) ?: return null
    return Pair(eigPairs, Pair(pInv, pMat))
}

fun buildAckermannFormulaReport(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    desiredPoles: List<Complex>,
    method: Int = 0 // 0 = По столбцам B₁, B₂...; 1 = Фробениус; 2 = Сразу все (MIMO / Аккерман)
): Pair<String, Array<DoubleArray>> {
    val n = matA.size
    val activeCols = (matB[0].indices).filter { c -> (0 until n).any { r -> abs(matB[r][c]) > 1e-12 } }
    val m = max(1, activeCols.size)
    val cleanB = Array(n) { r -> DoubleArray(m) { j -> matB[r][activeCols.getOrElse(j) { 0 }] } }

    val wcAll = math.controllability(matA, cleanB)
    val rAll = math.rank(wcAll)
    val openEigs = math.eigenvalues(matA)

    fun polyCoeffsFromPoles(poles: List<Complex>): DoubleArray {
        var coeffs = arrayOf(Complex(1.0))
        for (p in poles) {
            val nx = Array(coeffs.size + 1) { Complex(0.0) }
            for (i in coeffs.indices) { nx[i] = nx[i] + coeffs[i]; nx[i + 1] = nx[i + 1] - coeffs[i] * p }
            coeffs = nx
        }
        return DoubleArray(coeffs.size) { coeffs[it].re }
    }

    fun findCyclicG(): Pair<DoubleArray, Array<DoubleArray>> {
        if (m == 1) return Pair(doubleArrayOf(1.0), cleanB)
        for (c in 0 until m) {
            val sb = Array(n) { r -> doubleArrayOf(cleanB[r][c]) }
            if (math.rank(math.controllability(matA, sb)) == rAll) {
                return Pair(DoubleArray(m) { if (it == c) 1.0 else 0.0 }, sb)
            }
        }
        val candidates = listOf(
            DoubleArray(m) { 1.0 },
            DoubleArray(m) { j -> (j + 1).toDouble() },
            DoubleArray(m) { j -> if (j % 2 == 0) 1.0 else -1.0 },
            DoubleArray(m) { j -> (j + 2).toDouble() * (if (j % 2 == 0) 1.0 else -1.0) }
        )
        for (g in candidates) {
            val bg = Array(n) { r -> doubleArrayOf((0 until m).sumOf { c -> cleanB[r][c] * g[c] }) }
            if (math.rank(math.controllability(matA, bg)) == rAll) return Pair(g, bg)
        }
        throw ArithmeticException("Не удалось подобрать единый вектор g для одновременного сдвига. Выберите способ «По столбцам».")
    }

    // --- СПОСОБ 1: ЧЕРЕЗ ФОРМУ ФРОБЕНИУСА ---
    if (method == 1) {
        require(rAll == n) { "Синтез через форму Фробениуса требует полной управляемости (rank = $rAll < $n)." }
        val (gVec, bEff) = findCyclicG()
        val wcEff = math.controllability(matA, bEff)
        val (aTilde, bTilde, tMat) = math.frobeniusForm(matA, bEff)
            ?: throw ArithmeticException("Не удалось привести систему к форме Фробениуса.")
        val tInv = math.inverse(tMat) ?: throw ArithmeticException("Матрица T вырождена.")
        val desCoeffs = polyCoeffsFromPoles(desiredPoles)
        val kTilde = arrayOf(DoubleArray(n) { j -> desCoeffs[n - j] + aTilde[n - 1][j] })
        val kEff = math.multiply(kTilde, tInv)!!
        val finalK = Array(m) { r -> DoubleArray(n) { c -> gVec[r] * kEff[0][c] } }
        val finalTheta = math.multiplyScalar(finalK, -1.0)
        val clMat = math.subtract(matA, math.multiply(cleanB, finalK)!!)!!
        val clSpec = math.eigenvalues(clMat)

        val rep = buildString {
            appendLine("МОДАЛЬНОЕ УПРАВЛЕНИЕ ЧЕРЕЗ ФОРМУ ФРОБЕНИУСА:")
            if (m > 1) {
                appendLine("Вектор свёртки g = [ ${gVec.joinToString(", ") { formatSymbolic(it) }} ]ᵀ ➔ b_экв = B·g:")
                appendLine(formatMatrixAligned(bEff, true))
            }
            appendLine("1) Матрица управляемости W_c (rank = $rAll из $n):")
            appendLine(formatMatrixAligned(wcEff, true))
            appendLine("Матрица перехода T (x = Tz):")
            appendLine(formatMatrixAligned(tMat, true))
            appendLine("Обратная матрица T⁻¹:")
            appendLine(formatMatrixAligned(tInv, true))
            appendLine("2) Форма Фробениуса Ã = T⁻¹AT:")
            appendLine(formatMatrixAligned(aTilde, true))
            appendLine("Каноническая матрица B̃ = T⁻¹B:")
            appendLine(formatMatrixAligned(bTilde, true))
            appendLine("3) Желаемый многочлен: φ(λ) = ${math.formatPolynomialS(desCoeffs, "λ")}")
            appendLine("Регулятор в базисе Фробениуса K̃ = [α₀−a₀, …, αₙ₋₁−aₙ₋₁]:")
            appendLine(formatMatrixAligned(kTilde, true))
            appendLine("════════════════════════════════")
            appendLine("4) Итоговый регулятор (K = K̃·T⁻¹, Θ = −K):")
            appendLine("Матрица Θ (для u = Θx):")
            appendLine(formatMatrixAligned(finalTheta, true))
            appendLine("Матрица K (для u = −Kx):")
            appendLine(formatMatrixAligned(finalK, true))
            appendLine("Замкнутая матрица A_замкн = A + BΘ:")
            appendLine(formatMatrixAligned(clMat, true))
            append("Проверка спектра: λ* = { ${clSpec.joinToString(", ")} }")
        }
        return Pair(rep, finalK)
    }

    // --- СПОСОБ 2: ОДНОВРЕМЕННЫЙ СДВИГ (MIMO / ФОРМУЛА АККЕРМАНА) ---
    if (method == 2 || m == 1) {
        val (gVec, bEff) = if (m > 1) findCyclicG() else Pair(doubleArrayOf(1.0), cleanB)
        val kEff = math.ackermann(matA, bEff, desiredPoles)
        val finalK = Array(m) { r -> DoubleArray(n) { c -> gVec[r] * kEff[0][c] } }
        val finalTheta = math.multiplyScalar(finalK, -1.0)
        val clMat = math.subtract(matA, math.multiply(cleanB, finalK)!!)!!
        val clSpec = math.eigenvalues(clMat)

        val rep = buildString {
            appendLine(if (m > 1) "ОДНОВРЕМЕННЫЙ МОДАЛЬНЫЙ СДВИГ (MIMO + АККЕРМАН):" else "МОДАЛЬНОЕ УПРАВЛЕНИЕ (ФОРМУЛА АККЕРМАНА):")
            appendLine("K = [ 0 … 0 1 ] · W_c⁻¹ · φ(A)")
            if (m > 1) {
                appendLine("Вектор объединения входов g = [ ${gVec.joinToString(", ") { formatSymbolic(it) }} ]ᵀ ➔ b_экв = B·g:")
                appendLine(formatMatrixAligned(bEff, true))
            }
            val wcEff = math.controllability(matA, bEff)
            appendLine("1) Матрица управляемости W_c (rank = $rAll из $n):")
            appendLine(formatMatrixAligned(wcEff, true))
            if (rAll == n) {
                math.inverse(wcEff)?.let { inv ->
                    appendLine("Обратная матрица W_c⁻¹:")
                    appendLine(formatMatrixAligned(inv, true))
                    appendLine("Последняя строка qᵀ = [0 … 0 1]·W_c⁻¹:")
                    appendLine(formatMatrixAligned(arrayOf(inv[n - 1]), true))
                }
                val desCoeffs = polyCoeffsFromPoles(desiredPoles)
                val phiA = evaluateMatrixPolynomial(math, matA, desCoeffs)
                appendLine("2) Желаемый многочлен: φ(λ) = ${math.formatPolynomialS(desCoeffs, "λ")}")
                appendLine("Матричный полином φ(A):")
                appendLine(formatMatrixAligned(phiA, true))
            }
            appendLine("════════════════════════════════")
            appendLine("3) Итоговый регулятор:")
            appendLine("Матрица Θ = −K (для u = Θx):")
            appendLine(formatMatrixAligned(finalTheta, true))
            appendLine("Матрица K (для u = −Kx):")
            appendLine(formatMatrixAligned(finalK, true))
            appendLine("Замкнутая матрица A_замкн = A + BΘ:")
            appendLine(formatMatrixAligned(clMat, true))
            append("Проверка спектра: λ* = { ${clSpec.joinToString(", ")} }")
        }
        return Pair(rep, finalK)
    }

    // --- СПОСОБ 0: ПОСЛЕДОВАТЕЛЬНЫЙ СДВИГ ПО СТОЛБЦАМ B₁, B₂... (КАК В ТЕТРАДИ!) ---
    val colReports = mutableListOf<String>()
    for (j in 0 until m) {
        val bj = Array(n) { r -> doubleArrayOf(cleanB[r][j]) }
        val wcj = math.controllability(matA, bj)
        val rj = math.rank(wcj)
        val fj = math.getControllableModeFlags(matA, bj, openEigs)
        val movedModes = openEigs.filterIndexed { idx, _ -> fj[idx] }
        colReports.add(
            "Матрица C${toSubscript((j + 1).toString())} для B${toSubscript((j + 1).toString())}: rank = $rj (упр. dim=$rj, неупр. dim=${n - rj}) ➔ двигает { ${if (movedModes.isEmpty()) "∅" else movedModes.joinToString(", ")} }:\n" +
                    formatMatrixAligned(wcj, true)
        )
    }

    var aCur = Array(n) { matA[it].clone() }
    val pendingTargets = desiredPoles.toMutableList()
    val fixedTargets = mutableListOf<Complex>()
    val thetaRows = Array(m) { DoubleArray(n) }
    val stepLogs = mutableListOf<String>()
    var sequentialOk = true

    for (j in 0 until m) {
        if (pendingTargets.isEmpty()) break
        val bj = Array(n) { r -> doubleArrayOf(cleanB[r][j]) }
        val curEigs = math.eigenvalues(aCur)
        val flags = math.getControllableModeFlags(aCur, bj, curEigs)

        val unplacedIndices = mutableListOf<Int>()
        val tempFixed = fixedTargets.toMutableList()
        for (idx in curEigs.indices) {
            if (!flags[idx]) continue
            val matchFixed = tempFixed.indexOfFirst { (it - curEigs[idx]).abs() < 1e-3 }
            if (matchFixed != -1) tempFixed.removeAt(matchFixed) else unplacedIndices.add(idx)
        }
        if (unplacedIndices.isEmpty()) continue

        val chosenTargets = pickTargetSubset(pendingTargets, unplacedIndices.size)
        if (chosenTargets.size != unplacedIndices.size) { sequentialOk = false; break }

        val stepPoles = curEigs.toMutableList()
        val movedFrom = unplacedIndices.map { curEigs[it] }
        unplacedIndices.forEachIndexed { k, eigIdx -> stepPoles[eigIdx] = chosenTargets[k] }

        val kStep = runCatching { math.ackermann(aCur, bj, stepPoles) }.getOrNull()
        if (kStep == null) { sequentialOk = false; break }
        val thStep = DoubleArray(n) { c -> -kStep[0][c] }
        thetaRows[j] = thStep

        val leftTrans = buildLeftEigenTransform(math, aCur, movedFrom)
        val aNext = math.subtract(aCur, math.multiply(bj, kStep)!!)!!
        val nextEigs = math.eigenvalues(aNext)
        val stepNo = stepLogs.size + 1
        val subJ = toSubscript((j + 1).toString())

        val stepText = buildString {
            appendLine("ШАГ $stepNo (вектор B$subJ): сдвиг { ${movedFrom.joinToString(", ")} } ➔ { ${chosenTargets.joinToString(", ")} }")
            if (leftTrans != null) {
                val (eigPairs, mats) = leftTrans
                val (pInv, pMat) = mats
                val aHat = math.multiply(math.multiply(pInv, aCur)!!, pMat)!!
                val bHat = math.multiply(pInv, bj)!!
                val thHat = math.multiply(arrayOf(thStep), pMat)!!
                eigPairs.forEachIndexed { idx, (lam, vec) ->
                    appendLine("• Левый собств. вектор (Aᵀv = λv) для λ = $lam:  v${toSubscript((idx + 1).toString())} = [ ${vec.joinToString(", ") { formatSymbolic(it) }} ]ᵀ")
                }
                appendLine("Матрица P⁻¹ (из левых собств. векторов):")
                appendLine(formatMatrixAligned(pInv, true))
                appendLine("Обратная матрица перехода P:")
                appendLine(formatMatrixAligned(pMat, true))
                appendLine("Блочно-треугольная матрица Â = P⁻¹ A P:")
                appendLine(formatMatrixAligned(aHat, true))
                appendLine("Преобразованный вектор B̂$subJ = P⁻¹ B$subJ:")
                appendLine(formatMatrixAligned(bHat, true))
                appendLine("Регулятор в новом базисе Θ̂$subJ:")
                appendLine(formatMatrixAligned(thHat, true))
            }
            appendLine("Обратный переход Θ$subJ = Θ̂$subJ·P⁻¹:")
            appendLine(formatMatrixAligned(arrayOf(thStep), true))
            appendLine("Обновлённая матрица A_c$stepNo = A + B$subJ·Θ$subJ (спектр: { ${nextEigs.joinToString(", ")} }):")
            append(formatMatrixAligned(aNext, true))
        }

        aCur = aNext
        fixedTargets.addAll(chosenTargets)
        stepLogs.add(stepText)
    }

    val finalK: Array<DoubleArray>
    val finalTheta: Array<DoubleArray>
    if (sequentialOk && pendingTargets.isEmpty()) {
        finalTheta = thetaRows
        finalK = math.multiplyScalar(thetaRows, -1.0)
    } else {
        finalK = math.ackermann(matA, cleanB, desiredPoles)
        finalTheta = math.multiplyScalar(finalK, -1.0)
        stepLogs.clear()
        stepLogs.add("• Моды потребовали одновременного сдвига по всей матрице B (${n}×$m).")
    }

    val finalCl = math.subtract(matA, math.multiply(cleanB, finalK)!!)!!
    val finalSpec = math.eigenvalues(finalCl)

    val report = buildString {
        appendLine("МОДАЛЬНОЕ УПРАВЛЕНИЕ (ПОСЛЕДОВАТЕЛЬНО ПО СТОЛБЦАМ B):")
        appendLine("1) ПРОВЕРКА УПРАВЛЯЕМОСТИ:")
        appendLine("Общая матрица C(A, B): rank = $rAll из $n" + if (rAll == n) " (полностью управляема)" else " (частично управляема)")
        appendLine(formatMatrixAligned(wcAll, true))
        colReports.forEach { appendLine(it) }
        appendLine("════════════════════════════════")
        appendLine("2) ПОСЛЕДОВАТЕЛЬНЫЙ МОДАЛЬНЫЙ СДВИГ (ЛЕВЫЕ СОБСТВ. ВЕКТОРЫ):")
        stepLogs.forEachIndexed { idx, s ->
            appendLine(s)
            if (idx < stepLogs.lastIndex) appendLine("────────────────────────────────")
        }
        appendLine("════════════════════════════════")
        appendLine("3) ИТОГОВЫЙ РЕГУЛЯТОР:")
        appendLine("Матрица Θ (для u = Θx):")
        appendLine(formatMatrixAligned(finalTheta, true))
        appendLine("Матрица K = −Θ (для u = −Kx):")
        appendLine(formatMatrixAligned(finalK, true))
        appendLine("Итоговая замкнутая матрица A_замкн = A + BΘ:")
        appendLine(formatMatrixAligned(finalCl, true))
        append("Проверка спектра (A + BΘ): λ* = { ${finalSpec.joinToString(", ")} }")
    }
    return Pair(report, finalK)
}