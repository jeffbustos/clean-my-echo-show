package dev.spaceblack.launcher.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.PopupWindow
import dev.spaceblack.launcher.R
import dev.spaceblack.launcher.core.Bg
import dev.spaceblack.launcher.ui.Tap
import dev.spaceblack.launcher.ui.longPressFeedback
import dev.spaceblack.launcher.ui.Fonts
import dev.spaceblack.launcher.ui.Sb

/**
 * Space Black system keyboard (Part 1 "Custom keyboard", O-03 decided: custom IME).
 * Lightweight Canvas-drawn view, native InputConnection, no permanent suggestion toolbar.
 * Four compact rows leave room for the focused editor on the landscape display.
 */
class SbIme : InputMethodService() {
    private var view: KeyboardView? = null
    override fun onCreateInputView(): View { Sb.init(this); return KeyboardView(this).also { view = it } }
    override fun onStartInputView(info: EditorInfo, restarting: Boolean) { super.onStartInputView(info, restarting); view?.configure(info) }
    override fun onFinishInputView(finishing: Boolean) { view?.cancelPress(); super.onFinishInputView(finishing) }
    override fun onEvaluateFullscreenMode() = false   // never take over the 480 px tall screen

    fun commit(s: String) { currentInputConnection?.commitText(s, 1) }
    fun backspace() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) ic.deleteSurroundingText(1, 0) else ic.commitText("", 1)
    }
    fun action(info: EditorInfo?) {
        val ic = currentInputConnection ?: return
        val a = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multi = (info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
        if (multi || a == EditorInfo.IME_ACTION_NONE || a == EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)); ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        } else ic.performEditorAction(a)
    }
    fun capsMode(info: EditorInfo?): Boolean {
        val ic = currentInputConnection ?: return false
        return info != null && info.inputType != InputType.TYPE_NULL && ic.getCursorCapsMode(info.inputType) != 0
    }
}

class KeyboardView(private val ime: SbIme) : View(ime) {
    enum class T { CHAR, SHIFT, BACK, MODE, PAGE, SPACE, ACTION, HIDE, NONE }
    data class Key(val x: Float, val y: Float, val w: Float, val label: String, val type: T = T.CHAR, val mod: Boolean = false, val enabled: Boolean = true, val action: Boolean = false) {
        // Built once per layout (build()), not per key on every frame and touch
        val rect = RectF(Sb.pxf(x), Sb.pxf(y), Sb.pxf(x + w), Sb.pxf(y + 54))
        val shadow = RectF(rect.left, rect.top + Sb.pxf(2), rect.right, rect.bottom + Sb.pxf(2))
        val fill = LinearGradient(0f, rect.top, 0f, rect.bottom, if (mod) 0xFF3B3C42.toInt() else 0xFF4B4C52.toInt(),
            if (mod) 0xFF35363B.toInt() else 0xFF424349.toInt(), Shader.TileMode.CLAMP)
    }
    enum class Layout { LETTERS, SYM1, SYM2, NUMERIC }

    private var layout = Layout.LETTERS
    private var shift = 0              // 0 off, 1 once, 2 caps lock
    private var lastShiftTap = 0L
    private var info: EditorInfo? = null
    private var keys: List<Key> = emptyList()
    private var pressed: Key? = null
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var popup: PopupWindow? = null
    private var popupChars: List<String> = emptyList()
    private var popupSel = 0
    private var popupX = 0f

    private val repeat = object : Runnable { override fun run() { if (pressed?.type == T.BACK) { ime.backspace(); Bg.main.postDelayed(this, 60) } } }
    private val longPress = Runnable { pressed?.let { showAccents(it) } }

