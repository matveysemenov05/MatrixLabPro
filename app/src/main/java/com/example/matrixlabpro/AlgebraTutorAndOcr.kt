package com.example.matrixlabpro



import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.*
import kotlin.random.Random

// ============================================================================
// 1. ПОШАГОВОЕ РЕШЕНИЕ «КАК В ТЕТРАДИ» (det, A⁻¹, ГРАМ–ШМИДТ)
// ============================================================================
fun buildStepByStepDeterminant(mat: Array<DoubleArray>, name: String): String {
    val n = mat.size
    require(n > 0 && mat.all { it.size == n }) { "Для определителя нужна квадратная матрица!" }
    val a = Array(n) { mat[it].clone() }
    var sign = 1.0
    var step = 1

    return buildString {
        appendLine("ПОШАГОВОЕ ВЫЧИСЛЕНИЕ det($name) МЕТОДОМ ГАУССА:")
        appendLine("Исходная матрица $name (${n}×$n):")
        appendLine(formatMatrixAligned(a, true))
        appendLine("════════════════════════════════")

        for (k in 0 until n) {
            var pivRow = k
            for (i in k + 1 until n) if (abs(a[i][k]) > abs(a[pivRow][k])) pivRow = i
            if (abs(a[pivRow][k]) < 1e-10) {
                appendLine("Шаг $step: В столбце ${k + 1} все элементы ниже диагонали равны 0.")
                appendLine("➔ Определитель равен нулю: det($name) = 0")
                return@buildString
            }
            if (pivRow != k) {
                val tmp = a[k]; a[k] = a[pivRow]; a[pivRow] = tmp
                sign = -sign
                appendLine("Шаг ${step++}: Меняем строки R${toSubscript((k + 1).toString())} ⇄ R${toSubscript((pivRow + 1).toString())} (знак det меняется на ${if (sign > 0) "+" else "−"}):")
                appendLine(formatMatrixAligned(a, true))
            }
            val piv = a[k][k]
            var changed = false
            val ops = mutableListOf<String>()
            for (i in k + 1 until n) {
                val f = a[i][k] / piv
                if (abs(f) > 1e-10) {
                    changed = true
                    ops.add("R${toSubscript((i + 1).toString())} ← R${toSubscript((i + 1).toString())} − (${formatSymbolic(f)})·R${toSubscript((k + 1).toString())}")
                    a[i][k] = 0.0
                    for (j in k + 1 until n) a[i][j] -= f * a[k][j]
                }
            }
            if (changed) {
                appendLine("Шаг ${step++}: Зануляем столбец ${k + 1} под диагональю:")
                ops.forEach { appendLine("• $it") }
                appendLine(formatMatrixAligned(a, true))
            }
        }

        appendLine("════════════════════════════════")
        var det = sign
        val diagStr = (0 until n).map { i -> det *= a[i][i]; formatSymbolic(a[i][i]) }.joinToString(" · ")
        val signPrefix = if (sign < 0) "(−1) · " else ""
        appendLine("Матрица приведена к верхнетреугольному виду.")
        appendLine("det($name) = $signPrefix$diagStr = ${formatSymbolic(det)}")
        append("✅ Итог: det($name) = ${formatNumber(det)}")
    }
}

