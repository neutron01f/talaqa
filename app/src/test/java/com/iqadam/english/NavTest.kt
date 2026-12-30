package com.iqadam.english

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

/** قطرة الشريط السفلي: قطعة واحدة بلا شقّ ولا سنّ في كل الاتجاهات، ولا تنسى مكانها بين الصفحات. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-ldrtl-w393dp-h851dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NavTest {
    private lateinit var a: MainActivity
    private val order = listOf(0, 1, 4, 2, 3)
    private val tint = order.map { Color.parseColor(Tokens.accentOf(it)) }
    private val icons = listOf(R.drawable.ic_today, R.drawable.ic_library, R.drawable.ic_dict, R.drawable.ic_school, R.drawable.ic_settings)
    private val labels = listOf("اليوم", "المكتبة", "القاموس", "المعهد", "الإعدادات")

    @Before fun open() {
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); frames(90)
    }
    @After fun close() { a.finish() }

    private fun frames(n: Int) = repeat(n) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16)) }
    private fun <T> get(o: Any, name: String): T { @Suppress("UNCHECKED_CAST") return o.javaClass.getDeclaredField(name).apply { isAccessible = true }.get(o) as T }
    private fun call(name: String) { MainActivity::class.java.declaredMethods.first { it.name == name && it.parameterCount == 0 }.apply { isAccessible = true }.invoke(a); layout() }
    private fun exact(px: Int) = View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY)
    private fun layout() { val dm = a.resources.displayMetrics; val v = a.window.decorView; v.measure(exact(dm.widthPixels), exact(dm.heightPixels)); v.layout(0, 0, dm.widthPixels, dm.heightPixels) }
    private fun find(v: View): LiquidNav? { if (v is LiquidNav) return v; if (v is android.view.ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i))?.let { return it }; return null }
    private fun nav() = find(a.window.decorView)!!
    private fun centre(n: LiquidNav, i: Int) = n.width * (1 - (i + .5f) / 5)
    private fun picture(n: LiquidNav) = Bitmap.createBitmap(n.width, n.height, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.parseColor("#F4F5F8")); n.draw(Canvas(it)) }

    /** كل صف وكل عمود من القطرة قطعة واحدة، وحافتها العليا ترتفع مرة وتنزل مرة فقط. */
    private fun check(n: LiquidNav, where: String) {
        val b = Bitmap.createBitmap(n.width, n.height, Bitmap.Config.ARGB_8888); Canvas(b).drawPath(get<Path>(n, "blob"), Paint().apply { color = Color.BLACK })
        val px = IntArray(b.width * b.height); b.getPixels(px, 0, b.width, 0, 0, b.width, b.height); fun on(x: Int, y: Int) = px[y * b.width + x] != 0
        for (y in 0 until b.height) { val xs = (0 until b.width).filter { on(it, y) }; if (xs.isNotEmpty()) assertEquals("شقّ في الصف $y • $where", xs.last() - xs.first() + 1, xs.size) }
        val tops = ArrayList<Int>()
        for (x in 0 until b.width) { val ys = (0 until b.height).filter { on(x, it) }; if (ys.isNotEmpty()) { assertEquals("شقّ في العمود $x • $where", ys.last() - ys.first() + 1, ys.size); tops.add(ys.first()) } }
        val peak = tops.indexOf(tops.min())
        for (i in 1 until tops.size) assertTrue("سنّ في الحافة العليا عند $i • $where • $tops", if (i <= peak) tops[i] <= tops[i - 1] + 1 else tops[i] >= tops[i - 1] - 1)
    }

    @Test fun theDropStaysInOnePiece() {
        val n = LiquidNav(a, labels, icons, 0, tint[0], null, accents = tint) {}
        a.setContentView(FrameLayout(a).apply { addView(n, FrameLayout.LayoutParams(-1, -2)) }); layout(); frames(90)
        val dir = File(System.getProperty("shots.dir") ?: "build/screens", "nav").apply { mkdirs() }
        for (from in 0..4) for (to in 0..4) if (from != to) {
            n.select(from, tint[from]); frames(120); assertEquals(centre(n, from), get<Float>(n, "cx"), .5f)
            n.select(to, tint[to])
            for (f in 0 until 45) {
                frames(1); val p = picture(n); check(n, "$from←$to إطار $f")
                assertTrue("القطرة خارج الشريط", get<Float>(n, "cx") in 20f..n.width - 20f)
                if (f % 2 == 0 && f < 40) FileOutputStream(File(dir, "${from}_${to}_%02d.png".format(f))).use { p.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            frames(60); assertEquals(centre(n, to), get<Float>(n, "cx"), .5f); assertEquals(false, get<Boolean>(n, "running"))
        }
    }

    @Test fun openingAPageKeepsTheDropInItsPlace() {
        call("more"); frames(120); val shell = nav(); val at = centre(shell, 1); assertEquals(at, get<Float>(shell, "cx"), .5f)
        call("hardSounds"); val page = nav(); assertTrue(page !== shell)
        repeat(12) { frames(1); assertEquals("تحركت عند فتح الصفحة", at, get<Float>(page, "cx"), 1f) }
        call("more"); assertTrue(nav() === shell); repeat(12) { frames(1); assertEquals("تحركت عند الرجوع", at, get<Float>(shell, "cx"), 1f) }
        // الانتقال من داخل صفحة إلى قسم آخر حركة واحدة لا ترجع إلى الوراء
        call("hardSounds"); frames(5); val p2 = nav(); val x = centre(p2, 3); p2.dispatchTouchEvent(MotionEvent.obtain(0, 0, MotionEvent.ACTION_UP, x, 60f, 0))
        var before = get<Float>(p2, "cx"); repeat(60) { frames(1); if (it == 20) layout(); val now = get<Float>(nav(), "cx"); assertTrue("رجعت من $before إلى $now", now <= before + 3f); before = now }
        frames(60); assertEquals(centre(nav(), 3), get<Float>(nav(), "cx"), 1f)
    }

    @Test fun theDropFollowsTheFinger() {
        call("home"); frames(120); val n = nav(); val pager = get<TabPager>(a, "pager"); val w = pager.width.toFloat(); val t = SystemClock.uptimeMillis()
        fun touch(action: Int, x: Float) { val e = MotionEvent.obtain(t, SystemClock.uptimeMillis(), action, x, 700f, 0); if (action == MotionEvent.ACTION_DOWN || !get<Boolean>(pager, "dragging")) pager.onInterceptTouchEvent(e) else pager.onTouchEvent(e) }
        touch(MotionEvent.ACTION_DOWN, w * .1f); touch(MotionEvent.ACTION_MOVE, w * .2f)
        for (i in 1..20) { touch(MotionEvent.ACTION_MOVE, w * (.2f + .4f * i / 20)); frames(1) }
        frames(30); assertEquals(.4f, pager.pos, .02f); assertEquals("بين اليوم والمكتبة", n.width * (1 - .9f / 5), get<Float>(n, "cx"), 4f)
        touch(MotionEvent.ACTION_UP, w * .6f); frames(90); val i = pager.pos.toInt(); assertEquals(centre(n, i), get<Float>(n, "cx"), .5f); assertEquals(i, get<Int>(n, "selected"))
    }
}
