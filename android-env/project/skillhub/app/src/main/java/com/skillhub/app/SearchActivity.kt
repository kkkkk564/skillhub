package com.skillhub.app

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.Skill
import com.skillhub.app.net.arr
import com.skillhub.app.net.objs
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.SkillCardView
import com.skillhub.app.ui.chip
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchActivity : BaseActivity() {

    private lateinit var list: LinearLayout
    private lateinit var hintBox: LinearLayout
    private lateinit var query: EditText
    private var job: Job? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val col = vcol().apply { setPadding(dp(20), dp(12), dp(20), dp(24)) }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        col.addView(bar, lp(-1, -2))

        col.addView(tv("搜索", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        })

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 16)
            setPadding(dp(14), 0, dp(6), 0)
            layoutParams = lp(-1, dp(50)).also { it.topMargin = dp(14) }
        }
        box.addView(com.skillhub.app.ui.IconView(this, Ico.SEARCH, 18, C.text3))
        query = EditText(this).apply {
            hint = "搜技能名、描述"
            inputType = InputType.TYPE_CLASS_TEXT
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTextColor(C.text)
            setHintTextColor(C.text3)
            setPadding(dp(10), 0, dp(10), 0)
            background = null
            isSingleLine = true
            includeFontPadding = false
            setOnEditorActionListener { _, _, _ ->
                runSearch(query.text.toString())
                true
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    schedule()
                }
            })
        }
        box.addView(query, LinearLayout.LayoutParams(0, dp(50), 1f))
        box.addView(roundBtn(Ico.CLOSE, 30, 14, C.soft, C.text2) {
            query.setText("")
        }, lp(dp(30), dp(30)))
        col.addView(box)

        hintBox = vcol().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(16) } }
        col.addView(hintBox)

        list = vcol().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(6) } }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(col)
        }
        col.addView(list)
        root.addView(sv, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        renderHints()
        query.requestFocus()
    }

    private fun renderHints() {
        hintBox.removeAllViews()
        val his = Session.history()
        if (his.isEmpty()) return
        val row = hrow()
        row.addView(tv("最近搜索", 12.5f, C.text3))
        row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        row.addView(tv("清空", 12.5f, C.text3).apply {
            isClickable = true
            setOnClickListener {
                Session.clearHistory()
                renderHints()
            }
        })
        hintBox.addView(row, lp(-1, -2))
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = lp(-1, -2).also { it.topMargin = dp(10) }
        }
        for (h in his.take(4)) {
            wrap.addView(chip(h, false, 30) {
                query.setText(h)
                query.setSelection(h.length)
            }.also { it.layoutParams = lp(-2, dp(30)).also { p -> p.rightMargin = dp(8) } })
        }
        hintBox.addView(wrap)
    }

    private fun schedule() {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ runSearch(query.text.toString()) }, 350)
    }

    private fun runSearch(q: String) {
        if (q.isBlank()) {
            list.removeAllViews()
            return
        }
        job?.cancel()
        job = lifecycleScope.launch {
            delay(120)
            try {
                val j = Api.get("/skills", mapOf("q" to q, "sort" to "new", "page" to "1", "pageSize" to "30"))
                val items = j.arr("items").objs().map { Skill.from(it) }
                list.removeAllViews()
                if (items.isEmpty()) {
                    list.addView(emptyView(this@SearchActivity, "没有找到「$q」", "换个关键词试试"))
                } else {
                    for (s in items) {
                        val card = SkillCardView(this@SearchActivity)
                        card.bind(s)
                        card.isClickable = true
                        card.setOnClickListener {
                            Session.pushHistory(q)
                            if (!Session.loggedIn) {
                                startActivity(
                                    Intent(this@SearchActivity, LoginActivity::class.java)
                                        .putExtra("redirectSkillId", s.id)
                                )
                            } else {
                                startActivity(
                                    Intent(this@SearchActivity, DetailActivity::class.java)
                                        .putExtra("id", s.id)
                                )
                            }
                        }
                        list.addView(card, lp(-1, -2).also { it.bottomMargin = dp(11) })
                    }
                }
            } catch (e: Throwable) {
                onApiError(e)
            }
        }
    }
}