fun buildStepByStepInverse(mat: Array<DoubleArray>, name: String): Pair<String, Array<DoubleArray>?> {
    val n = mat.size
    require(n > 0 && mat.all { it.size == n }) { "Обратная матрица существует только для квадратных матриц!" }
    val aug = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) mat[i][j] else if (j - n == i) 1.0 else 0.0 } }
    var step = 1

    val rep = buildString {
        appendLine("ПОШАГОВОЕ НАХОЖДЕНИЕ ${name}⁻¹ МЕТОДОМ ГАУССА–ЖОРДАНА [ $name | I ] ➔ [ I | ${name}⁻¹ ]:")
        appendLine("Исходная расширенная матрица [ $name | I ]:")
        appendLine(formatMatrixAligned(aug, true))
        appendLine("════════════════════════════════")

        for (col in 0 until n) {
            var pivRow = col
            for (r in col + 1 until n) if (abs(aug[r][col]) > abs(aug[pivRow][col])) pivRow = r
            if (abs(aug[pivRow][col]) < 1e-10) {
                appendLine("❌ Столбец ${col + 1} вырожден (опорный элемент = 0). Матрица $name необратима (det = 0)!")
                return Pair(this.toString(), null)
            }
            if (pivRow != col) {
                val tmp = aug[col]; aug[col] = aug[pivRow]; aug[pivRow] = tmp
                appendLine("Шаг ${step++}: R${toSubscript((col + 1).toString())} ⇄ R${toSubscript((pivRow + 1).toString())}:")
                appendLine(formatMatrixAligned(aug, true))
            }
            val piv = aug[col][col]
            if (abs(piv - 1.0) > 1e-9) {
                for (j in 0 until 2 * n) aug[col][j] /= piv
                appendLine("Шаг ${step++}: Делим строку R${toSubscript((col + 1).toString())} на ${formatSymbolic(piv)} (делаем единицу на диагонали):")
                appendLine(formatMatrixAligned(aug, true))
            }
            val ops = mutableListOf<String>()
            for (r in 0 until n) {
                if (r == col) continue
                val f = aug[r][col]
                if (abs(f) > 1e-10) {
                    ops.add("R${toSubscript((r + 1).toString())} ← R${toSubscript((r + 1).toString())} − (${formatSymbolic(f)})·R${toSubscript((col + 1).toString())}")
                    for (j in 0 until 2 * n) aug[r][j] -= f * aug[col][j]
                    aug[r][col] = 0.0
                }
            }
            if (ops.isNotEmpty()) {
                appendLine("Шаг ${step++}: Зануляем столбец ${col + 1} выше и ниже диагонали:")
                ops.forEach { appendLine("• $it") }
                appendLine(formatMatrixAligned(aug, true))
            }
        }
        val invMat = Array(n) { i -> DoubleArray(n) { j -> if (abs(aug[i][j + n]) < 1e-10) 0.0 else aug[i][j + n] } }
        appendLine("════════════════════════════════")
        appendLine("✅ Левая часть стала единичной I ➔ правая часть равна ${name}⁻¹:")
        appendLine(formatMatrixAligned(invMat, true))
        return Pair(this.toString(), invMat)
    }
    return Pair(rep, null)
}

fun buildStepByStepGramSchmidt(mat: Array<DoubleArray>, name: String): Pair<String, Array<DoubleArray>> {
    val rows = mat.size
    val cols = mat[0].size
    val uList = mutableListOf<DoubleArray>()
    val eList = mutableListOf<DoubleArray>()

    fun dot(x: DoubleArray, y: DoubleArray): Double = x.indices.sumOf { x[it] * y[it] }

    val rep = buildString {
        appendLine("ПОШАГОВАЯ ОРТОГОНАЛИЗАЦИЯ ГРАМА–ШМИДТА (СТОЛБЦЫ МАТРИЦЫ $name):")
        appendLine("Исходная матрица $name (${rows}×$cols):")
        appendLine(formatMatrixAligned(mat, true))
        appendLine("════════════════════════════════")

        for (k in 0 until cols) {
            val ak = DoubleArray(rows) { r -> mat[r][k] }
            val uk = ak.clone()
            val formulaParts = mutableListOf("a${toSubscript((k + 1).toString())}")
            for (j in uList.indices) {
                val uj = uList[j]
                val denom = dot(uj, uj)
                if (denom > 1e-12) {
                    val proj = dot(ak, uj) / denom
                    if (abs(proj) > 1e-10) {
                        formulaParts.add("− (${formatSymbolic(proj)})·u${toSubscript((j + 1).toString())}")
                        for (r in 0 until rows) uk[r] -= proj * uj[r]
                    }
                }
            }
            val normU = sqrt(dot(uk, uk))
            appendLine("Шаг ${k + 1}: u${toSubscript((k + 1).toString())} = ${formulaParts.joinToString(" ")}")
            appendLine("• Ортогональный u${toSubscript((k + 1).toString())} = [ ${uk.joinToString(", ") { formatSymbolic(it) }} ]ᵀ")
            if (normU > 1e-9) {
                uList.add(uk)
                val ek = DoubleArray(rows) { r -> uk[r] / normU }
                eList.add(ek)
                appendLine("• Норма ‖u${toSubscript((k + 1).toString())}‖ = ${formatNumber(normU)}")
                appendLine("• Нормированный e${toSubscript((k + 1).toString())} = [ ${ek.joinToString(", ") { formatNumber(it) }} ]ᵀ")
            } else {
                appendLine("⚠️ Вектор a${toSubscript((k + 1).toString())} линейно зависим от предыдущих (u = 0) — пропускаем.")
            }
            appendLine()
        }

        val qMat = if (eList.isEmpty()) Array(rows) { DoubleArray(1) }
        else Array(rows) { r -> DoubleArray(eList.size) { c -> eList[c][r] } }

        appendLine("════════════════════════════════")
        appendLine("✅ Итоговая ортонормированная матрица Q (${qMat.size}×${qMat[0].size}, QᵀQ = I):")
        appendLine(formatMatrixAligned(qMat, false))
        return Pair(this.toString(), qMat)
    }
    return Pair(rep, mat)
}

