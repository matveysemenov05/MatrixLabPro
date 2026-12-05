package com.example.matrixlabpro

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

// ============================================================================
// 1. ЖИВОЙ ПАСПОРТ МАТРИЦЫ / СИСТЕМЫ (ПОД СЕТКОЙ В РЕАЛЬНОМ ВРЕМЕНИ)
// ============================================================================
private data class PassportPill(
    val text: String,
    val color: Color
)

@Composable
fun LivePassportStrip(
    math: MatrixMath,
    mainTab: Int,
    activeName: String,
    activeData: List<List<String>>,
    viewA: List<List<String>>,
    viewB: List<List<String>>,
    viewC: List<List<String>>
) {
    var pills by remember { mutableStateOf<List<PassportPill>>(emptyList()) }

    LaunchedEffect(mainTab, activeName, activeData, viewA, viewB, viewC) {
        delay(60)
        val computed = withContext(Dispatchers.Default) {
            runCatching {
                if (mainTab == 0) {
                    val m = parse(activeData)
                    val rows = m.size
                    val cols = m.firstOrNull()?.size ?: 0
                    if (rows == 0 || cols == 0) return@runCatching emptyList<PassportPill>()
                    val rk = math.rank(m)
                    if (rows == cols) {
                        val det = math.determinant(m) ?: 0.0
                        val tr = math.trace(m) ?: 0.0
                        val invertible = abs(det) > 1e-8
                        listOf(
                            PassportPill("det=${formatNumber(det)}", if (invertible) AccentCyan else AccentAmber),
                            PassportPill("rk=$rk/$rows", AccentPurple),
                            PassportPill("Tr=${formatNumber(tr)}", TextWhite),
                            PassportPill(if (invertible) "${activeName}⁻¹ ✓" else "Вырожд. ✕", if (invertible) AccentEmerald else Color(0xFFF87171))
                        )
                    } else {
                        val fn = math.norm(m)
                        listOf(
                            PassportPill("${rows}×$cols", TextDim),
                            PassportPill("rk=$rk/${min(rows, cols)}", AccentPurple),
                            PassportPill("‖${activeName}‖_F=${formatNumber(fn)}", AccentCyan)
                        )
                    }
                } else {
                    val a = parse(viewA)
                    val b = parse(viewB)
                    val c = parse(viewC)
                    val n = a.size
                    if (n == 0 || a.any { it.size != n }) return@runCatching emptyList<PassportPill>()
                    val allZeroA = a.all { row -> row.all { abs(it) < 1e-12 } }
                    val eigs = math.eigenvalues(a)
                    val maxRe = eigs.maxOfOrNull { it.re } ?: 0.0
                    val stabPill = when {
                        allZeroA -> PassportPill("⚪ A = 0", TextDim)
                        maxRe < -1e-7 -> PassportPill("🟢 Устойчива", AccentEmerald)
                        maxRe > 1e-7 -> PassportPill("🔴 Неустойчива", Color(0xFFF87171))
                        else -> PassportPill("🟡 На границе", AccentAmber)
                    }
                    val rkC = runCatching { math.rank(math.controllability(a, b)) }.getOrDefault(0)
                    val rkO = runCatching { math.rank(math.observability(a, c)) }.getOrDefault(0)
                    listOf(
                        stabPill,
                        PassportPill(if (rkC == n) "Упр ✓" else "Упр $rkC/$n", if (rkC == n) AccentCyan else AccentAmber),
                        PassportPill(if (rkO == n) "Набл ✓" else "Набл $rkO/$n", if (rkO == n) AccentPurple else AccentAmber)
                    )
                }
            }.getOrDefault(emptyList())
        }
        pills = computed
    }

    if (pills.isEmpty()) return

    val stripBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0C1526)
    val stripBorder = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF22324D)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(stripBg)
            .border(1.dp, stripBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        pills.forEach { pill ->
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(pill.color.copy(alpha = if (appIsLightTheme) 0.13f else 0.15f))
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Text(
                    text = pill.text,
                    color = pill.color,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
            }
        }
    }
}

// ============================================================================
// 2. СРАВНЕНИЕ «ДО vs ПОСЛЕ РЕГУЛЯТОРА» (ГРАФИК + ПРИМЕНЕНИЕ A ← A − BK)
// ============================================================================
data class ClosedLoopCompareData(
    val aOpen: Array<DoubleArray>,
    val aClosed: Array<DoubleArray>,
    val isDiscrete: Boolean,
    val label: String
)

private fun matVecMul(a: Array<DoubleArray>, x: DoubleArray): DoubleArray {
    val n = a.size
    return DoubleArray(n) { i ->
        var s = 0.0
        for (j in 0 until n) s += a[i][j] * x[j]
        s
    }
}

