package com.example.matrixlabpro

import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*

private fun polyTrim(p: DoubleArray): DoubleArray {
    val idx = p.indexOfFirst { abs(it) > 1e-10 }
    return if (idx == -1) doubleArrayOf(0.0) else p.drop(idx).toDoubleArray()
}

private fun polyMul(a: DoubleArray, b: DoubleArray): DoubleArray {
    val res = DoubleArray(a.size + b.size - 1)
    for (i in a.indices) for (j in b.indices) res[i + j] += a[i] * b[j]
    return polyTrim(res)
}

private fun polyAdd(a: DoubleArray, b: DoubleArray): DoubleArray {
    val len = maxOf(a.size, b.size)
    val res = DoubleArray(len)
    for (i in a.indices) res[len - a.size + i] += a[i]
    for (i in b.indices) res[len - b.size + i] += b[i]
    return polyTrim(res)
}

private fun polySub(a: DoubleArray, b: DoubleArray): DoubleArray {
    val len = maxOf(a.size, b.size)
    val res = DoubleArray(len)
    for (i in a.indices) res[len - a.size + i] += a[i]
    for (i in b.indices) res[len - b.size + i] -= b[i]
    return polyTrim(res)
}

private fun parseCoeffLine(raw: String): DoubleArray {
    val parts = raw.replace('−', '-').replace('–', '-')
        .split(Regex("[,;\\s]+"))
        .filter { it.isNotBlank() }
    if (parts.isEmpty()) return doubleArrayOf(0.0)
    return DoubleArray(parts.size) { i -> parseSmartCell(parts[i]) ?: 0.0 }
}

private fun evalParamExpr(rawExpr: String, mVal: Double): Double {
    var s = rawExpr.trim()
        .replace('−', '-').replace('–', '-').replace(',', '.').replace(" ", "")
        .replace("k", "m", ignoreCase = true)
    if (s.isEmpty()) return 0.0
    s = Regex("(\\d)(?=[mM(])").replace(s, "$1*")
    s = Regex("([mM)])(?=[mM(0-9])").replace(s, "$1*")

    var pos = 0
    fun peek(): Char? = s.getOrNull(pos)
    fun eat(): Char = s[pos++]

    fun parseExpr(): Double {
        fun parseFactor(): Double {
            if (peek() == '+') { eat(); return parseFactor() }
            if (peek() == '-') { eat(); return -parseFactor() }
            var base = when {
                peek() == '(' -> {
                    eat()
                    val inner = parseExpr()
                    if (peek() == ')') eat()
                    inner
                }
                peek() == 'm' || peek() == 'M' -> { eat(); mVal }
                else -> {
                    val start = pos
                    while (peek()?.let { it.isDigit() || it == '.' } == true) eat()
                    if (start == pos) 0.0 else s.substring(start, pos).toDoubleOrNull() ?: 0.0
                }
            }
            while (peek() == '^') {
                eat()
                val exp = parseFactor()
                base = base.pow(exp)
            }
            return base
        }

        fun parseTerm(): Double {
            var res = parseFactor()
            while (peek() == '*' || peek() == '/') {
                val op = eat()
                val r = parseFactor()
                res = if (op == '*') res * r else if (abs(r) > 1e-15) res / r else Double.NaN
            }
            return res
        }

        var v = parseTerm()
        while (peek() == '+' || peek() == '-') {
            val op = eat()
            val r = parseTerm()
            v = if (op == '+') v + r else v - r
        }
        return v
    }

    return runCatching { parseExpr() }.getOrDefault(Double.NaN)
}

private fun hurwitzMinorsForPoly(math: MatrixMath, coeffsRaw: DoubleArray): Pair<Boolean, DoubleArray> {
    val coeffs = polyTrim(coeffsRaw)
    val n = coeffs.size - 1
    if (n <= 0 || coeffs.any { !it.isFinite() }) return Pair(false, DoubleArray(0))
    val a0 = coeffs[0]
    if (abs(a0) < 1e-10) return Pair(false, DoubleArray(0))
    val c = DoubleArray(n + 1) { coeffs[it] / a0 }

    val hMat = Array(n) { i ->
        DoubleArray(n) { j ->
            val idx = 2 * j - i + 1
            if (idx in 0..n) c[idx] else 0.0
        }
    }
    val deltas = DoubleArray(n) { k ->
        val sz = k + 1
        val sub = Array(sz) { r -> DoubleArray(sz) { col -> hMat[r][col] } }
        math.determinant(sub) ?: Double.NaN
    }
    val stable = c.all { it > 1e-8 } && deltas.all { it.isFinite() && it > 1e-8 }
    return Pair(stable, deltas)
}

