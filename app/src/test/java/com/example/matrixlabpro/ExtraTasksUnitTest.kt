package com.example.matrixlabpro

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ExtraTasksUnitTest {
    private val math = MatrixMath()

    private fun assertMatrixClose(expected: Array<DoubleArray>, actual: Array<DoubleArray>, tol: Double = 1e-6) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals(expected[i].size, actual[i].size)
            for (j in expected[i].indices) {
                assertEquals("Mismatch at [$i][$j]", expected[i][j], actual[i][j], tol)
            }
        }
    }

    @Test
    fun testAPlusBTimesC() {
        val a = arrayOf(doubleArrayOf(1.0, 2.0), doubleArrayOf(3.0, 4.0))
        val b = arrayOf(doubleArrayOf(2.0, 0.0, 1.0), doubleArrayOf(1.0, 3.0, -1.0))
        val c = arrayOf(doubleArrayOf(1.0, 2.0), doubleArrayOf(0.0, -1.0), doubleArrayOf(4.0, 1.0))
        val bc = math.multiply(b, c)!!
        val res = math.add(a, bc)!!
        // B*C = [[6, 5], [-3, -2]], A + B*C = [[7, 7], [0, 2]]
        val expected = arrayOf(doubleArrayOf(7.0, 7.0), doubleArrayOf(0.0, 2.0))
        assertMatrixClose(expected, res)
    }

    @Test
    fun testMatrixPolynomialHornerAndCayleyHamilton() {
        val a = arrayOf(doubleArrayOf(2.0, 1.0), doubleArrayOf(1.0, 3.0))
        // P(A) = 2A^2 - 3A + 5I
        // A^2 = [[5, 5], [5, 10]] => 2A^2 - 3A + 5I = [[10-6+5, 10-3], [10-3, 20-9+5]] = [[9, 7], [7, 16]]
        val pRes = evaluateMatrixPolynomial(math, a, doubleArrayOf(2.0, -3.0, 5.0))
        assertMatrixClose(arrayOf(doubleArrayOf(9.0, 7.0), doubleArrayOf(7.0, 16.0)), pRes)

        // Cayley-Hamilton: char poly of A is lambda^2 - 5*lambda + 5 => P_char(A) = 0
        val zero = evaluateMatrixPolynomial(math, a, doubleArrayOf(1.0, -5.0, 5.0))
        assertMatrixClose(arrayOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(0.0, 0.0)), zero)
    }

    @Test
    fun testDiscreteLqrSisoAndMimo() {
        // SISO double integrator: x(k+1) = [[1, 1], [0, 1]] x(k) + [[0.5], [1]] u(k)
        val a = arrayOf(doubleArrayOf(1.0, 1.0), doubleArrayOf(0.0, 1.0))
        val b = arrayOf(doubleArrayOf(0.5), doubleArrayOf(1.0))
        val q = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0))
        val r = arrayOf(doubleArrayOf(1.0))

        val res = solveDiscreteLQR(math, a, b, q, r)
        assertTrue("Residual too high: ${res.relativeResidual}", res.relativeResidual < 1e-9)
        assertTrue("Closed loop must be Schur stable, rho=${res.spectralRadius}", res.spectralRadius < 1.0)
        // Symmetry of P
        assertEquals(res.pMat[0][1], res.pMat[1][0], 1e-9)
        // P positive definite: P00 > 0 and det(P) > 0
        assertTrue(res.pMat[0][0] > 0.0)
        assertTrue(math.determinant(res.pMat)!! > 0.0)

        // MIMO 2x2
        val bMimo = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0))
        val rMimo = arrayOf(doubleArrayOf(2.0, 0.0), doubleArrayOf(0.0, 1.0))
        val resMimo = solveDiscreteLQR(math, a, bMimo, q, rMimo)
        assertTrue(resMimo.relativeResidual < 1e-9)
        assertTrue(resMimo.spectralRadius < 1.0)
    }

    @Test
    fun testAckermannModalControlAllThreeMethods() {
        // 3x3 SISO controllable system
        val a = arrayOf(
            doubleArrayOf(0.0, 1.0, 0.0),
            doubleArrayOf(0.0, 0.0, 1.0),
            doubleArrayOf(1.0, -2.0, 3.0)
        )
        val bSiso = arrayOf(doubleArrayOf(0.0), doubleArrayOf(0.0), doubleArrayOf(1.0))
        val desired = listOf(Complex(-1.0, 0.0), Complex(-2.0, 1.0), Complex(-2.0, -1.0))

        for (method in listOf(0, 1, 2)) {
            val (report, kMat) = buildAckermannFormulaReport(math, a, bSiso, desired, method)
            assertTrue(report.isNotBlank())
            val cl = math.subtract(a, math.multiply(bSiso, kMat)!!)!!
            val eigs = math.eigenvalues(cl)
            // Verify every desired pole appears in closed-loop spectrum
            for (dp in desired) {
                val minDist = eigs.minOf { (it - dp).abs() }
                assertTrue("Method $method missed pole $dp (got $eigs)", minDist < 1e-4)
            }
        }

        // MIMO 2x2 system with 2 inputs
        val a2 = arrayOf(doubleArrayOf(1.0, 2.0), doubleArrayOf(0.0, 3.0))
        val b2 = arrayOf(doubleArrayOf(1.0, 0.0), doubleArrayOf(0.0, 1.0))
        val desired2 = listOf(Complex(-2.0, 0.0), Complex(-4.0, 0.0))
        for (method in listOf(0, 1, 2)) {
            val (_, kMat) = buildAckermannFormulaReport(math, a2, b2, desired2, method)
            val cl = math.subtract(a2, math.multiply(b2, kMat)!!)!!
            val eigs = math.eigenvalues(cl)
            for (dp in desired2) {
                val minDist = eigs.minOf { (it - dp).abs() }
                assertTrue("MIMO method $method missed pole $dp (got $eigs)", minDist < 1e-4)
            }
        }
    }
}