private fun simulateOpenVsClosed(
    aMat: Array<DoubleArray>,
    isDiscrete: Boolean,
    horizon: Double,
    useNorm: Boolean,
    clampCap: Double = 25.0
): List<Pair<Double, Double>> {
    val n = aMat.size
    val x = DoubleArray(n) { if (it == 0) 1.0 else 0.0 }
    fun readVal(v: DoubleArray): Double {
        val raw = if (useNorm) {
            var s = 0.0; for (c in v) s += c * c; sqrt(s)
        } else v[0]
        return when {
            !raw.isFinite() -> clampCap
            raw > clampCap -> clampCap
            raw < -clampCap -> -clampCap
            else -> raw
        }
    }

    val out = mutableListOf<Pair<Double, Double>>()
    if (isDiscrete) {
        val steps = horizon.toInt().coerceIn(5, 80)
        out.add(0.0 to readVal(x))
        var cur = x
        for (k in 1..steps) {
            val nxt = matVecMul(aMat, cur)
            val normNxt = sqrt(nxt.sumOf { it * it })
            cur = if (!normNxt.isFinite() || normNxt > 1e6) DoubleArray(n) { clampCap } else nxt
            out.add(k.toDouble() to readVal(cur))
        }
    } else {
        val steps = 220
        val dt = horizon / steps
        out.add(0.0 to readVal(x))
        var cur = x
        for (k in 1..steps) {
            val k1 = matVecMul(aMat, cur)
            val x2 = DoubleArray(n) { cur[it] + 0.5 * dt * k1[it] }
            val k2 = matVecMul(aMat, x2)
            val x3 = DoubleArray(n) { cur[it] + 0.5 * dt * k2[it] }
            val k3 = matVecMul(aMat, x3)
            val x4 = DoubleArray(n) { cur[it] + dt * k3[it] }
            val k4 = matVecMul(aMat, x4)
            val nxt = DoubleArray(n) { cur[it] + (dt / 6.0) * (k1[it] + 2.0 * k2[it] + 2.0 * k3[it] + k4[it]) }
            val normNxt = sqrt(nxt.sumOf { it * it })
            cur = if (!normNxt.isFinite() || normNxt > 1e6) DoubleArray(n) { clampCap } else nxt
            out.add((k * dt) to readVal(cur))
        }
    }
    return out
}

