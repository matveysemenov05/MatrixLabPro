package com.example.matrixlavultimateedition

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*

// ============================================================================
// 1. БИБЛИОТЕКА ГОТОВЫХ УЧЕБНЫХ СИСТЕМ
// ============================================================================
data class SystemPreset(
    val title: String,
    val subtitle: String,
    val badge: String,
    val a: List<List<String>>,
    val b: List<List<String>>,
    val c: List<List<String>>
)

val BUILTIN_PRESETS = listOf(
    SystemPreset(
        title = "Пружина–масса–демпфер",
        subtitle = "Колебательное звено 2-го порядка (устойчивое, комплексные полюса)",
        badge = "2×2 • Устойчива",
        a = listOf(listOf("0", "1"), listOf("-4", "-1.2")),
        b = listOf(listOf("0"), listOf("1")),
        c = listOf(listOf("1", "0"))
    ),
    SystemPreset(
        title = "Перевёрнутый маятник на тележке",
        subtitle = "Классическая неустойчивая система 4-го порядка — отлично для LQR и графиков",
        badge = "4×4 • Неустойчива",
        a = listOf(
            listOf("0", "1", "0", "0"),
            listOf("0", "-0.1", "3", "0"),
            listOf("0", "0", "0", "1"),
            listOf("0", "-0.5", "30", "0")
        ),
        b = listOf(listOf("0"), listOf("1"), listOf("0"), listOf("3")),
        c = listOf(listOf("0", "0", "1", "0"))
    ),
    SystemPreset(
        title = "Двигатель постоянного тока",
        subtitle = "Электромеханическая система 3-го порядка (угол, скорость, ток)",
        badge = "3×3 • ТАУ",
        a = listOf(
            listOf("0", "1", "0"),
            listOf("0", "-2", "1.5"),
            listOf("0", "-1", "-5")
        ),
        b = listOf(listOf("0"), listOf("0"), listOf("2")),
        c = listOf(listOf("1", "0", "0"))
    ),
    SystemPreset(
        title = "4-блочная система Калмана (T₁, T₂, T₃, T₄)",
        subtitle = "Все 4 подпространства Калмана в одной матрице — проверка цветных блоков",
        badge = "4×4 • Калман",
        a = listOf(
            listOf("-1", "0", "0", "0"),
            listOf("0", "-2", "0", "0"),
            listOf("0", "0", "-3", "0"),
            listOf("0", "0", "0", "-4")
        ),
        b = listOf(listOf("1"), listOf("1"), listOf("0"), listOf("0")),
        c = listOf(listOf("1", "0", "1", "0"))
    ),
    SystemPreset(
        title = "Жорданова клетка 2×2 + кратный корень",
        subtitle = "Эталонный тест для ЖНФ, присоединённых векторов, e^A, √A и Фробениуса",
        badge = "3×3 • ЖНФ",
        a = listOf(
            listOf("2", "1", "0"),
            listOf("0", "2", "0"),
            listOf("0", "0", "1")
        ),
        b = listOf(listOf("0"), listOf("1"), listOf("1")),
        c = listOf(listOf("1", "0", "1"))
    ),
    SystemPreset(
        title = "Неустойчивый осциллятор",
        subtitle = "Комплексные полюса в правой полуплоскости (0.4 ± 2i) — расходящиеся колебания",
        badge = "2×2 • Осциллятор",
        a = listOf(listOf("0.4", "2"), listOf("-2", "0.4")),
        b = listOf(listOf("0"), listOf("1")),
        c = listOf(listOf("1", "0"))
    )
)

