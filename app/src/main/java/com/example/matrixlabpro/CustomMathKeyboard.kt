package com.example.matrixlabpro

import android.graphics.Rect
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * Прибивает клавиатуру строго к нижнему краю видимой области экрана (вплотную к панели навигации),
 * полностью игнорируя позицию матрицы (anchorBounds) — при скролле стоит монолитно и не дёргается!
 */
private class ScreenBottomPositionProvider(
    private val hostView: View
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val visibleFrame = Rect()
        hostView.getWindowVisibleDisplayFrame(visibleFrame)
        val rootLoc = IntArray(2)
        hostView.rootView.getLocationOnScreen(rootLoc)
        val x = (visibleFrame.left - rootLoc[0]) + ((visibleFrame.width() - popupContentSize.width) / 2)
        val y = (visibleFrame.bottom - rootLoc[1]) - popupContentSize.height
        return IntOffset(x, y)
    }
}

private val KEYBOARD_POPUP_PROPERTIES = PopupProperties(
    focusable = false,
    dismissOnBackPress = true,
    dismissOnClickOutside = false,
    clippingEnabled = false
)

object MathKeyboardController {
    var enabled by mutableStateOf(true)
    var visible by mutableStateOf(false)
    var ownerId by mutableStateOf<String?>(null)
    var activeCellKey by mutableStateOf<String?>(null)
    var activeLabel by mutableStateOf("")
    var activeValue by mutableStateOf("")
    var imaginaryMode by mutableStateOf(false)

    private var onChangeCb: ((String) -> Unit)? = null
    private var onNextCb: (() -> Unit)? = null

    fun attach(
        owner: String,
        cellKey: String,
        label: String,
        currentVal: String,
        complexMode: Boolean = false,
        onChange: (String) -> Unit,
        onNext: (() -> Unit)? = null
    ) {
        ownerId = owner
        activeCellKey = cellKey
        activeLabel = label
        activeValue = if (!complexMode && currentVal == "0") "" else currentVal
        imaginaryMode = complexMode
        onChangeCb = onChange
        onNextCb = onNext
        visible = true
    }

    fun pressKey(key: String) {
        val cb = onChangeCb ?: return
        val cur = activeValue
        val next = when (key) {
            "⌫" -> if (cur.isNotEmpty()) cur.dropLast(1) else ""
            "C" -> ""
            "±" -> when {
                cur.startsWith("-") -> cur.removePrefix("-")
                cur.isEmpty() -> "-"
                else -> "-$cur"
            }
            "−" -> if (imaginaryMode) "$cur-" else if (cur.isEmpty()) "-" else if (cur.startsWith("-")) cur else "-$cur"
            "+" -> if (imaginaryMode) "$cur+" else cur
            "i" -> if (imaginaryMode && !cur.contains("i")) "${cur}i" else cur
            "/" -> if (!imaginaryMode && !cur.contains("/") && cur.isNotEmpty() && cur != "-") "$cur/" else cur
            "." -> {
                val part = cur.split('/', '+', '-').lastOrNull() ?: ""
                if (!part.contains(".")) (if (part.isEmpty()) "${cur}0." else "$cur.") else cur
            }
            "e" -> if (cur == "-") "-e" else "e"
            "➔" -> {
                if (!imaginaryMode && cur.isEmpty()) cb("0")
                onNextCb?.invoke()
                return
            }
            "⌄" -> {
                hide()
                return
            }
            else -> cur + key
        }
        activeValue = next
        cb(if (!imaginaryMode && next.isEmpty()) "0" else next)
    }

    fun hide(onlyIfOwner: String? = null) {
        if (onlyIfOwner != null && ownerId != onlyIfOwner) return
        if (!imaginaryMode && activeValue.isEmpty()) onChangeCb?.invoke("0")
        visible = false
        ownerId = null
        activeCellKey = null
        onChangeCb = null
        onNextCb = null
    }
}