    fun configure(e: EditorInfo) {
        cancelPress()
        info = e
        val cls = e.inputType and InputType.TYPE_MASK_CLASS
        layout = if (cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE || cls == InputType.TYPE_CLASS_DATETIME) Layout.NUMERIC else Layout.LETTERS
        shift = if (ime.capsMode(e)) 1 else 0
        build()
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), Sb.px(244))

    private fun actionLabel(): String = when ((info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION) {
        EditorInfo.IME_ACTION_SEARCH -> "⌕"; EditorInfo.IME_ACTION_GO -> "Go"; EditorInfo.IME_ACTION_NEXT -> "Next"
        EditorInfo.IME_ACTION_DONE -> "Done"; EditorInfo.IME_ACTION_SEND -> "Send"; else -> "Enter"
    }.let { if ((info?.inputType ?: 0) and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0) "Enter" else it }

    private fun build() {
        val k = ArrayList<Key>()
        fun row(y: Float, x0: Float, chars: List<String>) = chars.forEachIndexed { i, c -> k += Key(x0 + i * 91.2f, y, 84f, c) }
        when (layout) {
            Layout.NUMERIC -> {
                val t = info?.inputType ?: 0
                val phone = t and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_PHONE
                val signed = phone || t and InputType.TYPE_NUMBER_FLAG_SIGNED != 0
                val dec = phone || t and InputType.TYPE_NUMBER_FLAG_DECIMAL != 0 || t and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_DATETIME
                val labels = listOf("1", "2", "3", "⌫", "4", "5", "6", "−", "7", "8", "9", "+", "ABC", "0", ".", "✓")
                labels.forEachIndexed { i, l ->
                    val x = 14f + (i % 4) * 229f; val y = 5f + (i / 4) * 60f
                    k += when (l) {
                        "⌫" -> Key(x, y, 221f, l, T.BACK, mod = true)
                        "ABC" -> Key(x, y, 221f, l, T.MODE, mod = true, enabled = !phone)
                        "✓" -> Key(x, y, 139f, l, T.ACTION, action = true)
                        "−" -> Key(x, y, 221f, "-", mod = true, enabled = signed)
                        "+" -> Key(x, y, 221f, l, mod = true, enabled = phone)
                        "." -> Key(x, y, 221f, l, enabled = dec)
                        else -> Key(x, y, 221f, l)
                    }
                }
            }
            else -> {
                val (r1, r2, r3) = when (layout) {
                    Layout.LETTERS -> Triple("QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM").let { (a, b, c) -> Triple(a.map { "$it" }, b.map { "$it" }, c.map { "$it" }) }
                    Layout.SYM1 -> Triple("1234567890".map { "$it" }, listOf("@", "#", "$", "%", "&", "-", "+", "(", ")"), listOf("!", "*", "\"", "'", ":", ";", "?"))
                    else -> Triple(listOf("~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆"), listOf("£", "€", "¥", "^", "°", "=", "{", "}", "\\"), listOf("©", "®", "™", "_", "[", "]", "/"))
                }
                row(5f, 14f, r1); row(65f, 59.6f, r2); row(125f, 150.8f, r3)
                k += if (layout == Layout.LETTERS) Key(14f, 125f, 122f, "⇧", T.SHIFT, mod = true) else Key(14f, 125f, 122f, if (layout == Layout.SYM1) "1/2" else "2/2", T.PAGE, mod = true)
                k += Key(800f, 125f, 122f, "⌫", T.BACK, mod = true)
                k += Key(14f, 185f, 116f, if (layout == Layout.LETTERS) "?123" else "ABC", T.MODE, mod = true)
                k += Key(140f, 185f, 68f, ",", mod = true)
                k += Key(218f, 185f, 394f, "English", T.SPACE)
                k += Key(622f, 185f, 68f, ".", mod = true)
                k += Key(700f, 185f, 133f, actionLabel(), T.ACTION, action = true)
            }
        }
        k += Key(844f, 185f, 78f, "Hide", T.HIDE, mod = true)
        keys = k; invalidate()
    }

    private val icons = HashMap<Int, Drawable>()
    private fun drawIcon(c: Canvas, res: Int, r: RectF, size: Float, color: Int) {
        val d = icons.getOrPut(res) { context.getDrawable(res)!!.mutate() }
        val s = Sb.px(size); val l = (r.centerX() - s / 2).toInt(); val t = (r.centerY() - s / 2).toInt()
        d.setBounds(l, t, l + s, t + s); d.setTint(color); d.draw(c)
    }

    private val panel = RectF()

    override fun onDraw(c: Canvas) {
        panel.set(0f, 0f, width.toFloat(), height.toFloat())
        p.shader = null; p.color = 0xEB1E1F23.toInt(); c.drawRoundRect(panel, Sb.pxf(20), Sb.pxf(20), p)
        val rr = Sb.pxf(12)
        for (k in keys) {
            val r = k.rect
            val isPressed = k == pressed
            p.color = 0x59000000; c.drawRoundRect(k.shadow, rr, rr, p)
            p.shader = if (k.action || (k.type == T.SHIFT && shift > 0)) null.also { p.color = Sb.SELECT } else k.fill
            if (isPressed) { p.shader = null; p.color = if (k.action) 0xFF76818F.toInt() else 0xFF5A5B61.toInt() }
            c.drawRoundRect(r, rr, rr, p); p.shader = null
            val color = if (!k.enabled) 0x5598989D else if (k.mod) Sb.TEXT2 else Sb.TEXT
            when {
                k.type == T.HIDE -> drawIcon(c, R.drawable.sb_ic_keyboard_down, r, 30f, color)
                k.type == T.BACK -> drawIcon(c, R.drawable.sb_ic_backspace, r, 30f, color)
                k.type == T.SHIFT -> drawIcon(c, R.drawable.sb_ic_shift, r, 26f, if (shift == 2) Sb.TEXT else color)
                k.label == "⌕" -> drawIcon(c, R.drawable.sb_ic_search, r, 28f, Sb.TEXT)
                k.label == "✓" -> drawIcon(c, R.drawable.sb_ic_check, r, 30f, Sb.TEXT)
                else -> {
                    val small = k.mod || k.type == T.SPACE || k.label.length > 2
                    tp.typeface = Fonts.inter(if (small) 400 else 400); tp.textSize = Sb.pxf(if (k.type == T.SPACE) 18 else if (small) 19 else 25)
                    tp.color = if (k.type == T.SPACE) Sb.TEXT3 else color
                    val label = if (k.type == T.CHAR && layout == Layout.LETTERS && shift == 0) k.label.lowercase() else k.label
                    c.drawText(label, r.centerX(), r.centerY() - (tp.descent() + tp.ascent()) / 2, tp)
                }
            }
        }
    }

    private fun keyAt(x: Float, y: Float) = keys.firstOrNull { val r = it.rect; x >= r.left - Sb.pxf(4) && x <= r.right + Sb.pxf(4) && y >= r.top - Sb.pxf(3) && y <= r.bottom + Sb.pxf(3) }

    private var activePointer = MotionEvent.INVALID_POINTER_ID   // the finger on [pressed]

    private fun down(k: Key?) {
        pressed = k; invalidate()
        if (k == null) return
        Tap.play(this, keyboard = true)
        if (k.type == T.BACK) { ime.backspace(); Bg.main.postDelayed(repeat, 400) }
        if (k.type == T.CHAR && layout == Layout.LETTERS && ACCENTS.containsKey(k.label.lowercase())) Bg.main.postDelayed(longPress, 400)
    }

    private fun release(commit: Boolean) {
        Bg.main.removeCallbacks(repeat); Bg.main.removeCallbacks(longPress)
        val k = pressed; pressed = null; invalidate()
        if (popup != null) { if (commit) { ime.commit(popupChars[popupSel]); afterChar() }; dismissPopup(); return }
        if (commit && k != null) press(k)
    }

    fun cancelPress() {
        activePointer = MotionEvent.INVALID_POINTER_ID
        release(commit = false)
    }

    override fun onDetachedFromWindow() {
        cancelPress()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { activePointer = e.getPointerId(0); down(keyAt(e.x, e.y)?.takeIf { it.enabled }) }
            // Fast two-thumb typing: the next key lands before the last one lifts. Type the last one now, then track the new finger.
            MotionEvent.ACTION_POINTER_DOWN -> {
                release(commit = true)
                val i = e.actionIndex; activePointer = e.getPointerId(i)
                down(keyAt(e.getX(i), e.getY(i))?.takeIf { it.enabled })
            }
            MotionEvent.ACTION_MOVE -> if (popup != null) {
                val i = e.findPointerIndex(activePointer); if (i < 0) return true
                val idx = ((e.getX(i) - popupX) / Sb.pxf(78)).toInt().coerceIn(0, popupChars.size - 1)
                if (idx != popupSel) { popupSel = idx; (popup?.contentView as? AccentView)?.select(idx) }
            }
            MotionEvent.ACTION_POINTER_UP -> if (e.getPointerId(e.actionIndex) == activePointer) { release(commit = true); activePointer = MotionEvent.INVALID_POINTER_ID }
            MotionEvent.ACTION_UP -> { if (e.getPointerId(0) == activePointer) release(commit = true); activePointer = MotionEvent.INVALID_POINTER_ID }
            MotionEvent.ACTION_CANCEL -> { release(commit = false); activePointer = MotionEvent.INVALID_POINTER_ID }
        }
        return true
    }

    private fun press(k: Key) {
        when (k.type) {
            T.CHAR -> { ime.commit(if (layout == Layout.LETTERS && shift == 0) k.label.lowercase() else k.label); afterChar() }
            T.SPACE -> { ime.commit(" "); if (ime.capsMode(info) && shift == 0) { shift = 1; invalidate() } }
            T.BACK -> Unit
            T.SHIFT -> {
                val now = System.currentTimeMillis()
                shift = if (shift == 0) 1 else if (shift == 1 && now - lastShiftTap < 350) 2 else 0
                lastShiftTap = now; invalidate()
            }
            T.MODE -> { layout = if (layout == Layout.LETTERS) Layout.SYM1 else Layout.LETTERS; build() }
            T.PAGE -> { layout = if (layout == Layout.SYM1) Layout.SYM2 else Layout.SYM1; build() }
            T.ACTION -> ime.action(info)
            T.HIDE -> ime.requestHideSelf(0)
            T.NONE -> Unit
        }
    }

    private fun afterChar() { if (shift == 1) { shift = 0; invalidate() } }

    /** Long-press accents: popup 404 x 84 above the key; hold, slide, release (no extra screen or dialog). */
    private fun showAccents(k: Key) {
        val base = k.label.lowercase()
        val list = ACCENTS[base] ?: return
        popupChars = list.map { if (shift > 0) it.uppercase() else it }
        popupSel = 0
        val w = Sb.px(12 + popupChars.size * 78); val h = Sb.px(84)
        val v = AccentView(context, popupChars)
        val x = (k.rect.centerX() - w / 2f).coerceIn(0f, (width - w).toFloat())
        popupX = x + Sb.pxf(12)
        popup = PopupWindow(v, w, h, false).apply { isClippingEnabled = false; showAtLocation(this@KeyboardView, android.view.Gravity.NO_GRAVITY, x.toInt(), locationY() + k.rect.top.toInt() - h - Sb.px(14)) }
        pressed = null; invalidate()
    }

    private fun locationY(): Int { val l = IntArray(2); getLocationInWindow(l); return l[1] }

    fun dismissPopup() { popup?.dismiss(); popup = null }

    class AccentView(ctx: Context, private val chars: List<String>) : View(ctx) {
        private var sel = 0
        private val p = Paint(Paint.ANTI_ALIAS_FLAG)
        private val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Fonts.inter(400); textSize = Sb.pxf(25) }
        fun select(i: Int) { sel = i; invalidate() }
        override fun onDraw(c: Canvas) {
            p.color = 0xFA424349.toInt(); c.drawRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), Sb.pxf(18), Sb.pxf(18), p)
            chars.forEachIndexed { i, ch ->
                val r = RectF(Sb.pxf(12 + i * 78), Sb.pxf(12), Sb.pxf(12 + i * 78 + 70), Sb.pxf(72))
                p.color = if (i == sel) Sb.SELECT else 0xFF4B4C52.toInt(); c.drawRoundRect(r, Sb.pxf(12), Sb.pxf(12), p)
                tp.color = Sb.TEXT; c.drawText(ch, r.centerX(), r.centerY() - (tp.descent() + tp.ascent()) / 2, tp)
            }
        }
    }

    companion object {
        val ACCENTS = mapOf(
            "a" to listOf("à", "á", "â", "ä", "ã", "å", "ā"), "e" to listOf("è", "é", "ê", "ë", "ē"), "i" to listOf("ì", "í", "î", "ï", "ī"),
            "o" to listOf("ò", "ó", "ô", "ö", "õ", "ø"), "u" to listOf("ù", "ú", "û", "ü", "ū"), "n" to listOf("ñ", "ń"),
            "c" to listOf("ç", "ć", "č"), "s" to listOf("ß", "ś", "š"), "y" to listOf("ý", "ÿ"), "z" to listOf("ž", "ź", "ż"),
        )
    }
}
