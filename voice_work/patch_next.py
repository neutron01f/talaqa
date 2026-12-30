p='app/src/main/java/com/iqadam/english/MainActivity.kt'; s=open(p,encoding='utf8').read()
def sub(a,b):
    global s
    assert s.count(a)==1,(a,s.count(a)); s=s.replace(a,b)
a=s.index('        val st = nextStory(); val tk = nextTalk()\n        val pathDone'); b=s.index('        val state = steps.map { it.done }\n',a)
body=s[a:b]
s=s[:a]+'        val steps = daySteps()\n'+s[b:]
sub('    private fun home() {\n', '''    private fun daySteps(): List<Step> {
        val n = done(); val sd = sound()
''' + body + '''        return steps
    }

    /** أول خطوة لم تُنجز من خطوات اليوم، إن بقيت. */
    private fun pendingStep() = daySteps().firstOrNull { !it.done }
    private fun nextStep() { pendingStep()?.go?.invoke() ?: home() }
    private fun addNext() { pendingStep()?.let { s -> col.addView(button("التالي في يومك: ${s.title.substringAfter('|')}") { s.go() }, lp(14)) } }

    private fun home() {
''')
# القصة والمحادثة: أول إنجاز في اليوم ينقل إلى الخطوة التالية لا إلى قصة أخرى
sub('col.addView(button("✓ قرأتها، القصة التالية") { finished("stories", st.title); stampToday("story"); markStreak(); story(nextStory()) }, lp(16))',
    'col.addView(button(if (did("story")) "✓ قرأتها، القصة التالية" else "✓ قرأتها، إلى الخطوة التالية") {\n            val daily = !did("story"); finished("stories", st.title); stampToday("story"); markStreak()\n            if (daily) nextStep() else story(nextStory())\n        }, lp(16))')
sub('col.addView(button("✓ أنهيت، التالية") { finished("talks", t.title); stampToday("talk"); markStreak(); talk(nextTalk()) }, lp(18))',
    'col.addView(button(if (did("talk")) "✓ أنهيت، المحادثة التالية" else "✓ أنهيت، إلى الخطوة التالية") {\n            val daily = !did("talk"); finished("talks", t.title); stampToday("talk"); markStreak()\n            if (daily) nextStep() else talk(nextTalk())\n        }, lp(18))')
# شاشات النهاية: زر الخطوة التالية أولًا
sub('col.addView(button("إلى اليوم") { home() }, lp(14))\n            return\n        }\n        val l = t.lines[i]', 'addNext()\n            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())\n            return\n        }\n        val l = t.lines[i]')
sub('col.addView(button("إلى اليوم") { home() }, lp(14))\n            return\n        }\n        val word = list[i]', 'addNext()\n            col.addView(button("إلى اليوم", "#E5E7EB", TEXT) { home() }, lp())\n            return\n        }\n        val word = list[i]')
sub('        else {\n            if (done() < lessons.size) col.addView', '        else {\n            addNext()\n            if (done() < lessons.size) col.addView')
sub('            if (!ok) col.addView(button("راجع الدرس") { bookPage(u, 0) }, lp(14))\n', '            if (ok) addNext()\n            if (!ok) col.addView(button("راجع الدرس") { bookPage(u, 0) }, lp(14))\n')
sub('col.addView(button("أعد التمرين", "#E5E7EB", TEXT) { earDrill', 'if (ok) addNext()\n            col.addView(button("أعد التمرين", "#E5E7EB", TEXT) { earDrill')
sub('if (right == checks.size) { finished("homework", h.title); stampToday("inst"); markStreak() }\n', 'if (right == checks.size) { val daily = !did("inst"); finished("homework", h.title); stampToday("inst"); markStreak(); if (daily) nextStep() }\n')
sub('{ stampToday("speak"); markStreak(); home() }', '{ val daily = !did("speak"); stampToday("speak"); markStreak(); if (daily) nextStep() else home() }')
# مراجعة الكلمات تفتح كلمات دائمًا، حتى لو لا شيء مستحقًا
sub('if (review.isEmpty()) "لا كلمات مستحقة • افتح دروسك السابقة"', 'if (review.isEmpty()) "لا كلمات مستحقة • راجع كلمات للتقوية"')
sub('{ if (review.isEmpty()) pastLessons() else reviewDue(review.shuffled().take(15), 0, ::home) },', '{ reviewDue(review.ifEmpty { practiceWords() }.shuffled().take(15), 0, ::home) },')
sub('    private fun daySteps(): List<Step> {', '    /** كلمات أيام الطريق المنجزة، وإلا فكلمات اليوم القادم. */\n    private fun practiceWords() = lessons.take(done()).ifEmpty { lessons.take(1) }.flatMap { it.words }.distinctBy { it.en }\n\n    private fun daySteps(): List<Step> {')
# تصفير كل التقدّم والإعدادات برمز
sub('            prefs.edit().putInt("sound", 0).apply(); Toast.makeText(this, "عادت مرحلة الأصوات، ودروسك السابقة محفوظة", Toast.LENGTH_LONG).show(); home()\n        }, lp(16))\n',
    '            prefs.edit().putInt("sound", 0).apply(); Toast.makeText(this, "عادت مرحلة الأصوات، ودروسك السابقة محفوظة", Toast.LENGTH_LONG).show(); home()\n        }, lp(16))\n        col.addView(button("تصفير كل شيء والبدء من الصفر", "#FEE2E2", BAD) { askReset() }, lp(24))\n')
sub('    private val thumbs = ', '''    /** يمسح الإنجازات والقراءات والإعدادات بعد إدخال الرمز؛ صورك المرفوعة تبقى. */
    private fun askReset() {
        val code = android.widget.EditText(this).apply {
            hint = "الرمز"; gravity = Gravity.CENTER
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        android.app.AlertDialog.Builder(this).setTitle("تصفير كل شيء")
            .setMessage("سيُمسح كل ما أنجزته وقرأته وترجع الإعدادات إلى أصلها. لا يمكن التراجع.")
            .setView(code).setNegativeButton("إلغاء", null)
            .setPositiveButton("تصفير") { _, _ ->
                if (code.text.toString() == "1122") {
                    prefs.edit().clear().commit(); Reminder.schedule(this)
                    Toast.makeText(this, "رجع التطبيق إلى الصفر", Toast.LENGTH_LONG).show(); recreate()
                } else Toast.makeText(this, "الرمز غير صحيح", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private val thumbs = ''')
open(p,'w',encoding='utf8').write(s)
g='app/build.gradle'; t=open(g,encoding='utf8').read().replace('versionCode 35','versionCode 36').replace('versionName "28.0"','versionName "29.0"'); open(g,'w',encoding='utf8').write(t)