@Composable
private fun KeyboardHeaderBar(opBg: Color, borderCol: Color) {
    val label = MathKeyboardController.activeLabel
    val value = MathKeyboardController.activeValue
    val isComplex = MathKeyboardController.imaginaryMode

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, color = TextDim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = value.ifEmpty { if (isComplex) "…" else "0" },
                color = AccentCyan,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(opBg)
                .border(1.dp, borderCol, RoundedCornerShape(8.dp))
                .clickable { MathKeyboardController.hide() }
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text("Готово ⌄", color = TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MathKeyButton(
    label: String,
    keyToken: String,
    modifier: Modifier = Modifier,
    bgColor: Color,
    textColor: Color,
    borderColor: Color,
    fontSizeSp: Int = 18
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectiveBg = if (isPressed) AccentCyan.copy(alpha = 0.30f) else bgColor
    val effectiveBorder = if (isPressed) AccentCyan else borderColor

    Box(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(effectiveBg)
            .border(if (isPressed) 1.5.dp else 1.dp, effectiveBorder, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                MathKeyboardController.pressKey(keyToken)
            },
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = textColor, fontSize = fontSizeSp.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun FloatingMathKeyboardPopup(myOwnerId: String) {
    val shouldShow by remember(myOwnerId) {
        derivedStateOf {
            MathKeyboardController.enabled &&
                    MathKeyboardController.visible &&
                    MathKeyboardController.ownerId == myOwnerId
        }
    }

    DisposableEffect(myOwnerId) {
        onDispose { MathKeyboardController.hide(onlyIfOwner = myOwnerId) }
    }

    if (!shouldShow) return

    val hostView = LocalView.current
    val density = LocalDensity.current
    val positionProvider = remember(hostView) { ScreenBottomPositionProvider(hostView) }
    val fullScreenWidthDp = remember(hostView, density) {
        val rect = Rect()
        hostView.getWindowVisibleDisplayFrame(rect)
        with(density) { rect.width().coerceAtLeast(320).toDp() }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = { MathKeyboardController.hide(onlyIfOwner = myOwnerId) },
        properties = KEYBOARD_POPUP_PROPERTIES
    ) {
        val isComplex = MathKeyboardController.imaginaryMode
        val panelBg = if (appIsLightTheme) Color(0xFFE2E8F0) else Color(0xFF0C1526)
        val numBg = if (appIsLightTheme) Color(0xFFFFFFFF) else Color(0xFF18253C)
        val opBg = if (appIsLightTheme) Color(0xFFF1F5F9) else Color(0xFF1F2F4D)
        val borderCol = if (appIsLightTheme) Color(0xFF94A3B8) else Color(0xFF2E4366)
        val delBg = Color(0xFFEF4444).copy(alpha = 0.18f)
        val delCol = Color(0xFFF87171)

        Column(
            modifier = Modifier
                .width(fullScreenWidthDp)
                .shadow(18.dp, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .background(panelBg)
                .border(1.2.dp, borderCol, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyboardHeaderBar(opBg = opBg, borderCol = borderCol)

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MathKeyButton("7", "7", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("8", "8", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("9", "9", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("⌫", "⌫", Modifier.weight(1f), delBg, delCol, delCol.copy(0.45f))
                MathKeyButton("C", "C", Modifier.weight(0.9f), opBg, AccentAmber, borderCol, 16)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MathKeyButton("4", "4", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("5", "5", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("6", "6", Modifier.weight(1f), numBg, TextWhite, borderCol)
                if (isComplex) {
                    MathKeyButton("−", "−", Modifier.weight(1f), opBg, AccentCyan, AccentCyan.copy(0.45f))
                    MathKeyButton("+", "+", Modifier.weight(0.9f), opBg, AccentCyan, AccentCyan.copy(0.45f))
                } else {
                    MathKeyButton("±", "±", Modifier.weight(1f), opBg, AccentCyan, AccentCyan.copy(0.45f))
                    MathKeyButton("/", "/", Modifier.weight(0.9f), opBg, AccentAmber, AccentAmber.copy(0.45f))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MathKeyButton("1", "1", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("2", "2", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton("3", "3", Modifier.weight(1f), numBg, TextWhite, borderCol)
                MathKeyButton(".", ".", Modifier.weight(1f), opBg, TextWhite, borderCol)
                if (isComplex) {
                    MathKeyButton("i", "i", Modifier.weight(0.9f), AccentAmber.copy(0.22f), AccentAmber, AccentAmber, 18)
                } else {
                    MathKeyButton("e", "e", Modifier.weight(0.9f), opBg, AccentPurple, AccentPurple.copy(0.45f), 17)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MathKeyButton("0", "0", Modifier.weight(2.05f), numBg, TextWhite, borderCol)
                if (isComplex) {
                    MathKeyButton("±", "±", Modifier.weight(1f), opBg, AccentCyan, AccentCyan.copy(0.45f))
                } else {
                    MathKeyButton("−", "−", Modifier.weight(1f), opBg, AccentCyan, AccentCyan.copy(0.45f))
                }
                MathKeyButton("Далее ➔", "➔", Modifier.weight(1.95f), AccentEmerald.copy(0.22f), AccentEmerald, AccentEmerald, 14)
            }
        }
    }
}