package com.iqadam.english

import android.app.AlertDialog
import android.os.Looper
import android.text.Spannable
import android.text.style.BackgroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowDialog
import java.time.Duration

/** خيار التلوين في النقر المطوّل يلوّن فعلًا ويُحفظ، في كل كلمة بصفحات الدروس وفي القصص. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "ar-ldrtl-w393dp-h851dp-xhdpi")
class WordColorTest {
    private lateinit var a: MainActivity
    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private fun View.all(): Sequence<View> = sequence { yield(this@all); if (this@all is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).all()) }
    private fun call(name: String, vararg args: Any) { MainActivity::class.java.declaredMethods.first { it.name == name && it.parameterCount == args.size }.apply { isAccessible = true }.invoke(a, *args); pass(20); layout() }
    private fun layout() { val d = a.window.decorView; val m = a.resources.displayMetrics; d.measure(View.MeasureSpec.makeMeasureSpec(m.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(m.heightPixels, View.MeasureSpec.EXACTLY)); d.layout(0, 0, m.widthPixels, m.heightPixels) }
    @Suppress("UNCHECKED_CAST") private fun <T> field(name: String) = MainActivity::class.java.getDeclaredField(name).apply { isAccessible = true }.get(a) as T
    private fun words() = a.window.decorView.all().filterIsInstance<TextView>().filter { it.isLongClickable && it.text is Spannable && it.layout != null && Library.wordRanges(it.text.toString()).isNotEmpty() }.toList()
    private fun colored(t: TextView) = (t.text as Spannable).getSpans(0, t.text.length, BackgroundColorSpan::class.java).map { (t.text as Spannable).getSpanStart(it) }
    private fun hold(t: TextView): AlertDialog { t.performLongClick(); pass(5); return ShadowAlertDialog.getLatestAlertDialog() }
    private fun choose(d: AlertDialog, label: String) { val s = shadowOf(d); val i = s.items.indexOfFirst { it == label }; assertTrue("«$label» ليس في ${s.items.toList()}", i >= 0); s.clickOnItem(i); pass(5) }

    @Before fun open() {
        RuntimeEnvironment.getApplication().getSharedPreferences("p", 0).edit().putInt("done", 6).commit()
        ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); pass(50)
    }
    @After fun close() { runCatching { call("home") }; a.finish(); pass(50) }

    @Test fun potIsColouredAndStaysColoured() {
        val u = field<List<Unit_>>("units").first { it.number == 4 }
        call("bookPage", u, 0); val pot = { words().first { it.text.toString() == "Pot" } }
        choose(hold(pot()), "تلوين هذه الكلمة"); assertEquals(listOf(0), colored(pot())); assertTrue(words().filter { it.text.toString() != "Pot" }.all { colored(it).isEmpty() })
        call("bookPage", u, 0); assertEquals("ينحفظ", listOf(0), colored(pot()))
        choose(hold(pot()), "إزالة تلوين الكلمة"); assertTrue(colored(pot()).isEmpty())
        call("bookPage", u, 0); assertTrue(colored(pot()).isEmpty())
    }

    /** كل خيار تلوين يظهر في أي مكان من صفحات الكتاب كلها يغيّر الشاشة. */
    @Test fun everyColourChoiceInTheBookDoesSomething() {
        // الكتاب كله نحو دقيقتين: FULL_BOOK=1؛ وإلا صفحة من كل خمس
        val step = if (System.getenv("FULL_BOOK") != null) 1 else 5
        var seen = 0; val bad = ArrayList<String>()
        val pages = MainActivity::class.java.declaredMethods.first { it.name == "pagesOf" }.apply { isAccessible = true }
        for (u in field<List<Unit_>>("units")) for (i in 0 until (pages.invoke(a, u) as List<*>).size step step) {
            call("bookPage", u, i)
            for (t in words()) {
                val d = hold(t); val label = shadowOf(d).items.filter { "تلوين" in it }
                if (label.none { it == "تلوين هذه الكلمة" }) bad.add("${u.number}/$i «${t.text}» بلا تلوين كلمة")
                for (l in label) { val before = colored(t).size to t.background; choose(d, l.toString()); if (before == colored(t).size to t.background) bad.add("${u.number}/$i «${t.text}»: $l") }
                d.dismiss(); ShadowDialog.reset(); seen++ // Robolectric يحتفظ بكل نافذة فُتحت حتى تمتلئ الذاكرة
            }
        }
        println("colour choices checked: $seen"); assertTrue(bad.take(20).joinToString("\n"), bad.isEmpty()); assertTrue("$seen", seen > 1000 / step) // 1429 في الكتاب كله، 278 في عينة الخمس
    }

    @Test fun storyWordsStillColour() {
        val st = Library.stories(RuntimeEnvironment.getApplication().assets.open("stories.txt").bufferedReader().readText()).first()
        call("story", st); val t = words().first { it.text.length > 20 }; val at = words().indexOf(t)
        choose(hold(t), "تلوين هذه الكلمة"); assertEquals(1, colored(t).size); call("story", st); assertEquals(1, colored(words()[at]).size)
        choose(hold(words()[at]), "إزالة تلوين الكلمة"); assertEquals(0, colored(words()[at]).size)
    }
}