@Composable
fun StepByStepChoiceDialog(
    activeName: String,
    activeData: List<List<String>>,
    onDismiss: () -> Unit,
    onResult: (title: String, report: String, mat: Array<DoubleArray>?) -> Unit
) {
    val btnBg = if (appIsLightTheme) Color(0xFFF0F9FF) else Color(0xFF192841)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Пошаговое решение ($activeName)", color = TextWhite, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Выберите задачу для подробного разбора по шагам:", color = TextDim, fontSize = 12.sp)
                Button(
                    onClick = {
                        runCatching {
                            val rep = buildStepByStepDeterminant(parse(activeData), activeName)
                            onResult("Пошаговый det($activeName)", rep, null)
                        }.onFailure { onResult("Ошибка", it.message ?: "Ошибка", null) }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = btnBg),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AccentCyan)
                ) { Text("📐 Определитель det($activeName) по Гауссу", color = AccentCyan, fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }

                Button(
                    onClick = {
                        runCatching {
                            val (rep, inv) = buildStepByStepInverse(parse(activeData), activeName)
                            onResult("Пошаговая ${activeName}⁻¹ (Гаусс–Жордан)", rep, inv)
                        }.onFailure { onResult("Ошибка", it.message ?: "Ошибка", null) }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = btnBg),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AccentPurple)
                ) { Text("🔄 Обратная ${activeName}⁻¹ ([ $activeName | I ] ➔ [ I | ${activeName}⁻¹ ])", color = AccentPurple, fontWeight = FontWeight.Bold, fontSize = 12.sp) }

                Button(
                    onClick = {
                        runCatching {
                            val (rep, qMat) = buildStepByStepGramSchmidt(parse(activeData), activeName)
                            onResult("Ортогонализация Грама–Шмидта ($activeName)", rep, qMat)
                        }.onFailure { onResult("Ошибка", it.message ?: "Ошибка", null) }
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = btnBg),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AccentEmerald)
                ) { Text("📏 Ортогонализация Грама–Шмидта (базис Q)", color = AccentEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена", color = TextDim) } },
        containerColor = CardDark
    )
}

// ============================================================================
// 2. ТРЕНАЖЁР К ЗАЧЁТУ И ЭКЗАМЕНУ (ГЕНЕРАТОР ЗАДАЧ С ЦЕЛЫМИ ОТВЕТАМИ)
// ============================================================================
private data class TrainerProblem(
    val topic: String,
    val prompt: String,
    val matrixDisplay: String,
    val isYesNo: Boolean,
    val correctYesNo: Boolean = false,
    val expectedNumeric: Double? = null,
    val expectedTwoRoots: Pair<Int, Int>? = null,
    val explanation: String,
    val matrixA: Array<DoubleArray>? = null
)

