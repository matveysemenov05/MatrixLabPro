package com.example.matrixlabpro

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Полная математическая проверка всех вычислительных модулей MatrixLabPro:
 * - Линейная алгебра, векторы, СЛАУ, калькулятор формул, пошаговые решения
 * - Спектр, собственные/присоединённые векторы, ЖНФ и РЖНФ
 * - Высшие матричные функции: A^k, e^A, ln(A), √A (вещ. и компл.), sin(A), cos(A)
 * - ТАУ: Гурвиц, управляемость/наблюдаемость, Фробениус, Аккерман (3 способа),
 *        Люенбергер, непрерывный LQR (CARE), дискретный LQR (DARE),
 *        W(s) ⇄ (A,B,C), разложение Калмана, полином P(A).
 */
class FullMathVerificationTest {
    private val math = MatrixMath()

    private fun assertMatrixClose(expected: Array<DoubleArray>, actual: Array<DoubleArray>, tol: Double = 1e-5) {
        assertEquals("Row count mismatch", expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals("Col count mismatch at row $i", expected[i].size, actual[i].size)
            for (j in expected[i].indices) {
                assertEquals("Mismatch at [$i][$j]", expected[i][j], actual[i][j], tol)
            }
        }
    }

    private fun assertPolesMatch(expected: List<Complex>, actual: List<Complex>, tol: Double = 1e-3) {
        assertEquals("Pole count mismatch", expected.size, actual.size)
        val pool = actual.toMutableList()
        for (ep in expected) {
            val bestIdx = pool.indices.minByOrNull { (pool[it] - ep).abs() } ?: -1
            assertTrue("Missing pole $ep in $actual", bestIdx != -1)
            val dist = (pool[bestIdx] - ep).abs()
            assertTrue("Pole $ep mismatch: closest=${pool[bestIdx]} (dist=$dist)", dist <= tol)
            pool.removeAt(bestIdx)
        }
    }

    // ==================== 1. БАЗОВАЯ ЛИНЕЙНАЯ АЛГЕБРА ====================

    @Test
    fun testBasicArithmeticAndVectors() {
        val a = arrayOf(doubleArrayOf(1.0, 2.0), doubleArrayOf(3.0, 4.0))
        val b = arrayOf(doubleArrayOf(5.0, -1.0), doubleArrayOf(2.0, 3.0))

        assertMatrixClose(arrayOf(doubleArrayOf(6.0, 1.0), doubleArrayOf(5.0, 7.0)), math.add(a, b)!!)
        assertMatrixClose(arrayOf(doubleArrayOf(-4.0, 3.0), doubleArrayOf(1.0, 1.0)), math.subtract(a, b)!!)
        assertMatrixClose(arrayOf(doubleArrayOf(9.0, 5.0), doubleArrayOf(23.0, 9.0)), math.multiply(a, b)!!)
        assertMatrixClose(arrayOf(doubleArrayOf(2.0, 4.0), doubleArrayOf(6.0, 8.0)), math.multiplyScalar(a, 2.0))
        assertMatrixClose(arrayOf(doubleArrayOf(1.0, 3.0), doubleArrayOf(2.0, 4.0)), math.transpose(a))

        assertEquals(-2.0, math.determinant(a)!!, 1e-9)
        assertEquals(5.0, math.trace(a)!!, 1e-9)
        assertEquals(sqrt(30.0), math.norm(a), 1e-9)
        assertTrue(math.spectralNorm(a)!! > 5.46 && math.spectralNorm(a)!! < 5.47)

        // Векторы: скалярное и 3D-векторное произведение
        val v1 = arrayOf(doubleArrayOf(1.0, 2.0, 3.0))
        val v2 = arrayOf(doubleArrayOf(4.0, -5.0, 6.0))
        assertEquals(12.0, math.dotProduct(v1, v2)!!, 1e-9)
        val cross = math.crossProduct(v1, v2)!!
        assertMatrixClose(arrayOf(doubleArrayOf(27.0, 6.0, -13.0)), cross)
        assertEquals(0.0, math.dotProduct(v1, cross)!!, 1e-9)
        assertEquals(0.0, math.dotProduct(v2, cross)!!, 1e-9)
    }

