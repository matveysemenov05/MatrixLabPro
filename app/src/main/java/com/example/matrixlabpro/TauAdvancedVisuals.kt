package com.example.matrixlavultimateedition

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import kotlin.random.Random

private fun niceStepAdv(range: Double, target: Int = 5): Double {
    if (!range.isFinite() || range <= 1e-12) return 1.0
    val rough = range / target.coerceAtLeast(2)
    val exp = floor(log10(rough))
    val frac = rough / 10.0.pow(exp)
    val nf = when {
        frac <= 1.2 -> 1.0
        frac <= 2.4 -> 2.0
        frac <= 5.5 -> 5.0
        else -> 10.0
    }
    return nf * 10.0.pow(exp)
}

private fun niceTicksAdv(minV: Double, maxV: Double, step: Double): List<Double> {
    if (step <= 0.0 || !minV.isFinite() || !maxV.isFinite()) return emptyList()
    val s = ceil(minV / step - 1e-9).toInt()
    val e = floor(maxV / step + 1e-9).toInt()
    if (e - s > 34) return emptyList()
    return (s..e).map { k -> val v = k * step; if (abs(v) < step * 1e-6) 0.0 else v }
}

private fun fmtTickAdv(v: Double): String {
    if (!v.isFinite()) return ""
    if (abs(v) < 1e-9) return "0"
    val r = round(v)
    return if (abs(v - r) < 1e-6 && abs(r) < 1e6) r.toLong().toString() else formatNumber(v)
}