private fun generateTrainerProblem(topicIdx: Int, math: MatrixMath): TrainerProblem {
    return when (topicIdx) {
        0 -> { // Определитель 2×2 или 3×3
            val is3 = Random.nextBoolean()
            val n = if (is3) 3 else 2
            val m = Array(n) { DoubleArray(n) { Random.nextInt(-4, 5).toDouble() } }
            val d = round(math.determinant(m) ?: 0.0).toInt()
            TrainerProblem(
                topic = "Определитель det(A)",
                prompt = "Вычислите определитель матрицы A (${n}×$n):",
                matrixDisplay = formatMatrixAligned(m, false),
                isYesNo = false,
                expectedNumeric = d.toDouble(),
                explanation = buildStepByStepDeterminant(m, "A"),
                matrixA = m
            )
        }
        1 -> { // Собственные числа 2×2 с гарантированно ЦЕЛЫМИ λ₁, λ₂!
            val l1 = Random.nextInt(-5, 6)
            var l2 = Random.nextInt(-5, 6)
            if (l2 == l1) l2 = l1 + 2
            // Унимодулярная матрица P = [[1, k], [0, 1]], P⁻¹ = [[1, -k], [0, 1]]
            val k = listOf(-2, -1, 1, 2).random()
            val a = arrayOf(
                doubleArrayOf(l1.toDouble(), (k * (l2 - l1)).toDouble()),
                doubleArrayOf(0.0, l2.toDouble())
            )
            // Ещё один сдвиг снизу [[1, 0], [p, 1]] чтобы матрица не была треугольной
            val p = listOf(-1, 1).random()
            val pMat = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(p.toDouble(), 1.0))
            val pInv = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf((-p).toDouble(), 1.0))
            val m = math.multiply(math.multiply(pMat, a)!!, pInv)!!
            val tr = l1 + l2; val det = l1 * l2
            TrainerProblem(
                topic = "Собственные числа λ₁, λ₂",
                prompt = "Найдите оба собственных числа матрицы A (введите через запятую, например: -2, 3):",
                matrixDisplay = formatMatrixAligned(m, false),
                isYesNo = false,
                expectedTwoRoots = Pair(minOf(l1, l2), maxOf(l1, l2)),
                explanation = "Характеристическое уравнение: λ² − Tr(A)·λ + det(A) = 0\n" +
                        "Tr(A) = $tr,  det(A) = $det\n" +
                        "λ² − ($tr)λ + ($det) = 0  ➔  корни: λ₁ = $l1,  λ₂ = $l2.",
                matrixA = m
            )
        }
        2 -> { // Управляемость (A, B) 2×2
            val makeCtrl = Random.nextBoolean()
            val a: Array<DoubleArray>
            val b: Array<DoubleArray>
            if (makeCtrl) {
                a = arrayOf(
                    doubleArrayOf(Random.nextInt(-3, 4).toDouble(), listOf(-2, -1, 1, 2).random().toDouble()),
                    doubleArrayOf(Random.nextInt(-3, 4).toDouble(), Random.nextInt(-3, 4).toDouble())
                )
                b = arrayOf(doubleArrayOf(0.0), doubleArrayOf(listOf(1, 2).random().toDouble()))
            } else {
                val d1 = Random.nextInt(-3, 4).toDouble()
                val d2 = Random.nextInt(-3, 4).toDouble()
                a = arrayOf(doubleArrayOf(d1, 0.0), doubleArrayOf(0.0, d2))
                b = arrayOf(doubleArrayOf(listOf(1, 2).random().toDouble()), doubleArrayOf(0.0))
            }
            val wc = math.controllability(a, b)
            val r = math.rank(wc)
            val isCtrl = r == 2
            TrainerProblem(
                topic = "Управляемость (A, B)",
                prompt = "Является ли данная система (A, B) ПОЛНОСТЬЮ управляемой?",
                matrixDisplay = "A =\n${formatMatrixAligned(a)}\n\nB =\n${formatMatrixAligned(b)}",
                isYesNo = true,
                correctYesNo = isCtrl,
                explanation = "Матрица управляемости W_c = [B, AB]:\n${formatMatrixAligned(wc)}\n" +
                        "det(W_c) = ${formatNumber(math.determinant(wc) ?: 0.0)},  rank(W_c) = $r из 2.\n" +
                        if (isCtrl) "✅ Ранг полный (2 = n) ➔ Система ПОЛНОСТЬЮ управляема." else "❌ Ранг неполный ($r < 2) ➔ Система НЕ управляема.",
                matrixA = a
            )
        }
        else -> { // Устойчивость по Гурвицу (3-й порядок)
            val a1 = Random.nextInt(1, 6)
            val a2 = Random.nextInt(1, 6)
            val makeStable = Random.nextBoolean()
            val a3 = if (makeStable) {
                Random.nextInt(1, maxOf(2, a1 * a2))
            } else {
                a1 * a2 + Random.nextInt(1, 6)
            }
            val d2 = a1 * a2 - a3
            val isStab = d2 > 0 && a1 > 0 && a2 > 0 && a3 > 0
            val aComp = arrayOf(
                doubleArrayOf(0.0, 1.0, 0.0),
                doubleArrayOf(0.0, 0.0, 1.0),
                doubleArrayOf(-a3.toDouble(), -a2.toDouble(), -a1.toDouble())
            )
            TrainerProblem(
                topic = "Устойчивость (Гурвиц)",
                prompt = "Устойчива ли система с характеристическим многочленом?",
                matrixDisplay = "D(s) = s³ + ${a1}s² + ${a2}s + $a3",
                isYesNo = true,
                correctYesNo = isStab,
                explanation = "Критерий Гурвица для 3-го порядка:\n" +
                        "• Все коэффициенты > 0: a₁=$a1, a₂=$a2, a₃=$a3 (✅)\n" +
                        "• Главный минор Δ₂ = a₁·a₂ − a₃ = $a1·$a2 − $a3 = $d2\n" +
                        if (isStab) "✅ Δ₂ = $d2 > 0 ➔ Система АСИМПТОТИЧЕСКИ УСТОЙЧИВА!"
                        else "❌ Δ₂ = $d2 ≤ 0 ➔ Система НЕУСТОЙЧИВА!",
                matrixA = aComp
            )
        }
    }
}