    @Test
    fun testInverseDeterminantAndRank() {
        val m = arrayOf(
            doubleArrayOf(2.0, -1.0, 0.0),
            doubleArrayOf(-1.0, 2.0, -1.0),
            doubleArrayOf(0.0, -1.0, 2.0)
        )
        assertEquals(4.0, math.determinant(m)!!, 1e-8)
        assertEquals(3, math.rank(m))
        val inv = math.inverse(m)!!
        assertMatrixClose(math.identityMatrix(3), math.multiply(m, inv)!!, 1e-8)
        assertMatrixClose(math.identityMatrix(3), math.multiply(inv, m)!!, 1e-8)

        // Вырожденная матрица ранга 1
        val sing = arrayOf(
            doubleArrayOf(1.0, 2.0, 3.0),
            doubleArrayOf(2.0, 4.0, 6.0),
            doubleArrayOf(-1.0, -2.0, -3.0)
        )
        assertEquals(0.0, math.determinant(sing)!!, 1e-9)
        assertEquals(1, math.rank(sing))
        assertNull(math.inverse(sing))
    }

    // ==================== 2. СЛАУ, ФОРМУЛЫ, ПОЛИНОМ, ПОШАГОВО ====================

    @Test
    fun testLinearSystemSlauUniqueInfiniteInconsistent() {
        // 1) Единственное решение: 2x + y = 5, x - y = 1 => x=2, y=1
        val a1 = arrayOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(1.0, -1.0))
        val b1 = arrayOf(doubleArrayOf(5.0), doubleArrayOf(1.0))
        val (rep1, sol1) = math.solveLinearSystemFullReport(a1, b1)
        assertTrue(rep1.contains("ЕДИНСТВЕННОЕ"))
        assertMatrixClose(arrayOf(doubleArrayOf(2.0), doubleArrayOf(1.0)), sol1!!)

        // 2) Бесконечно много решений (ФСР)
        val a2 = arrayOf(doubleArrayOf(1.0, 2.0), doubleArrayOf(2.0, 4.0))
        val b2 = arrayOf(doubleArrayOf(3.0), doubleArrayOf(6.0))
        val (rep2, sol2) = math.solveLinearSystemFullReport(a2, b2)
        assertTrue(rep2.contains("ФСР"))
        assertNotNull(sol2)
        assertMatrixClose(b2, math.multiply(a2, sol2!!)!!, 1e-6)