// ============================================================================
// ГЛАВНОЕ ОКНО: ЛАБОРАТОРИЯ ТАУ (ФАЗОВЫЙ ПОРТРЕТ, МИХАЙЛОВ, НАБЛЮДАТЕЛЬ)
// ============================================================================
@Composable
fun TauAdvancedLabDialog(
    math: MatrixMath,
    viewA: List<List<String>>,
    viewB: List<List<String>>,
    viewC: List<List<String>>,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Фазовый 2×2, 1 = Михайлов, 2 = Наблюдатель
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
                .heightIn(max = 760.dp),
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
                        Text("🧪 Лаборатория ТАУ • Ultimate", color = TextWhite, fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Фазовый портрет • Годограф Михайлова • Наблюдатель", color = TextDim, fontSize = 11.sp)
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
                    CategoryPill("🌀 Фазовый 2×2", tab == 0, AccentCyan, Modifier.weight(1.1f)) { tab = 0 }
                    CategoryPill("🐌 Михайлов", tab == 1, AccentPurple, Modifier.weight(1f)) { tab = 1 }
                    CategoryPill("📡 Наблюдатель", tab == 2, AccentAmber, Modifier.weight(1.15f)) { tab = 2 }
                }

                if (parsed == null) {
                    Text("Некорректные числа в матрицах A, B или C.", color = Color(0xFFF87171))
                } else {
                    val (matA, matB, matC) = parsed
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (tab) {
                            0 -> PhasePortraitTab(math, matA)
                            1 -> MikhailovPlotTab(math, matA)
                            else -> ObserverNoiseSimTab(math, matA, matB, matC)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// 1. ИНТЕРАКТИВНЫЙ ФАЗОВЫЙ ПОРТРЕТ (2×2): ПОЛЕ + СОБСТВ. ПРЯМЫЕ + ТАП ТРАЕКТОРИЙ
// ============================================================================
@Composable
private fun PhasePortraitTab(math: MatrixMath, matA: Array<DoubleArray>) {
    val a11 = matA[0][0]; val a12 = matA[0][1]
    val a21 = matA[1][0]; val a22 = matA[1][1]
    val sub2 = remember(a11, a12, a21, a22) { arrayOf(doubleArrayOf(a11, a12), doubleArrayOf(a21, a22)) }

    val tr = a11 + a22
    val det = a11 * a22 - a12 * a21
    val disc = tr * tr - 4.0 * det

    val pointType = remember(tr, det, disc, a12, a21) {
        when {
            abs(det) < 1e-8 -> Pair("Вырожденная особая точка (det = 0)", AccentAmber)
            det < -1e-8 -> Pair("Седло (неустойчивая особая точка)", Color(0xFFF87171))
            disc < -1e-7 -> when {
                abs(tr) < 1e-6 -> Pair("Центр (нейтрально устойчивые циклы)", AccentCyan)
                tr < 0 -> Pair("Устойчивый фокус (спираль к 0)", AccentEmerald)
                else -> Pair("Неустойчивый фокус (спираль от 0)", Color(0xFFF87171))
            }
            abs(disc) <= 1e-7 -> {
                val kind = if (abs(a12) < 1e-7 && abs(a21) < 1e-7) "Дикритический узел" else "Вырожденный узел (Жордан)"
                if (tr < 0) Pair("Устойчивый: $kind", AccentEmerald) else Pair("Неустойчивый: $kind", Color(0xFFF87171))
            }
            tr < 0 -> Pair("Устойчивый узел (все траектории ➔ 0)", AccentEmerald)
            else -> Pair("Неустойчивый узел (траектории от 0)", Color(0xFFF87171))
        }
    }

    val realEigDirs = remember(sub2, disc) {
        if (disc < -1e-6) emptyList()
        else {
            val l1 = (tr + sqrt(maxOf(0.0, disc))) / 2.0
            val l2 = (tr - sqrt(maxOf(0.0, disc))) / 2.0
            listOf(l1, l2).distinctBy { round(it * 1000) }.mapNotNull { lam ->
                val vx = if (abs(a12) > 1e-7 || abs(a11 - lam) > 1e-7) {
                    if (abs(a12) >= abs(a11 - lam)) Pair(a12, lam - a11) else Pair(lam - a22, a21)
                } else Pair(1.0, 0.0)
                val len = hypot(vx.first, vx.second)
                if (len > 1e-9) Triple(lam, vx.first / len, vx.second / len) else null
            }
        }
    }

    var viewRadius by remember { mutableDoubleStateOf(3.2) }
    var showField by remember { mutableStateOf(true) }
    val userSeeds = remember(sub2) { mutableStateListOf<Pair<Double, Double>>() }

    val defaultSeeds = remember {
        val list = mutableListOf<Pair<Double, Double>>()
        for (k in 0 until 8) {
            val ang = k * Math.PI / 4.0 + 0.15
            list.add(Pair(2.3 * cos(ang), 2.3 * sin(ang)))
        }
        list
    }

    if (matA.size > 2) {
        Text("ℹ️ Матрица A имеет размер ${matA.size}×${matA.size} — строится фазовый портрет главной подматрицы 2×2.", color = AccentAmber, fontSize = 11.sp)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(pointType.second.copy(alpha = 0.14f))
            .border(1.dp, pointType.second, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Column {
            Text("🌀 Тип особой точки (0, 0): ${pointType.first}", color = pointType.second, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("Tr(A) = ${formatNumber(tr)}  •  det(A) = ${formatNumber(det)}  •  Δ = ${formatNumber(disc)}", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("🔍 −", TextWhite, Color(0xFF1E293B), Modifier.weight(0.55f)) { viewRadius = (viewRadius * 1.4).coerceIn(1.0, 20.0) }
        QuickActionChip("1:1", AccentCyan, Color(0xFF1E293B), Modifier.weight(0.55f)) { viewRadius = 3.2 }
        QuickActionChip("🔍 +", TextWhite, Color(0xFF1E293B), Modifier.weight(0.55f)) { viewRadius = (viewRadius / 1.4).coerceIn(1.0, 20.0) }
        QuickActionChip("Поле ↗", if (showField) AccentEmerald else TextDim, if (showField) AccentEmerald.copy(0.16f) else Color(0xFF1E293B), Modifier.weight(0.8f)) { showField = !showField }
        QuickActionChip("🧹 Точки (${userSeeds.size})", Color(0xFFF87171), Color(0xFF2A1621), Modifier.weight(1f)) { userSeeds.clear() }
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    val curR by rememberUpdatedState(viewRadius)

    Text("👆 Нажми в любую точку плоскости, чтобы запустить фазовую траекторию x(t)!", color = TextDim, fontSize = 11.sp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(285.dp)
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
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: continue
                            if (ch.pressed && !ch.previousPressed) {
                                val cx = size.width / 2f; val cy = size.height / 2f
                                val sc = minOf(size.width, size.height) * 0.44f / curR.toFloat()
                                val x0 = ((ch.position.x - cx) / sc).toDouble()
                                val y0 = ((cy - ch.position.y) / sc).toDouble()
                                userSeeds.add(Pair(x0, y0))
                                if (userSeeds.size > 16) userSeeds.removeAt(0)
                                ch.consume()
                            }
                        }
                    }
                }
        ) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val sc = minOf(size.width, size.height) * 0.44f / viewRadius.toFloat()
            val xMax = (size.width / 2f) / sc
            val yMax = (size.height / 2f) / sc
            fun px(x: Double) = cx + (x * sc).toFloat()
            fun py(y: Double) = cy - (y * sc).toFloat()

            val tickP = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
            val yTickP = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.LEFT }

            val step = niceStepAdv(viewRadius * 2.0, 6)
            for (xv in niceTicksAdv(-xMax.toDouble(), xMax.toDouble(), step)) {
                val x = px(xv)
                drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                if (abs(xv) > 1e-9) {
                    drawLine(axisCol, Offset(x, cy - 5f), Offset(x, cy + 5f), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText(fmtTickAdv(xv), x, cy + 23f, tickP)
                }
            }
            for (yv in niceTicksAdv(-yMax.toDouble(), yMax.toDouble(), step)) {
                val y = py(yv)
                drawLine(gridCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                if (abs(yv) > 1e-9) {
                    drawLine(axisCol, Offset(cx - 5f, y), Offset(cx + 5f, y), strokeWidth = 2f)
                    drawContext.canvas.nativeCanvas.drawText(fmtTickAdv(yv), cx + 8f, y + 7f, yTickP)
                }
            }
            drawLine(axisCol, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
            drawLine(axisCol, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)
            drawContext.canvas.nativeCanvas.drawText("x₁", size.width - 20f, cy - 8f, tickP)
            drawContext.canvas.nativeCanvas.drawText("x₂", cx + 10f, 22f, yTickP)

            clipRect {
                // 1. Векторное поле направлений (стрелочки)
                if (showField) {
                    val fieldCol = axisCol.copy(alpha = 0.45f)
                    val nx = 11; val ny = 9
                    for (ix in 0 until nx) {
                        for (iy in 0 until ny) {
                            val gx = -xMax + (2.0 * xMax) * (ix + 0.5) / nx
                            val gy = -yMax + (2.0 * yMax) * (iy + 0.5) / ny
                            val dx = a11 * gx + a12 * gy
                            val dy = a21 * gx + a22 * gy
                            val norm = hypot(dx, dy)
                            if (norm < 1e-9) continue
                            val ux = (dx / norm).toFloat(); val uy = (-dy / norm).toFloat()
                            val len = 14f
                            val p0 = Offset(px(gx) - ux * len * 0.45f, py(gy) - uy * len * 0.45f)
                            val p1 = Offset(px(gx) + ux * len * 0.55f, py(gy) + uy * len * 0.55f)
                            drawLine(fieldCol, p0, p1, strokeWidth = 1.6f)
                            val head = 5.5f
                            val ax = -ux * head - uy * head * 0.5f; val ay = -uy * head + ux * head * 0.5f
                            val bx = -ux * head + uy * head * 0.5f; val by = -uy * head - ux * head * 0.5f
                            drawLine(fieldCol, p1, Offset(p1.x + ax, p1.y + ay), strokeWidth = 1.5f)
                            drawLine(fieldCol, p1, Offset(p1.x + bx, p1.y + by), strokeWidth = 1.5f)
                        }
                    }
                }

                // 2. Прямые собственных векторов
                val eigLen = maxOf(size.width, size.height) * 1.5f
                realEigDirs.forEachIndexed { idx, (_, vx, vy) ->
                    val col = if (idx == 0) AccentPurple else AccentAmber
                    drawLine(
                        col.copy(alpha = 0.8f),
                        Offset(cx - (vx * eigLen).toFloat(), cy + (vy * eigLen).toFloat()),
                        Offset(cx + (vx * eigLen).toFloat(), cy - (vy * eigLen).toFloat()),
                        strokeWidth = 2.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 6f))
                    )
                }

                // 3. Интегрирование траекторий методом Рунге-Кутты 4-го порядка (вперёд и назад)
                fun integrateAndDraw(x0: Double, y0: Double, color: Color, strokeW: Float, isUser: Boolean) {
                    val speedScale = maxOf(1.0, hypot(a11, a12) + hypot(a21, a22))
                    val baseDt = (0.04 / speedScale).coerceIn(0.005, 0.04)
                    val limitR = viewRadius * 4.0

                    fun traceDir(sign: Double): Path {
                        val path = Path()
                        var x = x0; var y = y0
                        path.moveTo(px(x), py(y))
                        val dt = baseDt * sign
                        for (step in 0 until 240) {
                            val k1x = a11 * x + a12 * y; val k1y = a21 * x + a22 * y
                            val x2 = x + 0.5 * dt * k1x; val y2 = y + 0.5 * dt * k1y
                            val k2x = a11 * x2 + a12 * y2; val k2y = a21 * x2 + a22 * y2
                            val x3 = x + 0.5 * dt * k2x; val y3 = y + 0.5 * dt * k2y
                            val k3x = a11 * x3 + a12 * y3; val k3y = a21 * x3 + a22 * y3
                            val x4 = x + dt * k3x; val y4 = y + dt * k3y
                            val k4x = a11 * x4 + a12 * y4; val k4y = a21 * x4 + a22 * y4
                            x += (dt / 6.0) * (k1x + 2 * k2x + 2 * k3x + k4x)
                            y += (dt / 6.0) * (k1y + 2 * k2y + 2 * k3y + k4y)
                            if (!x.isFinite() || !y.isFinite() || hypot(x, y) > limitR) break
                            path.lineTo(px(x), py(y))
                            if (hypot(k1x, k1y) < 1e-4 && hypot(x, y) < 0.02) break
                        }
                        return path
                    }

                    drawPath(traceDir(-1.0), color.copy(alpha = if (isUser) 0.45f else 0.25f), style = Stroke(width = strokeW * 0.8f))
                    drawPath(traceDir(1.0), color, style = Stroke(width = strokeW, cap = StrokeCap.Round))
                    if (isUser) {
                        drawCircle(AccentAmber, radius = 7.5f, center = Offset(px(x0), py(y0)))
                        drawCircle(Color.White, radius = 3f, center = Offset(px(x0), py(y0)))
                    }
                }

                defaultSeeds.forEach { (sx, sy) -> integrateAndDraw(sx, sy, AccentCyan.copy(alpha = 0.65f), 2.3f, false) }
                userSeeds.forEach { (sx, sy) -> integrateAndDraw(sx, sy, AccentAmber, 3.8f, true) }

                // Особая точка (0, 0)
                drawCircle(pointType.second, radius = 6.5f, center = Offset(cx, cy))
            }
        }
    }

    if (realEigDirs.isNotEmpty()) {
        Text(
            "Собственные направления (пунктир): " + realEigDirs.joinToString("  |  ") { (l, vx, vy) ->
                "λ=${formatNumber(l)}: [${formatNumber(vx)}, ${formatNumber(vy)}]ᵀ"
            },
            color = AccentPurple, fontSize = 11.sp, fontFamily = FontFamily.Monospace
        )
    }
}

// ============================================================================
// 2. ГОДОГРАФ МИХАЙЛОВА D(jω) С ПОДСЧЁТОМ КВАДРАНТОВ И ПОЛЗУНКОМ ω
// ============================================================================
private data class MikhailovData(
    val n: Int,
    val coeffs: DoubleArray, // [1, a1, ..., an]
    val omegas: DoubleArray,
    val pts: Array<Complex>,
    val totalAngleDeg: Double,
    val quadrantsPassed: Double,
    val hitZero: Boolean,
    val isStableMikhailov: Boolean
)

@Composable
private fun MikhailovPlotTab(math: MatrixMath, matA: Array<DoubleArray>) {
    var compressedView by remember { mutableStateOf(true) }
    var selectedIdx by remember(matA) { mutableIntStateOf(60) }

    val mData = remember(matA) {
        val n = matA.size
        val cTail = characteristicPolynomialCoefficients(matA)
        val coeffs = DoubleArray(n + 1) { if (it == 0) 1.0 else cTail[it - 1] }
        val eigs = runCatching { math.eigenvalues(matA) }.getOrDefault(emptyList())
        val maxEig = maxOf(2.0, eigs.maxOfOrNull { it.abs() } ?: 2.0)
        val wMax = maxEig * 3.5
        val count = 320
        val omegas = DoubleArray(count) { i ->
            val u = i.toDouble() / (count - 1)
            wMax * u * u // плотная сетка возле 0 и быстрый рост до wMax
        }
        val pts = Array(count) { i ->
            val jw = Complex(0.0, omegas[i])
            var r = Complex(0.0)
            for (c in coeffs) r = r * jw + Complex(c, 0.0)
            r
        }

        // Отслеживаем непрерывное приращение угла Δ arg D(jω)
        var prevAng = atan2(pts[0].im, pts[0].re)
        var accAngle = 0.0
        var hitZero = pts[0].abs() < 1e-6 || pts[0].re <= 1e-6
        for (i in 1 until count) {
            if (pts[i].abs() < 1e-5) hitZero = true
            val ang = atan2(pts[i].im, pts[i].re)
            var d = ang - prevAng
            while (d > Math.PI) d -= 2.0 * Math.PI
            while (d < -Math.PI) d += 2.0 * Math.PI
            accAngle += d
            prevAng = ang
        }
        // Вычисляем истинное асимптотическое приращение при ω -> ∞ по критерию (проверяем также Re(λ) < 0)
        val totalDeg = Math.toDegrees(accAngle)
        val quads = totalDeg / 90.0
        val trueStable = eigs.isNotEmpty() && eigs.all { it.re < -1e-7 } && !hitZero
        MikhailovData(n, coeffs, omegas, pts, totalDeg, quads, hitZero, trueStable)
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    val verdictCol = if (mData.isStableMikhailov) AccentEmerald else Color(0xFFF87171)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(verdictCol.copy(alpha = 0.14f))
            .border(1.dp, verdictCol, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Column {
            Text(
                if (mData.isStableMikhailov) "✅ Критерий Михайлова ВЫПОЛНЕН (Устойчива)"
                else "❌ Критерий Михайлова НАРУШЕН (Неустойчива)",
                color = verdictCol, fontSize = 12.sp, fontWeight = FontWeight.Bold
            )
            Text(
                "Порядок n = ${mData.n} • Требуется ${mData.n} квадр. (${mData.n * 90}°) • D(0) = ${formatNumber(mData.pts[0].re)}",
                color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QuickActionChip("Лог-сжатие (чётко видны квадранты)", if (compressedView) AccentPurple else TextDim, if (compressedView) AccentPurple.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1.3f)) { compressedView = true }
        QuickActionChip("Линейный", if (!compressedView) AccentCyan else TextDim, if (!compressedView) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.7f)) { compressedView = false }
    }

    val idx = selectedIdx.coerceIn(0, mData.pts.lastIndex)
    val curPt = mData.pts[idx]
    val curW = mData.omegas[idx]
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(AccentAmber.copy(alpha = 0.14f))
            .border(1.dp, AccentAmber, RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            "🎯 ω = ${formatNumber(curW)}  |  D(jω) = $curPt  |  ∠ = ${formatNumber(Math.toDegrees(atan2(curPt.im, curPt.re)))}°",
            color = TextWhite, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(265.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val rMaxPx = minOf(size.width, size.height) * 0.43f

            val baseScale = maxOf(1.0, abs(mData.pts[0].re))
            fun mapPt(z: Complex): Offset {
                val r = z.abs()
                if (r < 1e-12) return Offset(cx, cy)
                val normR = if (compressedView) {
                    val maxLog = ln(1.0 + (mData.pts.maxOf { it.abs() } / baseScale))
                    (ln(1.0 + r / baseScale) / maxOf(1e-6, maxLog)).toFloat()
                } else {
                    val maxLin = maxOf(1.0, mData.pts.take(mData.pts.size * 2 / 3).maxOf { it.abs() })
                    (r / maxLin).coerceAtMost(3.0).toFloat()
                }
                val ang = atan2(z.im, z.re)
                return Offset(cx + (normR * rMaxPx * cos(ang)).toFloat(), cy - (normR * rMaxPx * sin(ang)).toFloat())
            }

            // Оси U(ω), V(ω) и номера квадрантов I, II, III, IV
            drawLine(axisCol, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
            drawLine(axisCol, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)
            drawCircle(gridCol, radius = rMaxPx * 0.5f, center = Offset(cx, cy), style = Stroke(1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))
            drawCircle(gridCol, radius = rMaxPx, center = Offset(cx, cy), style = Stroke(1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))))

            val qPaint = Paint().apply { color = labelArgb; textSize = 24f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
            drawContext.canvas.nativeCanvas.drawText("I", cx + rMaxPx * 0.72f, cy - rMaxPx * 0.65f, qPaint)
            drawContext.canvas.nativeCanvas.drawText("II", cx - rMaxPx * 0.72f, cy - rMaxPx * 0.65f, qPaint)
            drawContext.canvas.nativeCanvas.drawText("III", cx - rMaxPx * 0.72f, cy + rMaxPx * 0.78f, qPaint)
            drawContext.canvas.nativeCanvas.drawText("IV", cx + rMaxPx * 0.72f, cy + rMaxPx * 0.78f, qPaint)
            drawContext.canvas.nativeCanvas.drawText("U(ω)", size.width - 34f, cy - 8f, qPaint)
            drawContext.canvas.nativeCanvas.drawText("jV(ω)", cx + 36f, 24f, qPaint)

            clipRect {
                val path = Path()
                mData.pts.forEachIndexed { i, pt ->
                    val o = mapPt(pt)
                    if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                drawPath(path, AccentPurple, style = Stroke(width = 4f, cap = StrokeCap.Round))

                // Точка старта ω = 0
                val p0 = mapPt(mData.pts[0])
                drawCircle(AccentEmerald, radius = 7.5f, center = p0)
                // Начало координат (0, 0)
                drawCircle(Color(0xFFF87171), radius = 5.5f, center = Offset(cx, cy))

                // Выбранная точка по ползунку ω
                val ps = mapPt(curPt)
                drawLine(AccentAmber.copy(0.75f), Offset(cx, cy), ps, strokeWidth = 1.8f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))
                drawCircle(AccentAmber, radius = 8.5f, center = ps)
                drawCircle(Color.White, radius = 3.5f, center = ps)
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text("ω:", color = AccentAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Slider(
            value = selectedIdx.toFloat(),
            onValueChange = { selectedIdx = it.roundToInt().coerceIn(0, mData.pts.lastIndex) },
            valueRange = 0f..(mData.pts.lastIndex.toFloat()),
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
            colors = SliderDefaults.colors(thumbColor = AccentAmber, activeTrackColor = AccentPurple)
        )
    }
    Text("🟢 Старт ω=0 (на оси +U)   🔴 Ноль (0,0)   🟡 Текущая частота ω", color = TextDim, fontSize = 11.sp)
}

// ============================================================================
// 3. СИМУЛЯЦИЯ «ОБЪЕКТ + НАБЛЮДАТЕЛЬ ЛЮЕНБЕРГЕРА С ШУМОМ»
// ============================================================================
private data class ObserverSimResult(
    val times: DoubleArray,
    val yTrue: DoubleArray,
    val yMeasured: DoubleArray,
    val yEst: DoubleArray,
    val lGain: Array<DoubleArray>?,
    val rmsError: Double,
    val errorMsg: String? = null
)

private fun runObserverSimulation(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>,
    noiseLevel: Double,
    initMismatch: Double,
    stabilizeLoop: Boolean
): ObserverSimResult {
    val n = matA.size
    val steps = 250
    val tEnd = 8.0
    val dt = tEnd / steps
    val times = DoubleArray(steps + 1) { it * dt }

    val cRowArr = DoubleArray(n) { j -> matC.getOrNull(0)?.getOrNull(j) ?: (if (j == 0) 1.0 else 0.0) }
    val cMat = arrayOf(cRowArr)
    if (cRowArr.all { abs(it) < 1e-12 }) {
        return ObserverSimResult(times, DoubleArray(steps + 1), DoubleArray(steps + 1), DoubleArray(steps + 1), null, 0.0, "Введите ненулевую матрицу выхода C (1×$n)!")
    }

    val bColArr = DoubleArray(n) { r -> matB.getOrNull(r)?.getOrNull(0) ?: 0.0 }
    val hasB = bColArr.any { abs(it) > 1e-12 }
    val bMat = Array(n) { r -> doubleArrayOf(bColArr[r]) }

    // Синтез наблюдателя L
    val eigs = runCatching { math.eigenvalues(matA) }.getOrDefault(emptyList())
    val maxEig = maxOf(1.5, eigs.maxOfOrNull { abs(it.re) } ?: 1.5)
    val obsPoles = List(n) { i -> Complex(-(maxEig * 1.6 + 1.5 + i * 0.7), 0.0) }
    val lGain = runCatching { math.luenbergerObserver(matA, cMat, obsPoles) }.getOrNull()
        ?: return ObserverSimResult(times, DoubleArray(steps + 1), DoubleArray(steps + 1), DoubleArray(steps + 1), null, 0.0, "Система (A, C) не полностью наблюдаема — наблюдатель Люенбергера не построен.")

    // При желании стабилизируем сам объект регулятором K (u = 1 - K*x̂)
    val kGain = if (stabilizeLoop && hasB) {
        runCatching { math.solveLQR(matA, bMat, math.identityMatrix(n), arrayOf(doubleArrayOf(1.0))).second }.getOrNull()
    } else null

    val x = DoubleArray(n) { if (it == 0) 1.0 else 0.0 }
    val xHat = DoubleArray(n) { if (it == 0) 1.0 - initMismatch else 0.0 }
    val rng = Random(42)

    val yTrue = DoubleArray(steps + 1)
    val yMeas = DoubleArray(steps + 1)
    val yEst = DoubleArray(steps + 1)

    // Интегрирование Эйлера-РК2 для совместной системы (x, x̂) с измерительным шумом
    val subSteps = 4
    val h = dt / subSteps
    var sqErrSum = 0.0

    for (k in 0..steps) {
        val yt = (0 until n).sumOf { cRowArr[it] * x[it] }.coerceIn(-1e4, 1e4)
        val yh = (0 until n).sumOf { cRowArr[it] * xHat[it] }.coerceIn(-1e4, 1e4)
        val noise = (rng.nextDouble() * 2.0 - 1.0) * noiseLevel
        val ym = yt + noise

        yTrue[k] = yt
        yMeas[k] = ym
        yEst[k] = yh
        if (k > steps / 3) sqErrSum += (yt - yh) * (yt - yh)

        if (k < steps) {
            repeat(subSteps) {
                val u = if (kGain != null) {
                    (1.0 - (0 until n).sumOf { kGain[0][it] * xHat[it] }).coerceIn(-1e3, 1e3)
                } else if (hasB) 1.0 else 0.0

                val yCur = (0 until n).sumOf { cRowArr[it] * x[it] } + noise
                val yHatCur = (0 until n).sumOf { cRowArr[it] * xHat[it] }
                val innov = yCur - yHatCur

                val dx = DoubleArray(n) { i ->
                    ((0 until n).sumOf { j -> matA[i][j] * x[j] } + bColArr[i] * u).coerceIn(-1e4, 1e4)
                }
                val dxHat = DoubleArray(n) { i ->
                    ((0 until n).sumOf { j -> matA[i][j] * xHat[j] } + bColArr[i] * u + lGain[i][0] * innov).coerceIn(-1e4, 1e4)
                }
                for (i in 0 until n) {
                    x[i] = (x[i] + h * dx[i]).coerceIn(-1e4, 1e4)
                    xHat[i] = (xHat[i] + h * dxHat[i]).coerceIn(-1e4, 1e4)
                }
            }
        }
    }

    val rms = sqrt(sqErrSum / (steps * 2 / 3).coerceAtLeast(1))
    return ObserverSimResult(times, yTrue, yMeas, yEst, lGain, rms)
}

@Composable
private fun ObserverNoiseSimTab(
    math: MatrixMath,
    matA: Array<DoubleArray>,
    matB: Array<DoubleArray>,
    matC: Array<DoubleArray>
) {
    var noiseLevel by remember { mutableDoubleStateOf(0.08) }
    var initErr by remember { mutableDoubleStateOf(1.8) }
    var stabilize by remember { mutableStateOf(true) }
    var showErrorPlot by remember { mutableStateOf(false) }

    val sim = remember(matA, matB, matC, noiseLevel, initErr, stabilize) {
        runObserverSimulation(math, matA, matB, matC, noiseLevel, initErr, stabilize)
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("Шум 0%", if (noiseLevel == 0.0) AccentCyan else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { noiseLevel = 0.0 }
        QuickActionChip("Шум 8%", if (noiseLevel == 0.08) AccentAmber else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { noiseLevel = 0.08 }
        QuickActionChip("Шум 20%", if (noiseLevel == 0.2) Color(0xFFF87171) else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { noiseLevel = 0.2 }
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip(
            if (stabilize) "🔒 LQR-стабил.: ВКЛ" else "🔓 Разомкнутый",
            if (stabilize) AccentEmerald else TextDim,
            if (stabilize) AccentEmerald.copy(0.16f) else Color(0xFF1E293B),
            Modifier.weight(1f)
        ) { stabilize = !stabilize }
        QuickActionChip(
            if (showErrorPlot) "📉 Ошибка e(t)" else "📈 Сигналы y и ŷ",
            AccentPurple,
            AccentPurple.copy(0.16f),
            Modifier.weight(1f)
        ) { showErrorPlot = !showErrorPlot }
    }

    if (sim.errorMsg != null) {
        Text("⚠️ ${sim.errorMsg}", color = Color(0xFFF87171), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        return
    }

    val canvasBg = if (appIsLightTheme) Color(0xFFF8FAFC) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)
    val labelArgb = axisCol.toArgb()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(255.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val padL = 54f; val padR = 14f; val padT = 14f; val padB = 32f
            val w = size.width - padL - padR; val h = size.height - padT - padB
            val tEnd = sim.times.last()

            val errs = DoubleArray(sim.times.size) { sim.yTrue[it] - sim.yEst[it] }
            val allVals = if (showErrorPlot) errs.toList() + 0.0 else sim.yTrue.toList() + sim.yEst.toList() + sim.yMeasured.toList() + 0.0
            var yMin = (allVals.minOrNull() ?: -1.0).coerceAtLeast(-50.0)
            var yMax = (allVals.maxOrNull() ?: 1.0).coerceAtMost(50.0)
            if (abs(yMax - yMin) < 0.2) { yMin -= 0.5; yMax += 0.5 }
            val m = (yMax - yMin) * 0.12; yMin -= m; yMax += m

            fun mapX(t: Double) = padL + ((t / tEnd) * w).toFloat()
            fun mapY(y: Double) = padT + (((yMax - y.coerceIn(yMin, yMax)) / (yMax - yMin)) * h).toFloat()

            val rightP = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.RIGHT }
            val centerP = Paint().apply { color = labelArgb; textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }

            for (yv in niceTicksAdv(yMin, yMax, niceStepAdv(yMax - yMin, 5))) {
                val py = mapY(yv)
                drawLine(gridCol, Offset(padL, py), Offset(padL + w, py), strokeWidth = 1f)
                drawContext.canvas.nativeCanvas.drawText(fmtTickAdv(yv), padL - 7f, py + 7f, rightP)
            }
            for (xv in niceTicksAdv(0.0, tEnd, 2.0)) {
                val px = mapX(xv)
                drawLine(gridCol, Offset(px, padT), Offset(px, padT + h), strokeWidth = 1f)
                drawContext.canvas.nativeCanvas.drawText("${fmtTickAdv(xv)}с", px, size.height - 6f, centerP)
            }
            drawLine(axisCol, Offset(padL, padT), Offset(padL, padT + h), strokeWidth = 2f)
            drawLine(axisCol, Offset(padL, padT + h), Offset(padL + w, padT + h), strokeWidth = 2f)

            clipRect(padL, padT, padL + w, padT + h) {
                if (showErrorPlot) {
                    val p = Path()
                    errs.forEachIndexed { i, e ->
                        val x = mapX(sim.times[i]); val y = mapY(e)
                        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    drawPath(p, Color(0xFFF87171), style = Stroke(width = 3.8f, cap = StrokeCap.Round))
                } else {
                    if (noiseLevel > 0.0) {
                        for (i in sim.yMeasured.indices step 2) {
                            drawCircle(TextDim.copy(alpha = 0.5f), radius = 3.2f, center = Offset(mapX(sim.times[i]), mapY(sim.yMeasured[i])))
                        }
                    }
                    val pTrue = Path(); val pEst = Path()
                    for (i in sim.times.indices) {
                        val x = mapX(sim.times[i])
                        val yt = mapY(sim.yTrue[i]); val ye = mapY(sim.yEst[i])
                        if (i == 0) { pTrue.moveTo(x, yt); pEst.moveTo(x, ye) }
                        else { pTrue.lineTo(x, yt); pEst.lineTo(x, ye) }
                    }
                    drawPath(pTrue, AccentCyan, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    drawPath(pEst, AccentAmber, style = Stroke(width = 3.4f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 5f))))
                }
            }
        }
    }

    Text(
        if (showErrorPlot) "🔴 Ошибка наблюдения e(t) = y(t) − ŷ(t) (должна стремиться к 0)"
        else "🔵 Истинное y(t)   🟠 Оценка наблюдателя ŷ(t)   ⚪ Шум датчика",
        color = TextDim, fontSize = 11.sp
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(canvasBg)
            .border(1.dp, gridCol, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text("Начальная ошибка старта: Δx₀ = ${formatNumber(initErr)} • Установившаяся СКО-ошибка: ${formatNumber(sim.rmsError)}", color = TextWhite, fontSize = 11.sp)
        sim.lGain?.let { l ->
            Text("Матрица наблюдателя L = [ ${l.joinToString(", ") { formatNumber(it[0]) }} ]ᵀ", color = AccentAmber, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }
}