@Composable
fun ExamTrainerDialog(
    math: MatrixMath,
    onDismiss: () -> Unit,
    onLoadToA: (Array<DoubleArray>) -> Unit
) {
    var topicIdx by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf(generateTrainerProblem(0, math)) }
    var userAnswer by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var showSolution by remember { mutableStateOf(false) }
    var totalSolved by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }

    fun nextProblem(newTopic: Int = topicIdx) {
        topicIdx = newTopic
        problem = generateTrainerProblem(newTopic, math)
        userAnswer = ""
        feedback = null
        showSolution = false
    }

    fun submitAnswer(isOk: Boolean) {
        if (feedback == null) {
            totalSolved++
            if (isOk) { correctCount++; streak++ } else { streak = 0 }
        }
        feedback = if (isOk) Pair(true, "✅ Верно! Отличная работа!") else Pair(false, "❌ Неверно. Нажмите «💡 Решение», чтобы увидеть разбор.")
    }

    val cardBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF0A1120)
    val borderCol = if (appIsLightTheme) Color(0xFFCBD5E1) else Color(0xFF24334D)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.95f).heightIn(max = 730.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = CardDark),
            border = BorderStroke(1.2.dp, borderCol)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🎓 Тренажёр к экзамену", color = TextWhite, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        Text("✅ Верно: $correctCount / $totalSolved  •  🔥 Серия: $streak", color = AccentEmerald, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(cardBg).border(1.dp, borderCol, RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) { Text("✕", color = TextWhite, fontWeight = FontWeight.Bold) }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    QuickActionChip("det(A)", if (topicIdx == 0) AccentCyan else TextDim, if (topicIdx == 0) AccentCyan.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { nextProblem(0) }
                    QuickActionChip("λ₁, λ₂", if (topicIdx == 1) AccentPurple else TextDim, if (topicIdx == 1) AccentPurple.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { nextProblem(1) }
                    QuickActionChip("Управл.", if (topicIdx == 2) AccentAmber else TextDim, if (topicIdx == 2) AccentAmber.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { nextProblem(2) }
                    QuickActionChip("Гурвиц", if (topicIdx == 3) AccentEmerald else TextDim, if (topicIdx == 3) AccentEmerald.copy(0.2f) else Color(0xFF1E293B), Modifier.weight(1f)) { nextProblem(3) }
                }

                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(cardBg).border(1.dp, borderCol, RoundedCornerShape(12.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(problem.prompt, color = TextWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(problem.matrixDisplay, color = AccentCyan, fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                if (problem.isYesNo) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { submitAnswer(problem.correctYesNo) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald.copy(0.2f)),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AccentEmerald)
                        ) { Text("✅ ДА", color = AccentEmerald, fontWeight = FontWeight.ExtraBold) }
                        Button(
                            onClick = { submitAnswer(!problem.correctYesNo) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF87171).copy(0.2f)),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFF87171))
                        ) { Text("❌ НЕТ", color = Color(0xFFF87171), fontWeight = FontWeight.ExtraBold) }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(9.dp)).background(cardBg).border(1.2.dp, AccentCyan, RoundedCornerShape(9.dp)).padding(horizontal = 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            BasicTextField(
                                value = userAnswer,
                                onValueChange = { userAnswer = it },
                                textStyle = TextStyle(color = TextWhite, fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace),
                                singleLine = true,
                                cursorBrush = SolidColor(AccentCyan),
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (userAnswer.isEmpty()) Text("Введите ответ...", color = TextDim.copy(0.6f), fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                val expNum = problem.expectedNumeric
                                val expPair = problem.expectedTwoRoots
                                val ok = when {
                                    expNum != null -> {
                                        val v = parseSmartCell(userAnswer)
                                        v != null && abs(v - expNum) < 1e-3
                                    }
                                    expPair != null -> {
                                        val nums = userAnswer.replace('−', '-').split(Regex("[,;\\s]+")).mapNotNull { it.toDoubleOrNull() }.sorted()
                                        nums.size == 2 && abs(nums[0] - expPair.first) < 1e-3 && abs(nums[1] - expPair.second) < 1e-3
                                    }
                                    else -> false
                                }
                                submitAnswer(ok)
                            },
                            modifier = Modifier.height(42.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(9.dp)
                        ) { Text("Проверить", color = Color.White, fontWeight = FontWeight.Bold) }
                    }
                }

                feedback?.let { (isOk, msg) ->
                    val col = if (isOk) AccentEmerald else Color(0xFFF87171)
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(col.copy(0.15f)).border(1.dp, col, RoundedCornerShape(9.dp)).padding(9.dp)
                    ) { Text(msg, color = col, fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuickActionChip("💡 Решение", AccentAmber, AccentAmber.copy(0.15f), Modifier.weight(1f)) { showSolution = !showSolution }
                    problem.matrixA?.let { mA ->
                        QuickActionChip("➔ в A", AccentPurple, AccentPurple.copy(0.15f), Modifier.weight(0.75f)) {
                            onLoadToA(mA); onDismiss()
                        }
                    }
                    QuickActionChip("🎲 Новая", AccentCyan, AccentCyan.copy(0.18f), Modifier.weight(1f)) { nextProblem() }
                }

                if (showSolution) {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(cardBg).border(1.dp, AccentAmber.copy(0.5f), RoundedCornerShape(10.dp)).padding(10.dp)
                    ) {
                        Text(problem.explanation, color = TextWhite, fontSize = 12.sp, fontFamily = FontFamily.Monospace, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