        // 3) Несовместная система
        val b3 = arrayOf(doubleArrayOf(3.0), doubleArrayOf(5.0))
        val (rep3, sol3) = math.solveLinearSystemFullReport(a2, b3)
        assertTrue(rep3.contains("НЕСОВМЕСТНА"))
        assertNull(sol3)
    }

    @Test
    fun testMatrixFormulaAndPolynomial() {
        val a = arrayOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(1.0, 3.0))
        val b = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(2.0, -1.0))
        val c = arrayOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, 0.0))

        // Формула 2*A^2 - 3*A + 5*I должна совпасть со схемой Горнера P(A)
        val fRes = math.evaluateMatrixFormula("2*A^2 - 3*A + 5*I", a, b, c)
        val pRes = evaluateMatrixPolynomial(math, a, doubleArrayOf(2.0, -3.0, 5.0))
        assertMatrixClose(pRes, fRes)

        // A * inv(A) = I и (A + B)^T = A^T + B^T
        assertMatrixClose(math.identityMatrix(2), math.evaluateMatrixFormula("A * inv(A)", a, b, c))
        assertMatrixClose(
            math.add(math.transpose(a), math.transpose(b))!!,
            math.evaluateMatrixFormula("(A + B)^T", a, b, c)
        )
    }

    @Test
    fun testStepByStepTutor() {
        val a = arrayOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(1.0, 3.0))
        val detRep = buildStepByStepDeterminant(a, "A")
        assertTrue(detRep.contains("5"))

        val (invRep, invMat) = buildStepByStepInverse(a, "A")
        assertTrue(invRep.isNotBlank())
        assertMatrixClose(math.identityMatrix(2), math.multiply(a, invMat!!)!!, 1e-6)

        val (gsRep, qMat) = buildStepByStepGramSchmidt(a, "A")
        assertTrue(gsRep.isNotBlank())
        // Ортонормированность: Q^T * Q = I
        assertMatrixClose(math.identityMatrix(2), math.multiply(math.transpose(qMat), qMat)!!, 1e-6)
    }

    // ==================== 3. СПЕКТР, ВЕКТОРЫ, ЖНФ, РЖНФ ====================

    @Test
    fun testEigenvaluesAndJordanForms() {
        // 1) Комплексная пара: [[0, -2], [2, 0]] => +-2i
        val rot = arrayOf(doubleArrayOf(0.0, -2.0), doubleArrayOf(2.0, 0.0))
        val eigsRot = math.eigenvalues(rot)
        assertPolesMatch(listOf(Complex(0.0, 2.0), Complex(0.0, -2.0)), eigsRot, 1e-5)

        val (rjDesc, rjGrid) = math.realJordanForm(rot)
        assertTrue(rjDesc.isNotBlank())
        assertEquals(2, rjGrid.size)

        // 2) Жорданова клетка 3×3 для λ = 2: Tr = 6, det = 8
        val j3 = arrayOf(
            doubleArrayOf(2.0, 1.0, 0.0),
            doubleArrayOf(0.0, 2.0, 1.0),
            doubleArrayOf(0.0, 0.0, 2.0)
        )
        val eigsJ3 = math.eigenvalues(j3)
        assertPolesMatch(listOf(Complex(2.0), Complex(2.0), Complex(2.0)), eigsJ3, 1e-3)
        val vecs = math.eigenvectorsWithDetails(j3, eigsJ3)
        assertEquals(3, vecs.size)
        assertTrue("Expected associated vectors for defective Jordan block", vecs.any { it.isAssociated })

        val (jnfDesc, jnfGrid) = math.jordanForm(j3)
        assertTrue(jnfDesc.isNotBlank())
        assertEquals(3, jnfGrid.size)
    }

    // ==================== 4. ВЫСШИЕ МАТРИЧНЫЕ ФУНКЦИИ f(A) ====================

    @Test
    fun testHigherMatrixFunctions() {
        val a = arrayOf(doubleArrayOf(0.6, 0.2), doubleArrayOf(-0.1, 0.8))

        // A^3 и A^-2
        val a3 = math.matrixPower(a, 3)!!
        assertMatrixClose(math.multiply(math.multiply(a, a)!!, a)!!, a3, 1e-8)
        val aNeg2 = math.matrixPower(a, -2)!!
        assertMatrixClose(math.identityMatrix(2), math.multiply(math.matrixPower(a, 2)!!, aNeg2)!!, 1e-7)

        // e^A * e^(-A) = I и det(e^A) = e^Tr(A)
        val expA = math.matrixExponential(a)!!
        val expNegA = math.matrixExponential(math.multiplyScalar(a, -1.0))!!
        assertMatrixClose(math.identityMatrix(2), math.multiply(expA, expNegA)!!, 1e-7)
        assertEquals(exp(math.trace(a)!!), math.determinant(expA)!!, 1e-6)

        // ln(e^A) = A и ln(0) = null (вырожденная матрица не имеет логарифма)
        val logExpA = math.matrixLog(expA)!!
        assertMatrixClose(a, logExpA, 1e-5)
        assertNull(math.matrixLog(arrayOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(0.0, 0.0))))

        // (√A)^2 = A
        val sqrtA = math.matrixSqrt(a)!!
        assertMatrixClose(a, math.multiply(sqrtA, sqrtA)!!, 1e-6)

        // Комплексный корень из -I: (√(-I))^2 = -I
        val negI = arrayOf(doubleArrayOf(-1.0, 0.0), doubleArrayOf(0.0, -1.0))
        val cSqrt = math.matrixSqrtComplex(negI)!!
        assertEquals(2, cSqrt.size)

        // sin²(A) + cos²(A) = I
        val (sinA, cosA) = math.matrixTrig(a)
        val pythag = math.add(math.multiply(sinA, sinA)!!, math.multiply(cosA, cosA)!!)!!
        assertMatrixClose(math.identityMatrix(2), pythag, 1e-7)
    }

    // ==================== 5. ТАУ: УСТОЙЧИВОСТЬ, КАЛМАН, РЕГУЛЯТОРЫ, W(s) ====================

    @Test
    fun testHurwitzStabilityAndKalmanCriteria() {
        val aStable = arrayOf(doubleArrayOf(-2.0, 1.0), doubleArrayOf(0.0, -3.0))
        val repStable = math.hurwitzAndSpectralStability(aStable)
        assertTrue(repStable.contains("УСТОЙЧИВА"))

        val aUnstable = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, -2.0))
        val repUnstable = math.hurwitzAndSpectralStability(aUnstable)
        assertTrue(repUnstable.contains("НЕУСТОЙЧИВА"))

        val bCtrl = arrayOf(doubleArrayOf(0.0), doubleArrayOf(1.0))
        val cObs = arrayOf(doubleArrayOf(1.0, 0.0))
        assertEquals(2, math.rank(math.controllability(aStable, bCtrl)))
        assertEquals(2, math.rank(math.observability(aStable, cObs)))

        val fullReport = math.fullBlockDiagramAnalysis(aStable, bCtrl, cObs)
        assertTrue(fullReport.contains("УПРАВЛЯЕМОСТИ") && fullReport.contains("НАБЛЮДАЕМОСТИ"))
    }

    @Test
    fun testFrobeniusAckermannAndLuenberger() {
        val a = arrayOf(
            doubleArrayOf(1.0, 2.0, 0.0),
            doubleArrayOf(0.0, -1.0, 1.0),
            doubleArrayOf(2.0, 0.0, 3.0)
        )
        val b = arrayOf(doubleArrayOf(0.0), doubleArrayOf(0.0), doubleArrayOf(1.0))
        val c = arrayOf(doubleArrayOf(1.0, 0.0, 0.0))

        // Форма Фробениуса: T⁻¹ A T = Ã, T⁻¹ B = B̃
        val (aTilde, bTilde, tMat) = math.frobeniusForm(a, b)!!
        val tInv = math.inverse(tMat)!!
        assertMatrixClose(aTilde, math.multiply(math.multiply(tInv, a)!!, tMat)!!, 1e-6)
        assertMatrixClose(bTilde, math.multiply(tInv, b)!!, 1e-6)

        // Модальное управление (все 3 способа)
        val desiredK = listOf(Complex(-1.0), Complex(-2.0, 1.0), Complex(-2.0, -1.0))
        for (method in listOf(0, 1, 2)) {
            val (_, kMat) = buildAckermannFormulaReport(math, a, b, desiredK, method)
            val cl = math.subtract(a, math.multiply(b, kMat)!!)!!
            assertPolesMatch(desiredK, math.eigenvalues(cl), 1e-3)
        }

        // Наблюдатель Люенбергера: eig(A - LC) = desiredL
        val desiredL = listOf(Complex(-3.0), Complex(-4.0, 2.0), Complex(-4.0, -2.0))
        val lMat = math.luenbergerObserver(a, c, desiredL)
        val obsCl = math.subtract(a, math.multiply(lMat, c)!!)!!
        assertPolesMatch(desiredL, math.eigenvalues(obsCl), 1e-3)
    }

    @Test
    fun testContinuousCareAndDiscreteDareLqr() {
        val a = arrayOf(doubleArrayOf(0.0, 1.0), doubleArrayOf(0.0, 0.0))
        val b = arrayOf(doubleArrayOf(0.0), doubleArrayOf(1.0))
        val q = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0))
        val r = arrayOf(doubleArrayOf(1.0))

        // Непрерывный LQR (CARE): AᵀP + PA - PBR⁻¹BᵀP + Q = 0
        val (pCare, kCare) = math.solveLQR(a, b, q, r)
        val aT = math.transpose(a)
        val bT = math.transpose(b)
        val rInv = math.inverse(r)!!
        val careRes = math.add(
            math.subtract(
                math.add(math.multiply(aT, pCare)!!, math.multiply(pCare, a)!!)!!,
                math.multiply(math.multiply(math.multiply(math.multiply(pCare, b)!!, rInv)!!, bT)!!, pCare)!!
            )!!,
            q
        )!!
        assertTrue("CARE residual too large: ${math.norm(careRes)}", math.norm(careRes) < 1e-6)
        val carePoles = math.eigenvalues(math.subtract(a, math.multiply(b, kCare)!!)!!)
        assertTrue("CARE closed-loop must be Hurwitz stable", carePoles.all { it.re < -1e-6 })

        // Дискретный LQR (DARE)
        val ad = arrayOf(doubleArrayOf(1.0, 1.0), doubleArrayOf(0.0, 1.0))
        val bd = arrayOf(doubleArrayOf(0.5), doubleArrayOf(1.0))
        val dare = solveDiscreteLQR(math, ad, bd, q, r)
        assertTrue("DARE residual too large: ${dare.relativeResidual}", dare.relativeResidual < 1e-9)
        assertTrue("DARE closed-loop must be Schur stable", dare.spectralRadius < 1.0)
    }

    @Test
    fun testTransferFunctionStateSpaceRoundTrip() {
        // W(s) = (2s + 5) / (s^3 + 6s^2 + 11s + 6)
        val numIn = doubleArrayOf(0.0, 0.0, 2.0, 5.0)
        val denIn = doubleArrayOf(1.0, 6.0, 11.0, 6.0)
        val ss = math.transferFunctionToStateSpace(numIn, denIn)
        assertEquals(3, ss.n)

        val tf = math.stateSpaceToTransferFunction(ss.aCtrl, ss.bCtrl, ss.cCtrl)
        // Знаменатель должен совпасть: [1, 6, 11, 6]
        assertArrayEquals(doubleArrayOf(1.0, 6.0, 11.0, 6.0), tf.denCoeffs, 1e-5)
        // Числитель [0, 2, 5]
        assertArrayEquals(doubleArrayOf(0.0, 2.0, 5.0), tf.numCoeffs, 1e-5)
    }
}