@Composable
fun ClosedLoopCompareDialog(
    math: MatrixMath,
    data: ClosedLoopCompareData,
    onDismiss: () -> Unit,
    onApplyClosedLoopA: (Array<DoubleArray>) -> Unit
) {
    var useNorm by remember { mutableStateOf(true) }
    var horizon by remember(data.isDiscrete) { mutableStateOf(if (data.isDiscrete) 25.0 else 10.0) }

    val openMetric = remember(data) {
        val eigs = math.eigenvalues(data.aOpen)
        if (data.isDiscrete) {
            val rho = eigs.maxOfOrNull { it.abs() } ?: 0.0
            Triple("ρ(A) = ${formatNumber(rho)}", rho < 1.0 - 1e-6, rho)
        } else {
            val mx = eigs.maxOfOrNull { it.re } ?: 0.0
            Triple("max Re = ${formatNumber(mx)}", mx < -1e-6, mx)
        }
    }
    val closedMetric = remember(data) {
        val eigs = math.eigenvalues(data.aClosed)
        if (data.isDiscrete) {
            val rho = eigs.maxOfOrNull { it.abs() } ?: 0.0
            Triple("ρ(A−BK) = ${formatNumber(rho)}", rho < 1.0 - 1e-6, rho)
        } else {
            val mx = eigs.maxOfOrNull { it.re } ?: 0.0
            Triple("max Re = ${formatNumber(mx)}", mx < -1e-6, mx)
        }
    }

    val closedPts = remember(data, horizon, useNorm) {
        simulateOpenVsClosed(data.aClosed, data.isDiscrete, horizon, useNorm, clampCap = 50.0)
    }
    val closedMax = remember(closedPts) {
        max(1.5, closedPts.maxOfOrNull { abs(it.second) } ?: 1.5)
    }
    val openCap = remember(closedMax) { max(4.0, closedMax * 2.2) }
    val openPts = remember(data, horizon, useNorm, openCap) {
        simulateOpenVsClosed(data.aOpen, data.isDiscrete, horizon, useNorm, clampCap = openCap)
    }

    val borderCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)
    val plotBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.95f),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.2.dp, borderCol)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("До vs После регулятора K", color = TextWhite, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${data.label} • x(0) = [1, 0, …]ᵀ", color = TextDim, fontSize = 11.sp)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF1E293B))
                            .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("✕", color = TextWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                }

                // Сравнительные бейджи ДО и ПОСЛЕ (цвета строго совпадают с линиями на графике)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val openCol = Color(0xFFF87171)
                    val clCol = AccentEmerald
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(openCol.copy(alpha = 0.13f))
                            .border(1.dp, openCol.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                            .padding(8.dp)
                    ) {
                        Text("--- ДО (без K)", color = openCol, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${openMetric.first} ${if (openMetric.second) "✅" else "⚠️"}", color = TextWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                    Column(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                            .background(clCol.copy(alpha = 0.16f))
                            .border(1.2.dp, clCol.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                            .padding(8.dp)
                    ) {
                        Text("━━ ПОСЛЕ (A − BK)", color = clCol, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${closedMetric.first} ${if (closedMetric.second) "✅" else "⚠️"}", color = TextWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                }

                // Переключатели режима и горизонта
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickActionChip("‖x‖ (норма)", if (useNorm) AccentCyan else TextDim, if (useNorm) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { useNorm = true }
                    QuickActionChip("x₁(t)", if (!useNorm) AccentPurple else TextDim, if (!useNorm) AccentPurple.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { useNorm = false }
                    val opts = if (data.isDiscrete) listOf(15.0, 25.0, 45.0) else listOf(5.0, 10.0, 20.0)
                    opts.forEach { h ->
                        val lbl = if (data.isDiscrete) "${h.toInt()}ш" else "${h.toInt()}с"
                        val sel = abs(horizon - h) < 0.1
                        QuickActionChip(lbl, if (sel) AccentEmerald else TextDim, if (sel) AccentEmerald.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.62f)) { horizon = h }
                    }
                }

                // График
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(235.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(plotBg)
                        .border(1.dp, borderCol, RoundedCornerShape(12.dp))
                        .padding(6.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val padL = 42.dp.toPx()
                        val padR = 12.dp.toPx()
                        val padT = 12.dp.toPx()
                        val padB = 24.dp.toPx()
                        val w = (size.width - padL - padR).coerceAtLeast(10f)
                        val h = (size.height - padT - padB).coerceAtLeast(10f)

                        val allY = openPts.map { it.second } + closedPts.map { it.second }
                        var yMin = (allY.minOrNull() ?: 0.0).coerceAtMost(0.0)
                        var yMax = (allY.maxOrNull() ?: 1.0).coerceAtLeast(1.1)
                        val span = (yMax - yMin).coerceAtLeast(0.5)
                        yMin -= span * 0.08
                        yMax += span * 0.08

                        fun mapX(t: Double): Float = padL + ((t / horizon).toFloat().coerceIn(0f, 1f)) * w
                        fun mapY(y: Double): Float = padT + (1f - ((y - yMin) / (yMax - yMin)).toFloat().coerceIn(0f, 1f)) * h

                        val gridColor = if (appIsLightTheme) Color(0xFFE2E8F0) else Color(0xFF1E2D45)
                        val axisColor = if (appIsLightTheme) Color(0xFF64748B) else Color(0xFF475569)
                        val labelPaint = Paint().apply {
                            color = (if (appIsLightTheme) Color(0xFF475569) else Color(0xFF94A3B8)).toArgb()
                            textSize = 9.5.sp.toPx()
                            isAntiAlias = true
                        }

                        // Сетка
                        for (i in 0..4) {
                            val gy = padT + h * i / 4f
                            drawLine(gridColor, Offset(padL, gy), Offset(padL + w, gy), strokeWidth = 1f)
                            val yVal = yMax - (yMax - yMin) * i / 4.0
                            drawContext.canvas.nativeCanvas.drawText(formatNumber(yVal), 4f, gy + 4f, labelPaint)

                            val gx = padL + w * i / 4f
                            drawLine(gridColor, Offset(gx, padT), Offset(gx, padT + h), strokeWidth = 1f)
                            val tVal = horizon * i / 4.0
                            val tLbl = if (data.isDiscrete) tVal.toInt().toString() else formatNumber(tVal)
                            drawContext.canvas.nativeCanvas.drawText(tLbl, gx - 8f, padT + h + 16f, labelPaint)
                        }

                        // Ось y = 0
                        val y0 = mapY(0.0)
                        drawLine(axisColor, Offset(padL, y0), Offset(padL + w, y0), strokeWidth = 1.6f)
                        drawLine(axisColor, Offset(padL, padT), Offset(padL, padT + h), strokeWidth = 1.6f)

                        // Кривая ДО (пунктир красная/оранжевая)
                        val openPath = Path()
                        openPts.forEachIndexed { idx, (t, y) ->
                            val px = mapX(t); val py = mapY(y)
                            if (idx == 0) openPath.moveTo(px, py) else openPath.lineTo(px, py)
                        }
                        drawPath(
                            path = openPath,
                            color = Color(0xFFF87171),
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f))
                        )

                        // Кривая ПОСЛЕ (сплошная зелёная)
                        val clPath = Path()
                        closedPts.forEachIndexed { idx, (t, y) ->
                            val px = mapX(t); val py = mapY(y)
                            if (idx == 0) clPath.moveTo(px, py) else clPath.lineTo(px, py)
                        }
                        drawPath(
                            path = clPath,
                            color = AccentEmerald,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        )
                        if (data.isDiscrete) {
                            closedPts.forEach { (t, y) ->
                                drawCircle(AccentEmerald, radius = 3.2.dp.toPx(), center = Offset(mapX(t), mapY(y)))
                            }
                        }
                    }
                }

                // Кнопка замкнуть систему в 1 клик
                Button(
                    onClick = {
                        onApplyClosedLoopA(data.aClosed)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald.copy(alpha = 0.2f)),
                    border = BorderStroke(1.2.dp, AccentEmerald)
                ) {
                    Text("⚡ Применить замкнутую систему: A ← A − BK", color = AccentEmerald, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                }
            }
        }
    }
}