@Composable
fun PresetsDialog(
    onDismiss: () -> Unit,
    onSelectPreset: (SystemPreset) -> Unit
) {
    val itemBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0C1424)
    val itemBorder = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📚 Библиотека систем (ТАУ)", color = TextWhite, fontSize = 17.5.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Нажмите на пример, чтобы в 1 клик загрузить матрицы A, B, C на экран:",
                    color = TextDim,
                    fontSize = 11.5.sp
                )
                BUILTIN_PRESETS.forEach { preset ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(itemBg)
                            .border(1.dp, itemBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelectPreset(preset) }
                            .padding(11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                preset.title,
                                color = AccentCyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(AccentPurple.copy(alpha = 0.18f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(preset.badge, color = AccentPurple, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(preset.subtitle, color = TextDim, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = TextDim) } },
        containerColor = CardDark
    )
}

// ============================================================================
// 2. ЭКСПОРТ КОДА В ФОРМАТЕ MATLAB / PYTHON (NUMPY)
// ============================================================================
fun formatMatrixToMatlab(name: String, data: List<List<String>>): String {
    val rows = data.joinToString("; ") { row -> row.joinToString(" ") { it.ifBlank { "0" } } }
    return "$name = [$rows];"
}

fun formatMatrixToPython(name: String, data: List<List<String>>): String {
    val rows = data.joinToString(",\n    ") { row ->
        "[" + row.joinToString(", ") { it.ifBlank { "0" } } + "]"
    }
    return "$name = np.array([\n    $rows\n], dtype=float)"
}

@Composable
fun CodeFormatDialog(
    context: Context,
    activeName: String,
    activeData: List<List<String>>,
    viewA: List<List<String>>,
    viewB: List<List<String>>,
    viewC: List<List<String>>,
    onDismiss: () -> Unit
) {
    var mode by remember { mutableIntStateOf(0) }
    var exportAll by remember { mutableStateOf(true) }

    val codeText = remember(mode, exportAll, activeData, viewA, viewB, viewC) {
        if (mode == 0) {
            if (exportAll) {
                listOf(
                    formatMatrixToMatlab("A", viewA),
                    formatMatrixToMatlab("B", viewB),
                    formatMatrixToMatlab("C", viewC),
                    "sys = ss(A, B, C, 0);"
                ).joinToString("\n")
            } else formatMatrixToMatlab(activeName, activeData)
        } else {
            if (exportAll) {
                listOf(
                    "import numpy as np",
                    formatMatrixToPython("A", viewA),
                    formatMatrixToPython("B", viewB),
                    formatMatrixToPython("C", viewC)
                ).joinToString("\n")
            } else "import numpy as np\n" + formatMatrixToPython(activeName, activeData)
        }
    }

    val codeBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0A1120)
    val codeBorder = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💻 Код для MATLAB / Python", color = TextWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryPill("MATLAB", mode == 0, AccentCyan, Modifier.weight(1f)) { mode = 0 }
                    CategoryPill("Python (NumPy)", mode == 1, AccentPurple, Modifier.weight(1f)) { mode = 1 }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { exportAll = !exportAll }
                ) {
                    Checkbox(checked = exportAll, onCheckedChange = { exportAll = it })
                    Text("Всю систему (A, B, C) сразу", color = TextWhite, fontSize = 12.5.sp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(codeBg)
                        .border(1.dp, codeBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = codeText,
                        color = if (mode == 0) AccentCyan else AccentPurple,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
                Text(
                    "Подсказка: кнопка «📋 Встав.» на главном экране также понимает формат MATLAB с «;» между строками!",
                    color = TextDim,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("Matrix Code", codeText))
                Toast.makeText(context, "Код скопирован в буфер!", Toast.LENGTH_SHORT).show()
                onDismiss()
            }) { Text("📋 Копировать", color = AccentCyan, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Закрыть", color = TextDim) } },
        containerColor = CardDark
    )
}

// ============================================================================
// 3. МАТЕМАТИЧЕСКИЕ УТИЛИТЫ ДЛЯ ОСЕЙ И СИМУЛЯЦИИ
// ============================================================================
private fun computeNiceStep(range: Double, targetTicks: Int = 5): Double {
    if (!range.isFinite() || range <= 1e-12) return 1.0
    val rough = range / targetTicks.coerceAtLeast(2)
    val exp = floor(log10(rough))
    val frac = rough / 10.0.pow(exp)
    val niceFrac = when {
        frac <= 1.2 -> 1.0
        frac <= 2.4 -> 2.0
        frac <= 5.5 -> 5.0
        else -> 10.0
    }
    return niceFrac * 10.0.pow(exp)
}

private fun generateNiceTicks(minVal: Double, maxVal: Double, step: Double): List<Double> {
    if (step <= 0.0 || !minVal.isFinite() || !maxVal.isFinite()) return emptyList()
    val start = ceil(minVal / step - 1e-9).toInt()
    val end = floor(maxVal / step + 1e-9).toInt()
    if (end - start > 36) return emptyList()
    return (start..end).map { k ->
        val v = k * step
        if (abs(v) < step * 1e-6) 0.0 else v
    }
}

private fun formatAxisTick(v: Double): String {
    if (!v.isFinite()) return ""
    if (abs(v) < 1e-9) return "0"
    val r = round(v)
    if (abs(v - r) < 1e-6 && abs(r) < 1e6) return r.toLong().toString()
    return formatNumber(v)
}

private data class StepSimResult(
    val times: DoubleArray,
    val yOpen: DoubleArray,
    val yClosed: DoubleArray?,
    val kGain: Array<DoubleArray>?,
    val settlingTime: Double?,
    val overshootPct: Double?,
    val peakTime: Double?,
    val peakValue: Double?,
    val steadyState: Double?
)

private fun simulateSystemStep(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>,
    tEnd: Double,
    freeResponse: Boolean
): StepSimResult {
    val n = matA.size
    val steps = 400
    val dt = tEnd / steps
    val times = DoubleArray(steps + 1) { it * dt }

    val bCol = DoubleArray(n) { r -> matB.getOrNull(r)?.getOrNull(0) ?: 0.0 }
    val cRow = DoubleArray(n) { c -> matC.getOrNull(0)?.getOrNull(c) ?: (if (c == 0) 1.0 else 0.0) }
    val hasB = bCol.any { abs(it) > 1e-12 }
    val effB = if (hasB) Array(n) { r -> doubleArrayOf(bCol[r]) } else Array(n) { r -> doubleArrayOf(if (r == n - 1) 1.0 else 0.0) }

    fun discretizeAndRun(aSys: Array<DoubleArray>, bVec: DoubleArray): DoubleArray {
        val aug = Array(n + 1) { r ->
            DoubleArray(n + 1) { c ->
                when {
                    r < n && c < n -> aSys[r][c] * dt
                    r < n && c == n -> bVec[r] * dt
                    else -> 0.0
                }
            }
        }
        val expAug = math.matrixExponential(aug) ?: return DoubleArray(steps + 1)
        val x = DoubleArray(n) { if (freeResponse && it == 0) 1.0 else 0.0 }
        val uVal = if (freeResponse) 0.0 else 1.0
        val out = DoubleArray(steps + 1)
        for (k in 0..steps) {
            var y = 0.0
            for (j in 0 until n) y += cRow[j] * x[j]
            out[k] = if (y.isFinite()) y.coerceIn(-1e6, 1e6) else 1e6
            if (k < steps) {
                val nextX = DoubleArray(n)
                for (i in 0 until n) {
                    var s = expAug[i][n] * uVal
                    for (j in 0 until n) s += expAug[i][j] * x[j]
                    nextX[i] = if (s.isFinite()) s.coerceIn(-1e6, 1e6) else 1e6
                }
                for (i in 0 until n) x[i] = nextX[i]
            }
        }
        return out
    }

    val yOpen = discretizeAndRun(matA, if (hasB) bCol else DoubleArray(n) { if (it == n - 1) 1.0 else 0.0 })

    var kGain: Array<DoubleArray>? = null
    var yClosed: DoubleArray? = null
    if (hasB) {
        kGain = runCatching {
            val q = math.identityMatrix(n)
            val r = arrayOf(doubleArrayOf(1.0))
            math.solveLQR(matA, effB, q, r).second
        }.getOrNull() ?: runCatching {
            val eigs = math.eigenvalues(matA)
            val flags = math.getControllableModeFlags(matA, effB, eigs)
            var neg = -1.5
            val target = eigs.mapIndexed { idx, e ->
                if (!flags[idx]) e else Complex(neg.also { neg -= 0.8 }, 0.0)
            }
            math.ackermann(matA, effB, target)
        }.getOrNull()

        if (kGain != null) {
            val bk = math.multiply(effB, kGain)
            val aCl = if (bk != null) math.subtract(matA, bk) else null
            if (aCl != null) {
                yClosed = discretizeAndRun(aCl, bCol)
            }
        }
    }

    val refCurve = yClosed ?: yOpen
    val yFinal = refCurve.last()
    var overshoot: Double? = null
    var tSettle: Double? = null
    var peakIdx = 0
    for (i in refCurve.indices) {
        if (abs(refCurve[i]) > abs(refCurve[peakIdx])) peakIdx = i
    }
    val peakVal = refCurve[peakIdx]
    val peakT = times[peakIdx]

    if (abs(yFinal) < 1e4) {
        if (!freeResponse && abs(yFinal) > 1e-4) {
            overshoot = maxOf(0.0, ((abs(peakVal) - abs(yFinal)) / abs(yFinal)) * 100.0)
        }
        val band = maxOf(0.05 * abs(yFinal), 0.02 * (refCurve.maxOfOrNull { abs(it) } ?: 1.0))
        val lastOut = (steps downTo 0).firstOrNull { abs(refCurve[it] - yFinal) > band }
        tSettle = if (lastOut == null) 0.0 else if (lastOut < steps) times[lastOut + 1] else null
    }

    return StepSimResult(times, yOpen, yClosed, kGain, tSettle, overshoot, peakT, peakVal, yFinal)
}

private fun findPolynomialRoots(math: MatrixMath, coeffsHighToLow: DoubleArray): List<Complex> {
    val firstNz = coeffsHighToLow.indexOfFirst { abs(it) > 1e-9 }
    if (firstNz == -1) return emptyList()
    val p = coeffsHighToLow.drop(firstNz).toDoubleArray()
    val deg = p.size - 1
    if (deg <= 0) return emptyList()
    val lead = p[0]
    val monic = DoubleArray(deg + 1) { p[it] / lead }
    if (deg == 1) return listOf(Complex(-monic[1], 0.0))
    val comp = Array(deg) { r ->
        DoubleArray(deg) { c ->
            if (r < deg - 1) (if (c == r + 1) 1.0 else 0.0) else -monic[deg - c]
        }
    }
    return runCatching { math.eigenvalues(comp) }.getOrDefault(emptyList())
}

// ============================================================================
// 4. ПОЛНОРАЗМЕРНОЕ ИНТЕРАКТИВНОЕ ОКНО ГРАФИКОВ ТАУ (DESMOS-УПРАВЛЕНИЕ)
// ============================================================================
@Composable
fun TauPlotsDialog(
    math: MatrixMath,
    viewA: List<List<String>>,
    viewB: List<List<String>>,
    viewC: List<List<String>>,
    onDismiss: () -> Unit
) {
    var plotTab by remember { mutableIntStateOf(0) }
    var tHorizon by remember { mutableDoubleStateOf(10.0) }
    var freeResponse by remember { mutableStateOf(false) }

    val parsed = remember(viewA, viewB, viewC) {
        runCatching { Triple(parse(viewA), parse(viewB), parse(viewC)) }.getOrNull()
    }

    val borderCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 750.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.2.dp, borderCol)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("📈 Интерактивные графики ТАУ", color = TextWhite, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("✋ 1 палец — двигать • 🤏 2 пальца — зум щипком", color = TextDim, fontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF1E293B))
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("✕", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    CategoryPill("📈 y(t)", plotTab == 0, AccentEmerald, Modifier.weight(1f)) { plotTab = 0 }
                    CategoryPill("🎯 Полюса", plotTab == 1, AccentCyan, Modifier.weight(1f)) { plotTab = 1 }
                    CategoryPill("〰️ Боде/Найкв.", plotTab == 2, AccentPurple, Modifier.weight(1.25f)) { plotTab = 2 }
                }

                if (parsed == null) {
                    Text("Некорректные числа в матрицах A, B или C.", color = Color(0xFFF87171))
                } else {
                    val (matA, matB, matC) = parsed
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        when (plotTab) {
                            0 -> StepResponsePlotTab(
                                math = math, matA = matA, matB = matB, matC = matC,
                                tHorizon = tHorizon, freeResponse = freeResponse,
                                onChangeT = { tHorizon = it },
                                onToggleFree = { freeResponse = it }
                            )
                            1 -> PoleZeroMapTab(math, matA, matB, matC)
                            else -> BodeNyquistTab(math, matA, matB, matC)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// ВКЛАДКА 1: ПЕРЕХОДНОЙ ПРОЦЕСС y(t) (PAN + PINCH-ZOOM + КУРСОР + ЗОНА ±5%)
// ============================================================================
@Composable
private fun StepResponsePlotTab(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>,
    tHorizon: Double,
    freeResponse: Boolean,
    onChangeT: (Double) -> Unit,
    onToggleFree: (Boolean) -> Unit
) {
    val sim = remember(matA, matB, matC, tHorizon, freeResponse) {
        simulateSystemStep(math, matA, matB, matC, tHorizon, freeResponse)
    }
    var showOpen by remember { mutableStateOf(true) }
    var showClosed by remember { mutableStateOf(true) }
    var isPanMode by remember { mutableStateOf(true) }
    var xZoom by remember(tHorizon) { mutableDoubleStateOf(1.0) }
    var yZoom by remember(matA, matB, matC, freeResponse) { mutableDoubleStateOf(1.0) }
    var panT by remember(tHorizon) { mutableDoubleStateOf(0.0) }
    var panY by remember(matA, matB, matC, freeResponse) { mutableDoubleStateOf(0.0) }
    var selectedIdx by remember(matA, matB, matC, tHorizon, freeResponse) { mutableStateOf<Int?>(null) }

    // Вычисляем базовые границы Y
    val baseYBounds = remember(sim, showOpen, showClosed) {
        val closedMax = if (showClosed) (sim.yClosed?.maxOfOrNull { abs(it) } ?: 0.0) else 0.0
        val openMax = if (showOpen) (sim.yOpen.maxOfOrNull { abs(it) } ?: 1.0) else 0.0
        val clampLimit = if (showClosed && sim.yClosed != null && openMax > maxOf(2.0, closedMax * 4.0)) {
            maxOf(1.5, closedMax * 2.2)
        } else {
            maxOf(0.5, openMax, closedMax)
        }
        val allY = buildList {
            if (showOpen) sim.yOpen.forEach { add(it.coerceIn(-clampLimit, clampLimit)) }
            if (showClosed) sim.yClosed?.forEach { add(it.coerceIn(-clampLimit, clampLimit)) }
            add(0.0)
        }
        var rMin = allY.minOrNull() ?: -1.0
        var rMax = allY.maxOrNull() ?: 1.0
        if (abs(rMax - rMin) < 1e-4) { rMin -= 1.0; rMax += 1.0 }
        Pair((rMin + rMax) / 2.0, ((rMax - rMin) / 2.0) * 1.15)
    }

    val visTWidth = tHorizon / xZoom
    val tStart = panT.coerceIn(0.0, (tHorizon - visTWidth).coerceAtLeast(0.0))
    val tEndView = tStart + visTWidth
    val yHalf = baseYBounds.second / yZoom
    val yCenter = baseYBounds.first + panY
    val yMin = yCenter - yHalf
    val yMax = yCenter + yHalf

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("Скачок u=1", if (!freeResponse) AccentEmerald else TextDim, if (!freeResponse) AccentEmerald.copy(0.18f) else Color(0xFF1E293B), Modifier.weight(1f)) { onToggleFree(false) }
        QuickActionChip("Своб. x₀", if (freeResponse) AccentCyan else TextDim, if (freeResponse) AccentCyan.copy(0.18f) else Color(0xFF1E293B), Modifier.weight(1f)) { onToggleFree(true) }
        QuickActionChip("5с", if (tHorizon == 5.0) AccentAmber else TextDim, Color(0xFF1E293B), Modifier.weight(0.52f)) { onChangeT(5.0) }
        QuickActionChip("10с", if (tHorizon == 10.0) AccentAmber else TextDim, Color(0xFF1E293B), Modifier.weight(0.52f)) { onChangeT(10.0) }
        QuickActionChip("20с", if (tHorizon == 20.0) AccentAmber else TextDim, Color(0xFF1E293B), Modifier.weight(0.52f)) { onChangeT(20.0) }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("✋ Двигать", if (isPanMode) AccentCyan else TextDim, if (isPanMode) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = true }
        QuickActionChip("🎯 Курсор", if (!isPanMode) AccentAmber else TextDim, if (!isPanMode) AccentAmber.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = false }
        QuickActionChip("−", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) {
            val midT = tStart + visTWidth / 2.0
            xZoom = (xZoom / 1.4).coerceIn(1.0, 25.0)
            yZoom = (yZoom / 1.3).coerceIn(0.2, 25.0)
            val nw = tHorizon / xZoom
            panT = (midT - nw / 2.0).coerceIn(0.0, (tHorizon - nw).coerceAtLeast(0.0))
        }
        QuickActionChip("1:1", AccentEmerald, Color(0xFF1E293B), Modifier.weight(0.55f)) {
            xZoom = 1.0; yZoom = 1.0; panT = 0.0; panY = 0.0; selectedIdx = null
        }
        QuickActionChip("+", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) {
            val midT = tStart + visTWidth / 2.0
            xZoom = (xZoom * 1.4).coerceIn(1.0, 25.0)
            yZoom = (yZoom * 1.3).coerceIn(0.2, 25.0)
            val nw = tHorizon / xZoom
            panT = (midT - nw / 2.0).coerceIn(0.0, (tHorizon - nw).coerceAtLeast(0.0))
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip(
            if (showOpen) "🔴 Разомкнутая" else "⚪ Разомкнутая",
            if (showOpen) Color(0xFFF87171) else TextDim,
            if (showOpen) Color(0xFFF87171).copy(0.14f) else Color(0xFF1E293B),
            Modifier.weight(1f)
        ) { showOpen = !showOpen }
        if (sim.yClosed != null) {
            QuickActionChip(
                if (showClosed) "🟢 С регулятором" else "⚪ С регулятором",
                if (showClosed) AccentEmerald else TextDim,
                if (showClosed) AccentEmerald.copy(0.16f) else Color(0xFF1E293B),
                Modifier.weight(1f)
            ) { showClosed = !showClosed }
        }
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    // Строка показаний курсора / окна
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selectedIdx != null) AccentAmber.copy(alpha = 0.14f) else canvasBg)
            .border(1.dp, if (selectedIdx != null) AccentAmber else gridCol, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        val idx = selectedIdx
        if (idx != null) {
            val tVal = sim.times[idx]
            val oVal = sim.yOpen[idx]
            val cVal = sim.yClosed?.getOrNull(idx)
            val txt = buildString {
                append("🎯 t = ${formatNumber(tVal)} с")
                if (showOpen) append("  |  🔴 ${formatNumber(oVal)}")
                if (showClosed && cVal != null) append("  |  🟢 ${formatNumber(cVal)}")
            }
            Text(txt, color = TextWhite, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        } else {
            Text(
                if (isPanMode) "✋ Тяните график влево/вправо/вверх/вниз • Зум: ×${formatNumber(xZoom)} • Окно [${formatAxisTick(tStart)}..${formatAxisTick(tEndView)}с]"
                else "🎯 Водите пальцем по графику для замера точных (t, y)",
                color = TextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }

    val curIsPan by rememberUpdatedState(isPanMode)
    val curTStart by rememberUpdatedState(tStart)
    val curVisW by rememberUpdatedState(visTWidth)
    val curTHorizon by rememberUpdatedState(tHorizon)
    val curXZoom by rememberUpdatedState(xZoom)
    val curYZoom by rememberUpdatedState(yZoom)
    val curYRange by rememberUpdatedState(yMax - yMin)
    val curSim by rememberUpdatedState(sim)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(265.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        val padL = 56f; val padR = 16f; val padT = 16f; val padB = 34f
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) continue
                            val w = (size.width - padL - padR).coerceAtLeast(1f)
                            val h = (size.height - padT - padB).coerceAtLeast(1f)
                            if (pressed.size >= 2) {
                                val zc = event.calculateZoom()
                                val pc = event.calculatePan()
                                val midT = curTStart + curVisW / 2.0
                                val newXZ = (curXZoom * zc).coerceIn(1.0, 25.0)
                                val newYZ = (curYZoom * zc).coerceIn(0.2, 25.0)
                                val newW = curTHorizon / newXZ
                                xZoom = newXZ; yZoom = newYZ
                                panT = (midT - newW / 2.0 - (pc.x / w) * newW).coerceIn(0.0, (curTHorizon - newW).coerceAtLeast(0.0))
                                panY += (pc.y / h) * curYRange
                                pressed.forEach { it.consume() }
                            } else {
                                val ch = pressed[0]
                                if (curIsPan) {
                                    val d = ch.position - ch.previousPosition
                                    if (d != Offset.Zero) {
                                        panT = (curTStart - (d.x / w) * curVisW).coerceIn(0.0, (curTHorizon - curVisW).coerceAtLeast(0.0))
                                        panY += (d.y / h) * curYRange
                                    }
                                } else {
                                    val frac = ((ch.position.x - padL) / w).coerceIn(0f, 1f)
                                    val targetT = curTStart + frac * curVisW
                                    val idx = ((targetT / curTHorizon) * (curSim.times.size - 1)).roundToInt().coerceIn(0, curSim.times.lastIndex)
                                    selectedIdx = idx
                                }
                                ch.consume()
                            }
                        }
                    }
                }
        ) {
            val w = size.width - padL - padR
            val h = size.height - padT - padB

            fun mapX(t: Double) = padL + (((t - tStart) / visTWidth) * w).toFloat()
            fun mapY(y: Double) = padT + (((yMax - y) / (yMax - yMin)) * h).toFloat()

            val rightPaint = Paint().apply { color = labelArgb; textSize = 22f; isAntiAlias = true; textAlign = Paint.Align.RIGHT }
            val centerPaint = Paint().apply { color = labelArgb; textSize = 22f; isAntiAlias = true; textAlign = Paint.Align.CENTER }

            val yStep = computeNiceStep(yMax - yMin, 5)
            for (yv in generateNiceTicks(yMin, yMax, yStep)) {
                val py = mapY(yv)
                if (py in padT..(padT + h)) {
                    drawLine(gridCol, Offset(padL, py), Offset(padL + w, py), strokeWidth = 1f)
                    drawLine(axisCol, Offset(padL - 5f, py), Offset(padL + 2f, py), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText(formatAxisTick(yv), padL - 8f, py + 7f, rightPaint)
                }
            }

            val xStep = computeNiceStep(visTWidth, 5)
            for (xv in generateNiceTicks(tStart, tEndView, xStep)) {
                val px = mapX(xv)
                if (px in padL..(padL + w)) {
                    drawLine(gridCol, Offset(px, padT), Offset(px, padT + h), strokeWidth = 1f)
                    drawLine(axisCol, Offset(px, padT + h - 2f), Offset(px, padT + h + 5f), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText("${formatAxisTick(xv)}с", px, size.height - 6f, centerPaint)
                }
            }

            drawLine(axisCol, Offset(padL, padT), Offset(padL, padT + h), strokeWidth = 2f)
            drawLine(axisCol, Offset(padL, padT + h), Offset(padL + w, padT + h), strokeWidth = 2f)
            val y0 = mapY(0.0)
            if (y0 in padT..(padT + h)) {
                drawLine(axisCol.copy(alpha = 0.85f), Offset(padL, y0), Offset(padL + w, y0), strokeWidth = 1.8f)
            }

            clipRect(padL, padT, padL + w, padT + h) {
                val yf = sim.steadyState
                if (yf != null && abs(yf) < 1e4 && !freeResponse) {
                    val band = maxOf(0.05 * abs(yf), 0.02 * (sim.yClosed ?: sim.yOpen).maxOf { abs(it) })
                    val topB = mapY(yf + band).coerceIn(padT, padT + h)
                    val botB = mapY(yf - band).coerceIn(padT, padT + h)
                    drawRect(Color(0xFF10B981).copy(alpha = 0.11f), Offset(padL, topB), Size(w, (botB - topB).coerceAtLeast(1f)))
                    val yInfPx = mapY(yf)
                    drawLine(Color(0xFF10B981).copy(alpha = 0.65f), Offset(padL, yInfPx), Offset(padL + w, yInfPx), strokeWidth = 1.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)))
                }

                sim.settlingTime?.let { tp ->
                    if (tp in tStart..tEndView && tp > 0.0) {
                        val px = mapX(tp)
                        drawLine(AccentCyan.copy(alpha = 0.65f), Offset(px, padT), Offset(px, padT + h), strokeWidth = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    }
                }

                fun drawCurve(ys: DoubleArray, color: Color, strokeW: Float) {
                    val path = Path()
                    var started = false
                    for (i in ys.indices) {
                        val ti = sim.times[i]
                        if (ti < tStart - visTWidth * 0.05 || ti > tEndView + visTWidth * 0.05) continue
                        val px = mapX(ti)
                        val py = mapY(ys[i].coerceIn(yMin - yHalf * 6, yMax + yHalf * 6))
                        if (!started) { path.moveTo(px, py); started = true } else path.lineTo(px, py)
                    }
                    drawPath(path, color, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                }

                if (showOpen) drawCurve(sim.yOpen, Color(0xFFF87171), 3.3f)
                if (showClosed) sim.yClosed?.let { drawCurve(it, Color(0xFF10B981), 4.4f) }

                selectedIdx?.let { idx ->
                    val cx = mapX(sim.times[idx])
                    if (cx in padL..(padL + w)) {
                        drawLine(AccentAmber, Offset(cx, padT), Offset(cx, padT + h), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f)))
                        if (showOpen) {
                            val pyO = mapY(sim.yOpen[idx])
                            if (pyO in padT..(padT + h)) {
                                drawCircle(Color(0xFFF87171), radius = 7.5f, center = Offset(cx, pyO))
                                drawCircle(Color.White, radius = 3.2f, center = Offset(cx, pyO))
                            }
                        }
                        if (showClosed && sim.yClosed != null) {
                            val pyC = mapY(sim.yClosed[idx])
                            if (pyC in padT..(padT + h)) {
                                drawCircle(Color(0xFF10B981), radius = 8f, center = Offset(cx, pyC))
                                drawCircle(Color.White, radius = 3.5f, center = Offset(cx, pyC))
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val label = if (sim.yClosed != null) "Показатели качества (замкнутая с авто-LQR):" else "Показатели качества (разомкнутая):"
        Text(label, color = AccentCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("y(∞) ≈ ${sim.steadyState?.let { formatNumber(it) } ?: "∞"}", color = TextWhite, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
            sim.overshootPct?.let { Text("σ ≈ ${formatNumber(it)}%", color = AccentAmber, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
            Text("t_p ≈ ${sim.settlingTime?.let { "${formatNumber(it)}с" } ?: ">${formatAxisTick(tHorizon)}с"}", color = AccentEmerald, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        }
        sim.peakTime?.let { pt ->
            Text("• Пик: y_max = ${formatNumber(sim.peakValue ?: 0.0)} при t = ${formatNumber(pt)} с", color = TextDim, fontSize = 11.sp)
        }
        sim.kGain?.let { k ->
            Text("• Регулятор K = [ ${k[0].joinToString(", ") { formatNumber(it) }} ]", color = AccentEmerald, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

// ============================================================================
// ВКЛАДКА 2: КАРТА ПОЛЮСОВ И НУЛЕЙ (PAN + PINCH-ZOOM + 1:1 ЗАСЕЧКИ + ИНСПЕКТОР)
// ============================================================================
private data class PZPoint(val type: String, val value: Complex, val color: Color)

@Composable
private fun PoleZeroMapTab(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>
) {
    val data = remember(matA, matB, matC) {
        val openPoles = runCatching { math.eigenvalues(matA) }.getOrDefault(emptyList())
        val zeros = runCatching {
            val tf = math.stateSpaceToTransferFunction(matA, matB, matC)
            findPolynomialRoots(math, tf.numCoeffs)
        }.getOrDefault(emptyList())
        val closedPoles = runCatching {
            val n = matA.size
            val bCol = Array(n) { r -> doubleArrayOf(matB[r][0]) }
            val k = math.solveLQR(matA, bCol, math.identityMatrix(n), arrayOf(doubleArrayOf(1.0))).second
            math.eigenvalues(math.subtract(matA, math.multiply(bCol, k)!!)!!)
        }.getOrDefault(emptyList())
        Triple(openPoles, zeros, closedPoles)
    }
    val (openPoles, zeros, closedPoles) = data

    val allLabeled = remember(openPoles, zeros, closedPoles) {
        buildList {
            openPoles.forEach { p ->
                add(PZPoint(if (p.re < -1e-6) "Полюс A (уст.)" else "Полюс A (неуст.)", p, if (p.re < -1e-6) AccentCyan else Color(0xFFF87171)))
            }
            zeros.forEach { z -> add(PZPoint("Ноль W(s)", z, AccentAmber)) }
            closedPoles.forEach { p -> add(PZPoint("Полюс LQR (замкн.)", p, Color(0xFF10B981))) }
        }
    }

    var isPanMode by remember { mutableStateOf(true) }
    var zoom by remember(allLabeled) { mutableDoubleStateOf(1.0) }
    var centerRe by remember(allLabeled) { mutableDoubleStateOf(0.0) }
    var centerIm by remember(allLabeled) { mutableDoubleStateOf(0.0) }
    var showUnitCircle by remember { mutableStateOf(true) }
    var showDampingLines by remember { mutableStateOf(true) }
    var selectedPoint by remember(allLabeled) { mutableStateOf<PZPoint?>(allLabeled.firstOrNull()) }

    val baseMaxCoord = remember(allLabeled) {
        maxOf(2.2, (allLabeled.maxOfOrNull { maxOf(abs(it.value.re), abs(it.value.im)) } ?: 2.0) * 1.3)
    }
    val viewRadius = (baseMaxCoord / zoom).coerceIn(0.15, 200.0)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("✋ Двигать", if (isPanMode) AccentCyan else TextDim, if (isPanMode) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = true }
        QuickActionChip("🎯 Выбор", if (!isPanMode) AccentAmber else TextDim, if (!isPanMode) AccentAmber.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = false }
        QuickActionChip("−", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) { zoom = (zoom * 0.7).coerceIn(0.1, 40.0) }
        QuickActionChip("1:1", AccentEmerald, Color(0xFF1E293B), Modifier.weight(0.55f)) { zoom = 1.0; centerRe = 0.0; centerIm = 0.0 }
        QuickActionChip("+", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) { zoom = (zoom * 1.45).coerceIn(0.1, 40.0) }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("Ед. круг |z|=1", if (showUnitCircle) AccentAmber else TextDim, if (showUnitCircle) AccentAmber.copy(0.16f) else Color(0xFF1E293B), Modifier.weight(1f)) { showUnitCircle = !showUnitCircle }
        QuickActionChip("Лучи демпф. ζ", if (showDampingLines) AccentEmerald else TextDim, if (showDampingLines) AccentEmerald.copy(0.16f) else Color(0xFF1E293B), Modifier.weight(1f)) { showDampingLines = !showDampingLines }
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(selectedPoint?.color?.copy(alpha = 0.14f) ?: canvasBg)
            .border(1.dp, selectedPoint?.color ?: gridCol, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        val sp = selectedPoint
        if (sp != null) {
            val wn = sp.value.abs()
            val zeta = if (wn > 1e-9) -sp.value.re / wn else 0.0
            Column {
                Text("🎯 ${sp.type}:  λ = ${sp.value}", color = sp.color, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                Text("|λ| = ω_n = ${formatNumber(wn)}   •   демпфирование ζ = ${formatNumber(zeta)}", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
        } else {
            Text("✋ Тяните плоскость пальцем • Переключите «🎯 Выбор» чтобы инспектировать точку", color = TextDim, fontSize = 11.sp)
        }
    }

    val curPanMode by rememberUpdatedState(isPanMode)
    val curZoom by rememberUpdatedState(zoom)
    val curRadius by rememberUpdatedState(viewRadius)
    val curCRe by rememberUpdatedState(centerRe)
    val curCIm by rememberUpdatedState(centerIm)
    val curPoints by rememberUpdatedState(allLabeled)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(275.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) continue
                            val cx = size.width / 2f; val cy = size.height / 2f
                            val sc = (minOf(size.width, size.height) * 0.44f / curRadius.toFloat()).coerceAtLeast(1e-4f)
                            if (pressed.size >= 2) {
                                val zc = event.calculateZoom()
                                val pc = event.calculatePan()
                                zoom = (curZoom * zc).coerceIn(0.1, 40.0)
                                centerRe -= pc.x / sc
                                centerIm += pc.y / sc
                                pressed.forEach { it.consume() }
                            } else {
                                val ch = pressed[0]
                                if (curPanMode) {
                                    val d = ch.position - ch.previousPosition
                                    if (d != Offset.Zero) {
                                        centerRe -= d.x / sc
                                        centerIm += d.y / sc
                                    }
                                } else if (curPoints.isNotEmpty()) {
                                    val nearest = curPoints.minByOrNull { pt ->
                                        val px = cx + ((pt.value.re - curCRe) * sc).toFloat()
                                        val py = cy - ((pt.value.im - curCIm) * sc).toFloat()
                                        hypot(px - ch.position.x, py - ch.position.y)
                                    }
                                    if (nearest != null) selectedPoint = nearest
                                }
                                ch.consume()
                            }
                        }
                    }
                }
        ) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val sc = (minOf(size.width, size.height) * 0.44f / viewRadius.toFloat()).coerceAtLeast(1e-4f)
            val reMin = centerRe - (size.width / 2f) / sc
            val reMax = centerRe + (size.width / 2f) / sc
            val imMin = centerIm - (size.height / 2f) / sc
            val imMax = centerIm + (size.height / 2f) / sc

            fun px(re: Double) = cx + ((re - centerRe) * sc).toFloat()
            fun py(im: Double) = cy - ((im - centerIm) * sc).toFloat()

            val x0 = px(0.0)
            val y0 = py(0.0)

            // Зелёная левая полуплоскость Re < 0
            val splitX = x0.coerceIn(0f, size.width)
            if (splitX > 0f) drawRect(Color(0xFF10B981).copy(alpha = 0.08f), Offset(0f, 0f), Size(splitX, size.height))
            if (splitX < size.width) drawRect(Color(0xFFF87171).copy(alpha = 0.04f), Offset(splitX, 0f), Size(size.width - splitX, size.height))

            val step = computeNiceStep(viewRadius * 2.0, 6)
            val tickPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
            val yTickPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.LEFT }

            val xLabelY = y0.coerceIn(24f, size.height - 28f)
            val yLabelX = x0.coerceIn(6f, size.width - 54f)

            for (xv in generateNiceTicks(reMin, reMax, step)) {
                val x = px(xv)
                drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                if (abs(xv) > 1e-9 || abs(x0 - yLabelX) > 20f) {
                    drawLine(axisCol, Offset(x, xLabelY - 5f), Offset(x, xLabelY + 5f), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText(formatAxisTick(xv), x, xLabelY + 23f, tickPaint)
                }
            }
            for (yv in generateNiceTicks(imMin, imMax, step)) {
                val y = py(yv)
                drawLine(gridCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                if (abs(yv) > 1e-9) {
                    drawLine(axisCol, Offset(yLabelX - 5f, y), Offset(yLabelX + 5f, y), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText("${formatAxisTick(yv)}i", yLabelX + 8f, y + 7f, yTickPaint)
                }
            }

            clipRect {
                if (showDampingLines) {
                    val rayLen = maxOf(size.width, size.height) * 3f
                    for (angleDeg in listOf(45.0, 60.0)) {
                        val rad = Math.toRadians(angleDeg)
                        val dx = (-cos(rad) * rayLen).toFloat()
                        val dy = (sin(rad) * rayLen).toFloat()
                        drawLine(AccentEmerald.copy(alpha = 0.35f), Offset(x0, y0), Offset(x0 + dx, y0 - dy), strokeWidth = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                        drawLine(AccentEmerald.copy(alpha = 0.35f), Offset(x0, y0), Offset(x0 + dx, y0 + dy), strokeWidth = 1.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
                    }
                }
                if (showUnitCircle) {
                    drawCircle(AccentAmber.copy(alpha = 0.6f), radius = sc, center = Offset(x0, y0), style = Stroke(width = 1.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                }
                if (y0 in 0f..size.height) drawLine(axisCol, Offset(0f, y0), Offset(size.width, y0), strokeWidth = 2.2f)
                if (x0 in 0f..size.width) drawLine(axisCol, Offset(x0, 0f), Offset(x0, size.height), strokeWidth = 2.2f)

                selectedPoint?.let { sp ->
                    val sx = px(sp.value.re); val sy = py(sp.value.im)
                    drawLine(sp.color.copy(0.75f), Offset(sx, sy), Offset(sx, y0), strokeWidth = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                    drawLine(sp.color.copy(0.75f), Offset(sx, sy), Offset(x0, sy), strokeWidth = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                    drawCircle(sp.color.copy(0.28f), radius = 17f, center = Offset(sx, sy))
                }

                zeros.forEach { z ->
                    drawCircle(AccentAmber, radius = 9.5f, center = Offset(px(z.re), py(z.im)), style = Stroke(width = 3.4f))
                }
                closedPoles.forEach { p ->
                    drawCircle(Color(0xFF10B981), radius = 7f, center = Offset(px(p.re), py(p.im)))
                }
                openPoles.forEach { p ->
                    val x = px(p.re); val y = py(p.im)
                    val col = if (p.re < -1e-6) AccentCyan else Color(0xFFF87171)
                    val d = 9.5f
                    drawLine(col, Offset(x - d, y - d), Offset(x + d, y + d), strokeWidth = 4f, cap = StrokeCap.Round)
                    drawLine(col, Offset(x - d, y + d), Offset(x + d, y - d), strokeWidth = 4f, cap = StrokeCap.Round)
                }
            }
            drawContext.canvas.nativeCanvas.drawText("Re", size.width - 22f, xLabelY - 8f, tickPaint)
            drawContext.canvas.nativeCanvas.drawText("Im", yLabelX + 8f, 22f, yTickPaint)
        }
    }

    Text("✕ Полюса A (красн.=неуст.)   ○ Нули W(s)   ● Полюса LQR", color = TextDim, fontSize = 11.sp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text("Полюса A: ${openPoles.joinToString(", ")}", color = AccentCyan, fontSize = 11.sp)
        Text("Нули W(s): ${if (zeros.isEmpty()) "нет" else zeros.joinToString(", ")}", color = AccentAmber, fontSize = 11.sp)
        if (closedPoles.isNotEmpty()) {
            Text("Полюса LQR: ${closedPoles.joinToString(", ")}", color = AccentEmerald, fontSize = 11.sp)
        }
    }
}

// ============================================================================
// ВКЛАДКА 3: БОДЕ И ГОДОГРАФ НАЙКВИСТА (PAN + PINCH-ZOOM + КНОПКА «🎯 (-1,0)»)
// ============================================================================
private data class FreqAnalysisData(
    val omegas: DoubleArray,
    val logMin: Double,
    val logMax: Double,
    val magsDb: DoubleArray,
    val phasesDeg: DoubleArray,
    val wVals: Array<Complex>,
    val phaseMarginDeg: Double?,
    val gainCrossoverW: Double?,
    val gainMarginDb: Double?,
    val phaseCrossoverW: Double?
)

@Composable
private fun BodeNyquistTab(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>
) {
    var showNyquist by remember { mutableStateOf(false) }
    var isPanMode by remember { mutableStateOf(true) }
    var selectedIdx by remember(matA, matB, matC) { mutableStateOf<Int?>(null) }

    // Параметры камеры для Боде (сдвиг и зум по log10(ω))
    var bodeZoom by remember(matA, matB, matC) { mutableDoubleStateOf(1.0) }
    var bodeCenterLog by remember(matA, matB, matC) { mutableDoubleStateOf(0.0) }

    // Параметры камеры для Найквиста (полный 2D pan + zoom до 200×)
    var nyqZoom by remember(matA, matB, matC) { mutableDoubleStateOf(1.0) }
    var nyqCenterRe by remember(matA, matB, matC) { mutableDoubleStateOf(0.0) }
    var nyqCenterIm by remember(matA, matB, matC) { mutableDoubleStateOf(0.0) }

    val freqData = remember(matA, matB, matC) {
        runCatching {
            val tf = math.stateSpaceToTransferFunction(matA, matB, matC)
            val count = 360
            val logMin = -2.5 // 0.003 рад/с
            val logMax = 2.5  // 316 рад/с
            val omegas = DoubleArray(count) { i -> 10.0.pow(logMin + (logMax - logMin) * i / (count - 1)) }
            val magsDb = DoubleArray(count)
            val phasesDeg = DoubleArray(count)
            val wVals = Array(count) { Complex(0.0) }

            fun evalPoly(coeffs: DoubleArray, s: Complex): Complex {
                var r = Complex(0.0)
                for (c in coeffs) r = r * s + Complex(c, 0.0)
                return r
            }

            var prevPhase = 0.0
            for (i in 0 until count) {
                val jw = Complex(0.0, omegas[i])
                val num = evalPoly(tf.numCoeffs, jw)
                val den = evalPoly(tf.denCoeffs, jw)
                val w = if (den.abs() > 1e-12) num / den else Complex(0.0)
                wVals[i] = w
                magsDb[i] = 20.0 * log10(w.abs().coerceAtLeast(1e-6))
                var ph = Math.toDegrees(atan2(w.im, w.re))
                if (i > 0) {
                    while (ph - prevPhase > 180.0) ph -= 360.0
                    while (ph - prevPhase < -180.0) ph += 360.0
                }
                prevPhase = ph
                phasesDeg[i] = ph
            }

            var pm: Double? = null; var wc: Double? = null
            var gm: Double? = null; var wp: Double? = null
            for (i in 0 until count - 1) {
                if ((magsDb[i] >= 0.0 && magsDb[i + 1] <= 0.0) || (magsDb[i] <= 0.0 && magsDb[i + 1] >= 0.0)) {
                    val f = abs(magsDb[i]) / (abs(magsDb[i]) + abs(magsDb[i + 1]) + 1e-12)
                    val phCross = phasesDeg[i] + f * (phasesDeg[i + 1] - phasesDeg[i])
                    wc = omegas[i] + f * (omegas[i + 1] - omegas[i])
                    pm = 180.0 + phCross
                }
                if ((phasesDeg[i] >= -180.0 && phasesDeg[i + 1] <= -180.0) || (phasesDeg[i] <= -180.0 && phasesDeg[i + 1] >= -180.0)) {
                    val f = abs(phasesDeg[i] + 180.0) / (abs(phasesDeg[i] + 180.0) + abs(phasesDeg[i + 1] + 180.0) + 1e-12)
                    val dbCross = magsDb[i] + f * (magsDb[i + 1] - magsDb[i])
                    wp = omegas[i] + f * (omegas[i + 1] - omegas[i])
                    gm = -dbCross
                }
            }
            FreqAnalysisData(omegas, logMin, logMax, magsDb, phasesDeg, wVals, pm, wc, gm, wp)
        }.getOrNull()
    }

    if (freqData == null) {
        Text("Для Боде и Найквиста введите ненулевые A, B и C.", color = Color(0xFFF87171), fontSize = 12.sp)
        return
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QuickActionChip("ЛАЧХ / ЛФЧХ (Боде)", if (!showNyquist) AccentPurple else TextDim, if (!showNyquist) AccentPurple.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { showNyquist = false }
        QuickActionChip("Годограф Найквиста", if (showNyquist) AccentCyan else TextDim, if (showNyquist) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { showNyquist = true }
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    if (!showNyquist) {
        val totalLogSpan = freqData.logMax - freqData.logMin
        val visLogSpan = totalLogSpan / bodeZoom
        val visLogMin = (bodeCenterLog - visLogSpan / 2.0).coerceIn(freqData.logMin, freqData.logMax - visLogSpan)
        val visLogMax = visLogMin + visLogSpan

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            QuickActionChip("✋ Двигать", if (isPanMode) AccentCyan else TextDim, if (isPanMode) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = true }
            QuickActionChip("🎯 Курсор", if (!isPanMode) AccentAmber else TextDim, if (!isPanMode) AccentAmber.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { isPanMode = false }
            QuickActionChip("−", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) { bodeZoom = (bodeZoom / 1.4).coerceIn(1.0, 12.0) }
            QuickActionChip("1:1", AccentEmerald, Color(0xFF1E293B), Modifier.weight(0.55f)) { bodeZoom = 1.0; bodeCenterLog = 0.0; selectedIdx = null }
            QuickActionChip("+", TextWhite, Color(0xFF1E293B), Modifier.weight(0.45f)) { bodeZoom = (bodeZoom * 1.4).coerceIn(1.0, 12.0) }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(if (selectedIdx != null) AccentAmber.copy(alpha = 0.14f) else canvasBg)
                .border(1.dp, if (selectedIdx != null) AccentAmber else gridCol, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val idx = selectedIdx
            if (idx != null) {
                Text(
                    "🎯 ω = ${formatNumber(freqData.omegas[idx])} рад/с  |  L = ${formatNumber(freqData.magsDb[idx])} дБ  |  φ = ${formatNumber(freqData.phasesDeg[idx])}°",
                    color = TextWhite, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    if (isPanMode) "✋ Тяните Боде влево/вправо • Щипок — приблизить частоты ω"
                    else "🎯 Водите пальцем для замера (ω, дБ, °)",
                    color = TextDim, fontSize = 11.sp
                )
            }
        }

        val curPan by rememberUpdatedState(isPanMode)
        val curBZoom by rememberUpdatedState(bodeZoom)
        val curVisMin by rememberUpdatedState(visLogMin)
        val curVisSpan by rememberUpdatedState(visLogSpan)
        val curFD by rememberUpdatedState(freqData)

        val padL = 56f; val padR = 14f; val padT = 14f; val padB = 30f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(canvasBg)
                .border(1.dp, gridCol, RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) continue
                                val w = (size.width - padL - padR).coerceAtLeast(1f)
                                if (pressed.size >= 2) {
                                    val zc = event.calculateZoom()
                                    val pc = event.calculatePan()
                                    val nz = (curBZoom * zc).coerceIn(1.0, 12.0)
                                    val nSpan = (curFD.logMax - curFD.logMin) / nz
                                    bodeZoom = nz
                                    bodeCenterLog = (bodeCenterLog - (pc.x / w) * nSpan).coerceIn(curFD.logMin + nSpan / 2.0, curFD.logMax - nSpan / 2.0)
                                    pressed.forEach { it.consume() }
                                } else {
                                    val ch = pressed[0]
                                    if (curPan) {
                                        val d = ch.position - ch.previousPosition
                                        if (d != Offset.Zero) {
                                            bodeCenterLog = (bodeCenterLog - (d.x / w) * curVisSpan).coerceIn(curFD.logMin + curVisSpan / 2.0, curFD.logMax - curVisSpan / 2.0)
                                        }
                                    } else {
                                        val frac = ((ch.position.x - padL) / w).coerceIn(0f, 1f)
                                        val targetLog = curVisMin + frac * curVisSpan
                                        val norm = ((targetLog - curFD.logMin) / (curFD.logMax - curFD.logMin)).coerceIn(0.0, 1.0)
                                        selectedIdx = (norm * (curFD.omegas.size - 1)).roundToInt().coerceIn(0, curFD.omegas.lastIndex)
                                    }
                                    ch.consume()
                                }
                            }
                        }
                    }
            ) {
                val w = size.width - padL - padR
                val midY = (size.height - padB) / 2f + 4f
                val hTop = midY - padT - 10f
                val top2 = midY + 10f
                val hBot = size.height - padB - top2

                val rightPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.RIGHT }
                val centerPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }

                fun mapLogX(logW: Double) = padL + (((logW - visLogMin) / visLogSpan) * w).toFloat()

                for (dec in -3..3) {
                    val xDec = mapLogX(dec.toDouble())
                    if (xDec in padL..(padL + w)) {
                        drawLine(gridCol, Offset(xDec, padT), Offset(xDec, size.height - padB), strokeWidth = 1.4f)
                        drawLine(axisCol, Offset(xDec, size.height - padB - 2f), Offset(xDec, size.height - padB + 5f), strokeWidth = 2f)
                        val lbl = when (dec) { -2 -> "0.01"; -1 -> "0.1"; 0 -> "1"; 1 -> "10"; 2 -> "100"; else -> "10^$dec" }
                        drawContext.canvas.nativeCanvas.drawText(lbl, xDec, size.height - 6f, centerPaint)
                    }
                    for (sub in listOf(2, 3, 5)) {
                        val subLog = dec + log10(sub.toDouble())
                        val xSub = mapLogX(subLog)
                        if (xSub in padL..(padL + w)) {
                            drawLine(gridCol.copy(alpha = 0.45f), Offset(xSub, padT), Offset(xSub, size.height - padB), strokeWidth = 0.8f)
                            if (bodeZoom >= 2.0) {
                                drawContext.canvas.nativeCanvas.drawText(formatAxisTick(10.0.pow(subLog)), xSub, size.height - 6f, centerPaint)
                            }
                        }
                    }
                }

                val rawDbMin = (freqData.magsDb.minOrNull() ?: -40.0).coerceAtLeast(-100.0)
                val rawDbMax = (freqData.magsDb.maxOrNull() ?: 20.0).coerceAtMost(100.0)
                val dbMin = floor(rawDbMin / 20.0) * 20.0
                val dbMax = maxOf(dbMin + 20.0, ceil(rawDbMax / 20.0) * 20.0)
                fun mapDb(v: Double) = padT + (((dbMax - v.coerceIn(dbMin, dbMax)) / (dbMax - dbMin)) * hTop).toFloat()

                val dbStep = if (dbMax - dbMin > 100.0) 40.0 else 20.0
                for (dbv in generateNiceTicks(dbMin, dbMax, dbStep)) {
                    val py = mapDb(dbv)
                    val isZero = abs(dbv) < 1e-6
                    drawLine(if (isZero) AccentAmber.copy(0.75f) else gridCol, Offset(padL, py), Offset(padL + w, py), strokeWidth = if (isZero) 1.7f else 1f)
                    drawLine(axisCol, Offset(padL - 5f, py), Offset(padL + 2f, py), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText("${dbv.toInt()}дБ", padL - 7f, py + 7f, rightPaint)
                }

                drawLine(axisCol, Offset(padL, padT), Offset(padL, padT + hTop), strokeWidth = 2f)
                drawLine(axisCol, Offset(padL, midY), Offset(padL + w, midY), strokeWidth = 1.6f)
                drawLine(axisCol, Offset(padL, top2), Offset(padL, size.height - padB), strokeWidth = 2f)
                drawLine(axisCol, Offset(padL, size.height - padB), Offset(padL + w, size.height - padB), strokeWidth = 2f)

                val phMin = floor(minOf(-180.0, freqData.phasesDeg.minOrNull() ?: -180.0) / 45.0) * 45.0
                val phMax = ceil(maxOf(0.0, freqData.phasesDeg.maxOrNull() ?: 0.0) / 45.0) * 45.0
                val phStep = if (phMax - phMin > 225.0) 90.0 else 45.0
                fun mapPh(v: Double) = top2 + (((phMax - v.coerceIn(phMin, phMax)) / (phMax - phMin)) * hBot).toFloat()

                for (phv in generateNiceTicks(phMin, phMax, phStep)) {
                    val py = mapPh(phv)
                    val isCrit = abs(phv + 180.0) < 1e-6
                    drawLine(if (isCrit) Color(0xFFF87171).copy(0.8f) else gridCol, Offset(padL, py), Offset(padL + w, py), strokeWidth = if (isCrit) 1.7f else 1f)
                    drawLine(axisCol, Offset(padL - 5f, py), Offset(padL + 2f, py), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText("${phv.toInt()}°", padL - 7f, py + 7f, rightPaint)
                }

                clipRect(padL, padT, padL + w, size.height - padB) {
                    val magPath = Path(); val phPath = Path()
                    for (i in freqData.omegas.indices) {
                        val x = mapLogX(log10(freqData.omegas[i]))
                        val ym = mapDb(freqData.magsDb[i])
                        val yp = mapPh(freqData.phasesDeg[i])
                        if (i == 0) { magPath.moveTo(x, ym); phPath.moveTo(x, yp) }
                        else { magPath.lineTo(x, ym); phPath.lineTo(x, yp) }
                    }
                    drawPath(magPath, AccentCyan, style = Stroke(width = 3.8f, cap = StrokeCap.Round))
                    drawPath(phPath, AccentPurple, style = Stroke(width = 3.8f, cap = StrokeCap.Round))

                    selectedIdx?.let { idx ->
                        val cx = mapLogX(log10(freqData.omegas[idx]))
                        drawLine(AccentAmber, Offset(cx, padT), Offset(cx, size.height - padB), strokeWidth = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(7f, 5f)))
                        val pyM = mapDb(freqData.magsDb[idx]); val pyP = mapPh(freqData.phasesDeg[idx])
                        drawCircle(AccentCyan, radius = 7.5f, center = Offset(cx, pyM))
                        drawCircle(Color.White, radius = 3.2f, center = Offset(cx, pyM))
                        drawCircle(AccentPurple, radius = 7.5f, center = Offset(cx, pyP))
                        drawCircle(Color.White, radius = 3.2f, center = Offset(cx, pyP))
                    }
                }
            }
        }
    } else {
        // ГОДОГРАФ НАЙКВИСТА С ПОЛНЫМ 2D-СДВИГОМ, ЩИПКОМ И КНОПКОЙ «🎯 (-1,0)»
        val baseNyqR = remember(freqData) {
            maxOf(1.6, (freqData.wVals.maxOfOrNull { it.abs() } ?: 1.6).coerceAtMost(12.0) * 1.2)
        }
        val nyqR = (baseNyqR / nyqZoom).coerceIn(0.08, 120.0)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            QuickActionChip("✋ Двигать", if (isPanMode) AccentCyan else TextDim, if (isPanMode) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.95f)) { isPanMode = true }
            QuickActionChip("🎯 Точка", if (!isPanMode) AccentAmber else TextDim, if (!isPanMode) AccentAmber.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.85f)) { isPanMode = false }
            QuickActionChip("🎯 (-1,0)", Color(0xFFF87171), Color(0xFFF87171).copy(0.15f), Modifier.weight(0.9f)) {
                nyqCenterRe = -1.0; nyqCenterIm = 0.0; nyqZoom = (baseNyqR / 1.6).coerceIn(0.5, 60.0)
            }
            QuickActionChip("−", TextWhite, Color(0xFF1E293B), Modifier.weight(0.4f)) { nyqZoom = (nyqZoom * 0.65).coerceIn(0.1, 150.0) }
            QuickActionChip("1:1", AccentEmerald, Color(0xFF1E293B), Modifier.weight(0.45f)) { nyqZoom = 1.0; nyqCenterRe = 0.0; nyqCenterIm = 0.0 }
            QuickActionChip("+", TextWhite, Color(0xFF1E293B), Modifier.weight(0.4f)) { nyqZoom = (nyqZoom * 1.55).coerceIn(0.1, 150.0) }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(if (selectedIdx != null) AccentAmber.copy(alpha = 0.14f) else canvasBg)
                .border(1.dp, if (selectedIdx != null) AccentAmber else gridCol, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            val idx = selectedIdx
            if (idx != null) {
                val z = freqData.wVals[idx]
                Text(
                    "🎯 ω = ${formatNumber(freqData.omegas[idx])}  |  W(jω) = $z  |  |W| = ${formatNumber(z.abs())}",
                    color = TextWhite, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            } else {
                Text(
                    if (isPanMode) "✋ Тяните годограф пальцем • Нажмите «🎯 (-1,0)» для фокуса на (-1, 0)"
                    else "🎯 Коснитесь годографа или двигайте ползунок ω ниже",
                    color = TextDim, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }

        val curPan by rememberUpdatedState(isPanMode)
        val curNZoom by rememberUpdatedState(nyqZoom)
        val curNR by rememberUpdatedState(nyqR)
        val curNRe by rememberUpdatedState(nyqCenterRe)
        val curNIm by rememberUpdatedState(nyqCenterIm)
        val curFD by rememberUpdatedState(freqData)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(270.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(canvasBg)
                .border(1.dp, gridCol, RoundedCornerShape(12.dp))
                .padding(4.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) continue
                                val cx = size.width / 2f; val cy = size.height / 2f
                                val sc = (minOf(size.width, size.height) * 0.44f / curNR.toFloat()).coerceAtLeast(1e-4f)
                                if (pressed.size >= 2) {
                                    val zc = event.calculateZoom()
                                    val pc = event.calculatePan()
                                    nyqZoom = (curNZoom * zc).coerceIn(0.1, 150.0)
                                    nyqCenterRe -= pc.x / sc
                                    nyqCenterIm += pc.y / sc
                                    pressed.forEach { it.consume() }
                                } else {
                                    val ch = pressed[0]
                                    if (curPan) {
                                        val d = ch.position - ch.previousPosition
                                        if (d != Offset.Zero) {
                                            nyqCenterRe -= d.x / sc
                                            nyqCenterIm += d.y / sc
                                        }
                                    } else {
                                        val best = curFD.wVals.indices.minByOrNull { i ->
                                            val px = cx + ((curFD.wVals[i].re - curNRe) * sc).toFloat()
                                            val py = cy - ((curFD.wVals[i].im - curNIm) * sc).toFloat()
                                            hypot(px - ch.position.x, py - ch.position.y)
                                        }
                                        if (best != null) selectedIdx = best
                                    }
                                    ch.consume()
                                }
                            }
                        }
                    }
            ) {
                val cx = size.width / 2f; val cy = size.height / 2f
                val sc = (minOf(size.width, size.height) * 0.44f / nyqR.toFloat()).coerceAtLeast(1e-4f)
                val reMin = nyqCenterRe - (size.width / 2f) / sc
                val reMax = nyqCenterRe + (size.width / 2f) / sc
                val imMin = nyqCenterIm - (size.height / 2f) / sc
                val imMax = nyqCenterIm + (size.height / 2f) / sc

                fun px(re: Double) = (cx + ((re - nyqCenterRe) * sc).toFloat()).coerceIn(-4000f, 4000f)
                fun py(im: Double) = (cy - ((im - nyqCenterIm) * sc).toFloat()).coerceIn(-4000f, 4000f)

                val x0 = px(0.0); val y0 = py(0.0)
                val xLabelY = y0.coerceIn(24f, size.height - 28f)
                val yLabelX = x0.coerceIn(6f, size.width - 54f)

                val tickPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
                val yPaint = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.LEFT }

                val step = computeNiceStep(nyqR * 2.0, 6)
                for (xv in generateNiceTicks(reMin, reMax, step)) {
                    val x = px(xv)
                    drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    if (abs(xv) > 1e-9 || abs(x0 - yLabelX) > 20f) {
                        drawLine(axisCol, Offset(x, xLabelY - 5f), Offset(x, xLabelY + 5f), strokeWidth = 2f)
                        drawContext.canvas.nativeCanvas.drawText(formatAxisTick(xv), x, xLabelY + 23f, tickPaint)
                    }
                }
                for (yv in generateNiceTicks(imMin, imMax, step)) {
                    val y = py(yv)
                    drawLine(gridCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    if (abs(yv) > 1e-9) {
                        drawLine(axisCol, Offset(yLabelX - 5f, y), Offset(yLabelX + 5f, y), strokeWidth = 2f)
                        drawContext.canvas.nativeCanvas.drawText("${formatAxisTick(yv)}i", yLabelX + 8f, y + 7f, yPaint)
                    }
                }

                clipRect {
                    drawCircle(AccentAmber.copy(alpha = 0.55f), radius = sc, center = Offset(x0, y0), style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))))
                    if (y0 in 0f..size.height) drawLine(axisCol, Offset(0f, y0), Offset(size.width, y0), strokeWidth = 2f)
                    if (x0 in 0f..size.width) drawLine(axisCol, Offset(x0, 0f), Offset(x0, size.height), strokeWidth = 2f)

                    val nyqPath = Path(); val mirPath = Path()
                    var started = false
                    for (i in freqData.wVals.indices) {
                        val z = freqData.wVals[i]
                        if (abs(z.re - nyqCenterRe) > nyqR * 40 && abs(z.im - nyqCenterIm) > nyqR * 40) continue
                        val x = px(z.re); val y = py(z.im); val ym = py(-z.im)
                        if (!started) { nyqPath.moveTo(x, y); mirPath.moveTo(x, ym); started = true }
                        else { nyqPath.lineTo(x, y); mirPath.lineTo(x, ym) }
                    }
                    drawPath(nyqPath, AccentCyan, style = Stroke(width = 3.8f, cap = StrokeCap.Round))
                    drawPath(mirPath, AccentCyan.copy(alpha = 0.35f), style = Stroke(width = 2.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))

                    // Критическая точка (-1, 0)
                    val kx = px(-1.0); val ky = py(0.0)
                    drawCircle(Color(0xFFF87171), radius = 7.5f, center = Offset(kx, ky))
                    val critPaint = Paint().apply { color = Color(0xFFF87171).toArgb(); textSize = 22f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
                    drawContext.canvas.nativeCanvas.drawText("(-1,0)", kx, ky - 12f, critPaint)

                    selectedIdx?.let { idx ->
                        val sx = px(freqData.wVals[idx].re); val sy = py(freqData.wVals[idx].im)
                        drawLine(AccentAmber.copy(0.7f), Offset(x0, y0), Offset(sx, sy), strokeWidth = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                        drawCircle(AccentAmber, radius = 8.5f, center = Offset(sx, sy))
                        drawCircle(Color.White, radius = 3.5f, center = Offset(sx, sy))
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("ω:", color = AccentAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Slider(
                value = (selectedIdx ?: (freqData.omegas.size / 2)).toFloat(),
                onValueChange = { selectedIdx = it.roundToInt().coerceIn(0, freqData.omegas.lastIndex) },
                valueRange = 0f..(freqData.omegas.lastIndex.toFloat()),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                colors = SliderDefaults.colors(thumbColor = AccentAmber, activeTrackColor = AccentCyan)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text("Запасы устойчивости разомкнутой W(s):", color = AccentCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        val gmTxt = freqData.gainMarginDb?.let { "${formatNumber(it)} дБ (при ω = ${formatNumber(freqData.phaseCrossoverW ?: 0.0)})" } ?: "∞ (не пересекает −180°)"
        val pmTxt = freqData.phaseMarginDeg?.let { "${formatNumber(it)}° (при ω_c = ${formatNumber(freqData.gainCrossoverW ?: 0.0)})" } ?: "∞ (ЛАЧХ ниже 0 дБ)"
        Text("• Запас по амплитуде (GM): $gmTxt", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        Text("• Запас по фазе (PM): $pmTxt", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }
}