private fun polyRootsCompanion(math: MatrixMath, coeffsRaw: DoubleArray): List<Complex> {
    val p = polyTrim(coeffsRaw)
    val deg = p.size - 1
    if (deg <= 0 || p.any { !it.isFinite() } || abs(p[0]) < 1e-10) return emptyList()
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

@Composable
fun TauBlocksAndParamDialog(
    math: MatrixMath,
    onDismiss: () -> Unit,
    onLoadStateSpace: (a: List<List<String>>, b: List<List<String>>, c: List<List<String>>, msg: String) -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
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
                        Text("Структурные схемы и параметр m", color = TextWhite, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Алгебра динамических звеньев • Область устойчивости", color = TextDim, fontSize = 11.sp)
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CategoryPill("🔗 Звенья K₁, K₂", tab == 0, AccentCyan, Modifier.weight(1f)) { tab = 0 }
                    CategoryPill("🎚️ Параметр m", tab == 1, AccentEmerald, Modifier.weight(1f)) { tab = 1 }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (tab == 0) {
                        BlockDiagramAlgebraTab(math, onLoadStateSpace)
                    } else {
                        ParametricStabilityTab(math, onLoadStateSpace)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockDiagramAlgebraTab(
    math: MatrixMath,
    onLoadStateSpace: (List<List<String>>, List<List<String>>, List<List<String>>, String) -> Unit
) {
    var n1Str by remember { mutableStateOf("1") }
    var d1Str by remember { mutableStateOf("1, 2, 1") }
    var n2Str by remember { mutableStateOf("1") }
    var d2Str by remember { mutableStateOf("1") }
    var connType by remember { mutableIntStateOf(2) } // 0 = Посл., 1 = Паралл., 2 = ОС (-), 3 = ОС (+)

    val fieldBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0A1120)

    @Composable
    fun PolyField(label: String, value: String, accent: Color, onChange: (String) -> Unit, modifier: Modifier) {
        Column(modifier = modifier) {
            Text(label, color = accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(fieldBg)
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onChange,
                    textStyle = TextStyle(color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                    singleLine = true,
                    cursorBrush = SolidColor(accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    Text("Коэффициенты полиномов от старшей степени к младшей (через запятую или пробел):", color = TextDim, fontSize = 10.5.sp)

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PolyField("Числитель K₁(s):", n1Str, AccentEmerald, { n1Str = it }, Modifier.weight(1f))
        PolyField("Знаменатель K₁(s):", d1Str, AccentCyan, { d1Str = it }, Modifier.weight(1f))
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PolyField("Числитель K₂(s):", n2Str, AccentPurple, { n2Str = it }, Modifier.weight(1f))
        PolyField("Знаменатель K₂(s):", d2Str, AccentAmber, { d2Str = it }, Modifier.weight(1f))
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("K₁·K₂", if (connType == 0) AccentCyan else TextDim, if (connType == 0) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.85f)) { connType = 0 }
        QuickActionChip("K₁+K₂", if (connType == 1) AccentCyan else TextDim, if (connType == 1) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(0.85f)) { connType = 1 }
        QuickActionChip("↺ ОС (−)", if (connType == 2) AccentEmerald else TextDim, if (connType == 2) AccentEmerald.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { connType = 2 }
        QuickActionChip("↺ ОС (+)", if (connType == 3) AccentPurple else TextDim, if (connType == 3) AccentPurple.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { connType = 3 }
    }

    val n1 = remember(n1Str) { polyTrim(parseCoeffLine(n1Str)) }
    val d1 = remember(d1Str) { polyTrim(parseCoeffLine(d1Str)) }
    val n2 = remember(n2Str) { polyTrim(parseCoeffLine(n2Str)) }
    val d2 = remember(d2Str) { polyTrim(parseCoeffLine(d2Str)) }

    val openNum = remember(n1, n2) { polyMul(n1, n2) }
    val openDen = remember(d1, d2) { polyMul(d1, d2) }

    val (resTitle, resNum, resDen) = remember(n1, d1, n2, d2, connType) {
        when (connType) {
            0 -> Triple("Последовательное W(s) = K₁·K₂", openNum, openDen)
            1 -> Triple("Параллельное W(s) = K₁ + K₂", polyAdd(polyMul(n1, d2), polyMul(n2, d1)), openDen)
            2 -> Triple("Замкнутая с ОС (−): Φ(s) = K₁ / (1 + K₁K₂)", polyMul(n1, d2), polyAdd(openDen, openNum))
            else -> Triple("Замкнутая с ОС (+): Φ(s) = K₁ / (1 − K₁K₂)", polyMul(n1, d2), polySub(openDen, openNum))
        }
    }

    val (isStable, deltas) = remember(resDen) { hurwitzMinorsForPoly(math, resDen) }
    val resPoles = remember(resDen) { polyRootsCompanion(math, resDen) }

    @Composable
    fun FractionCard(header: String, num: DoubleArray, den: DoubleArray, accent: Color) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(11.dp))
                .background(fieldBg)
                .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(11.dp))
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(header, color = accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(math.formatPolynomialS(num), color = AccentEmerald, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
            Box(Modifier.fillMaxWidth(0.82f).padding(vertical = 3.dp).height(1.3.dp).background(accent))
            Text(math.formatPolynomialS(den), color = AccentCyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }

    if (connType == 2 || connType == 3) {
        FractionCard("Разомкнутая цепь W_раз(s) = K₁(s)·K₂(s):", openNum, openDen, AccentPurple)
    }
    FractionCard(resTitle, resNum, resDen, AccentCyan)

    val verdictColor = if (isStable) AccentEmerald else Color(0xFFF87171)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(verdictColor.copy(alpha = 0.13f))
            .border(1.dp, verdictColor, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            if (isStable) "✅ Итоговая система АСИМПТОТИЧЕСКИ УСТОЙЧИВА" else "❌ Итоговая система НЕУСТОЙЧИВА",
            color = verdictColor, fontWeight = FontWeight.Bold, fontSize = 12.sp
        )
        if (deltas.isNotEmpty()) {
            Text("Миноры Гурвица: " + deltas.mapIndexed { i, d -> "Δ${toSubscript((i + 1).toString())}=${formatNumber(d)}" }.joinToString(", "), color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        if (resPoles.isNotEmpty()) {
            Text("Полюса: ${resPoles.joinToString(", ")}", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
    }

    fun tryLoad(num: DoubleArray, den: DoubleArray, label: String) {
        runCatching {
            val ss = math.transferFunctionToStateSpace(num, den)
            onLoadStateSpace(
                matrixToPreciseStringList(ss.aCtrl),
                matrixToPreciseStringList(ss.bCtrl),
                matrixToPreciseStringList(ss.cCtrl),
                "Загружено: $label (n = ${ss.n})"
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (connType == 2 || connType == 3) {
            Button(
                onClick = { tryLoad(openNum, openDen, "W_раз(s)") },
                modifier = Modifier.weight(1f).height(40.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple.copy(alpha = 0.2f)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AccentPurple),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("➔ W_раз в (A,B,C)", color = AccentPurple, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
            }
        }
        Button(
            onClick = { tryLoad(resNum, resDen, "Φ(s)") },
            modifier = Modifier.weight(1f).height(40.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentCyan.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AccentCyan),
            contentPadding = PaddingValues(horizontal = 6.dp)
        ) {
            Text("➔ Итог в (A,B,C)", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun ParametricStabilityTab(
    math: MatrixMath,
    onLoadStateSpace: (List<List<String>>, List<List<String>>, List<List<String>>, String) -> Unit
) {
    var polyExpr by remember { mutableStateOf("1, 3, m, 2") }
    var mMin by remember { mutableDoubleStateOf(-10.0) }
    var mMax by remember { mutableDoubleStateOf(10.0) }
    var curM by remember { mutableDoubleStateOf(2.0) }

    val fieldBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0A1120)
    val gridCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF1E2D45)
    val axisCol = if (appIsLightTheme) Color(0xFF475569) else Color(0xFF7B8FA8)

    Text("Характеристический многочлен D(s, m) — коэффициенты от sⁿ до s⁰ (используйте m):", color = TextDim, fontSize = 11.sp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(fieldBg)
            .border(1.2.dp, AccentEmerald.copy(alpha = 0.7f), RoundedCornerShape(9.dp))
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = polyExpr,
            onValueChange = { polyExpr = it },
            textStyle = TextStyle(color = TextWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
            singleLine = true,
            cursorBrush = SolidColor(AccentEmerald),
            modifier = Modifier.fillMaxWidth()
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        QuickActionChip("[-10; 10]", if (mMin == -10.0 && mMax == 10.0) AccentCyan else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { mMin = -10.0; mMax = 10.0; curM = curM.coerceIn(mMin, mMax) }
        QuickActionChip("[-20; 20]", if (mMin == -20.0 && mMax == 20.0) AccentCyan else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { mMin = -20.0; mMax = 20.0; curM = curM.coerceIn(mMin, mMax) }
        QuickActionChip("[0; 20]", if (mMin == 0.0 && mMax == 20.0) AccentCyan else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { mMin = 0.0; mMax = 20.0; curM = curM.coerceIn(mMin, mMax) }
        QuickActionChip("[-50; 50]", if (mMin == -50.0 && mMax == 50.0) AccentCyan else TextDim, Color(0xFF1E293B), Modifier.weight(1f)) { mMin = -50.0; mMax = 50.0; curM = curM.coerceIn(mMin, mMax) }
    }

    val tokens = remember(polyExpr) {
        polyExpr.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun evalPolyAt(m: Double): DoubleArray = DoubleArray(tokens.size) { i -> evalParamExpr(tokens[i], m) }

    val scanResult = remember(tokens, mMin, mMax) {
        val samples = 320
        val stableMask = BooleanArray(samples)
        val mGrid = DoubleArray(samples) { i -> mMin + (mMax - mMin) * i / (samples - 1) }

        fun checkAt(m: Double): Boolean = hurwitzMinorsForPoly(math, evalPolyAt(m)).first

        for (i in 0 until samples) stableMask[i] = checkAt(mGrid[i])

        fun refineBoundary(a0: Double, b0: Double, aStable: Boolean): Double {
            var lo = a0; var hi = b0
            repeat(14) {
                val mid = (lo + hi) / 2.0
                if (checkAt(mid) == aStable) lo = mid else hi = mid
            }
            return (lo + hi) / 2.0
        }

        val intervals = mutableListOf<Pair<Double, Double>>()
        var inZone = false
        var startM = mMin
        for (i in 0 until samples) {
            if (stableMask[i] && !inZone) {
                startM = if (i == 0) mMin else refineBoundary(mGrid[i - 1], mGrid[i], false)
                inZone = true
            } else if (!stableMask[i] && inZone) {
                val endM = refineBoundary(mGrid[i - 1], mGrid[i], true)
                intervals.add(Pair(startM, endM))
                inZone = false
            }
        }
        if (inZone) intervals.add(Pair(startM, mMax))
        Pair(stableMask, intervals)
    }

    val (stableMask, intervals) = scanResult
    val hasZone = intervals.isNotEmpty()
    val zoneColor = if (hasZone) AccentEmerald else Color(0xFFF87171)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(zoneColor.copy(alpha = 0.14f))
            .border(1.2.dp, zoneColor, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Column {
            Text(
                if (hasZone) "✅ Область устойчивости по m:" else "❌ На отрезке [${formatNumber(mMin)}; ${formatNumber(mMax)}] область устойчивости не найдена",
                color = zoneColor, fontWeight = FontWeight.Bold, fontSize = 12.sp
            )
            if (hasZone) {
                val intStr = intervals.joinToString("  ∪  ") { (a, b) ->
                    val aStr = if (abs(a - mMin) < 1e-2) "[${formatNumber(a)}" else "(${formatNumber(a)}"
                    val bStr = if (abs(b - mMax) < 1e-2) "${formatNumber(b)}]" else "${formatNumber(b)})"
                    "$aStr ; $bStr"
                }
                Text("m ∈ $intStr", color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("m = ${formatNumber(curM)}", color = AccentAmber, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
            val curOk = hurwitzMinorsForPoly(math, evalPolyAt(curM)).first
            Text(
                if (curOk) "🟩 УСТОЙЧИВА" else "🟥 НЕУСТОЙЧИВА",
                color = if (curOk) AccentEmerald else Color(0xFFF87171),
                fontWeight = FontWeight.ExtraBold, fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(7.dp))
                .border(1.dp, gridCol, RoundedCornerShape(7.dp))
        ) {
            val segW = size.width / stableMask.size
            for (i in stableMask.indices) {
                drawRect(
                    color = if (stableMask[i]) Color(0xFF10B981) else Color(0xFFEF4444).copy(alpha = 0.65f),
                    topLeft = Offset(i * segW, 0f),
                    size = Size(segW + 1f, size.height)
                )
            }
            val markerX = (((curM - mMin) / (mMax - mMin)) * size.width).toFloat().coerceIn(0f, size.width)
            drawLine(Color.White, Offset(markerX, 0f), Offset(markerX, size.height), strokeWidth = 4f)
        }
        Slider(
            value = curM.toFloat(),
            onValueChange = { curM = it.toDouble() },
            valueRange = mMin.toFloat()..mMax.toFloat(),
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(thumbColor = AccentAmber, activeTrackColor = AccentCyan)
        )
    }

    val curCoeffs = remember(tokens, curM) { evalPolyAt(curM) }
    val (curStable, curDeltas) = remember(curCoeffs) { hurwitzMinorsForPoly(math, curCoeffs) }
    val curRoots = remember(curCoeffs) { polyRootsCompanion(math, curCoeffs) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(215.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fieldBg)
            .border(1.dp, gridCol, RoundedCornerShape(12.dp))
            .padding(4.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f; val cy = size.height / 2f
            val rMax = maxOf(4.0, (curRoots.maxOfOrNull { maxOf(abs(it.re), abs(it.im)) } ?: 4.0) * 1.35)
            val sc = minOf(size.width, size.height) * 0.43f / rMax.toFloat()
            fun px(re: Double) = cx + (re * sc).toFloat()
            fun py(im: Double) = cy - (im * sc).toFloat()

            drawRect(Color(0xFF10B981).copy(alpha = 0.09f), Offset(0f, 0f), Size(cx, size.height))
            drawLine(axisCol, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
            drawLine(axisCol, Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)

            val p = Paint().apply { color = axisCol.toArgb(); textSize = 21f; isAntiAlias = true; textAlign = Paint.Align.CENTER }
            val step = if (rMax > 8) 2.0 else 1.0
            var v = -floor(rMax / step) * step
            while (v <= rMax) {
                if (abs(v) > 1e-6) {
                    val x = px(v)
                    if (x in 20f..(size.width - 20f)) {
                        drawLine(gridCol, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                        drawContext.canvas.nativeCanvas.drawText(v.toInt().toString(), x, cy + 22f, p)
                    }
                }
                v += step
            }
            drawContext.canvas.nativeCanvas.drawText("Re", size.width - 22f, cy - 8f, p)
            drawContext.canvas.nativeCanvas.drawText("Im", cx + 18f, 20f, p)

            curRoots.forEach { r ->
                val rx = px(r.re); val ry = py(r.im)
                val col = if (r.re < -1e-6) AccentEmerald else Color(0xFFF87171)
                val d = 9.5f
                drawCircle(col.copy(alpha = 0.25f), radius = 15f, center = Offset(rx, ry))
                drawLine(col, Offset(rx - d, ry - d), Offset(rx + d, ry + d), strokeWidth = 4f, cap = StrokeCap.Round)
                drawLine(col, Offset(rx - d, ry + d), Offset(rx + d, ry - d), strokeWidth = 4f, cap = StrokeCap.Round)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(fieldBg)
            .border(1.dp, gridCol, RoundedCornerShape(10.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text("D(s) = ${math.formatPolynomialS(curCoeffs)}", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        if (curDeltas.isNotEmpty()) {
            Text(
                "Гурвиц: " + curDeltas.mapIndexed { i, d -> "Δ${toSubscript((i + 1).toString())}=${formatNumber(d)}" }.joinToString("  •  "),
                color = if (curStable) AccentEmerald else Color(0xFFF87171), fontSize = 11.sp, fontFamily = FontFamily.Monospace
            )
        }
        Text("Корни λ: ${curRoots.joinToString(", ")}", color = TextWhite, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
    }

    Button(
        onClick = {
            runCatching {
                val ss = math.transferFunctionToStateSpace(doubleArrayOf(1.0), curCoeffs)
                onLoadStateSpace(
                    matrixToPreciseStringList(ss.aCtrl),
                    matrixToPreciseStringList(ss.bCtrl),
                    matrixToPreciseStringList(ss.cCtrl),
                    "Загружен полином при m = ${formatNumber(curM)}"
                )
            }
        },
        modifier = Modifier.fillMaxWidth().height(40.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AccentEmerald)
    ) {
        Text("➔ Загрузить систему при m = ${formatNumber(curM)} в (A, B, C)", color = AccentEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}