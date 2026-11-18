package com.skillhub.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.Enums
import com.skillhub.app.net.ReportGroup
import com.skillhub.app.net.Skill
import com.skillhub.app.net.arr
import com.skillhub.app.net.objs
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.IconView
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.SkillCardView
import com.skillhub.app.ui.badge
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.skillSquare
import com.skillhub.app.ui.statusStyle
import com.skillhub.app.ui.tagChip
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class AdminActivity : BaseActivity() {

    private var tab = 0
    private var page = 1
    private var hasMore = false
    private var loadingMore = false
    private var job: Job? = null

    private lateinit var tabsRow: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var refreshBtn: FrameLayout
    private lateinit var refreshIcon: IconView
    private var refreshing = false
    private var refreshSeq = 0
    private var refreshStartedAt = 0L
    private var spin: ObjectAnimator? = null
    private val loading by lazy { LoadingOverlay(this) }

    private val titles = arrayOf("待审核", "已下架", "举报")
    private var seen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }
        val col = vcol().apply { setPadding(dp(20), dp(12), dp(20), 0) }

        val bar = hrow()
        bar.addView(roundBtn(Ico.BACK, 40, 18) { finish() })
        bar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        refreshBtn = roundBtn(Ico.REFRESH, 40, 18) { manualRefresh() }
        refreshBtn.contentDescription = "刷新"
        refreshIcon = refreshBtn.getChildAt(0) as IconView
        bar.addView(refreshBtn)
        col.addView(bar, lp(-1, -2))

        col.addView(tv("管理端", 30f, C.text, bold = true).apply {
            layoutParams = lp(-2, -2).also { it.topMargin = dp(14) }
        })

        tabsRow = hrow().apply {
            background = roundBg(C.track, 16)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = lp(-1, dp(44)).also { it.topMargin = dp(14) }
        }
        col.addView(tabsRow)

        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
        }
        list = vcol().apply {
            setPadding(0, dp(14), 0, dp(120))
        }
        scroll.addView(list, LinearLayout.LayoutParams(-1, -2))
        scroll.setOnScrollChangeListener { _, _, top, _, _ ->
            val child = scroll.getChildAt(0) ?: return@setOnScrollChangeListener
            if (top + scroll.height >= child.height - dp(280)) loadMore()
        }
        col.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        root.addView(col, FrameLayout.LayoutParams(-1, -1))
        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        val tabIndex = intent.getIntExtra("tab", 0).coerceIn(0, 2)
        renderTabs()
        select(tabIndex)
    }

    override fun onResume() {
        super.onResume()
        if (seen) reload() else seen = true
    }

    private fun renderTabs() {
        tabsRow.removeAllViews()
        for (i in titles.indices) {
            val selected = i == tab
            val t = tv(titles[i], 13.5f, if (selected) C.text else C.text2, bold = selected).apply {
                gravity = Gravity.CENTER
                background = if (selected) roundBg(C.card, 13) else null
                if (selected) elevation = 0f
                isClickable = true
                setOnClickListener { select(i) }
            }
            tabsRow.addView(t, lp(0, -1, 1f))
        }
    }

    private fun select(i: Int) {
        if (i == tab && list.childCount > 0) {
            renderTabs()
            return
        }
        tab = i
        renderTabs()
        reload()
    }

    private fun reload(manual: Boolean = false, seq: Int = 0) {
        page = 1
        hasMore = false
        loadingMore = false
        job?.cancel()
        // 手动刷新时先保留旧内容，等新数据回来再替换，避免整页先变空再弹出
        if (!manual) list.removeAllViews()
        load(manual, seq)
    }

    /** 右上角刷新：图标连续旋转 + 旧列表轻微压暗，数据回来后淡入新内容 */
    private fun manualRefresh() {
        if (refreshing) return
        val seq = ++refreshSeq
        refreshStartedAt = SystemClock.uptimeMillis()
        refreshing = true
        refreshBtn.isEnabled = false
        refreshBtn.animate().alpha(0.55f).setDuration(120).start()
        startSpin()
        if (list.childCount > 0) {
            list.animate().cancel()
            list.animate()
                .alpha(0.38f)
                .translationY(-dp(3).toFloat())
                .setDuration(180)
                .start()
        }
        reload(manual = true, seq = seq)
    }

    private fun startSpin() {
        refreshIcon.animate().cancel()
        spin?.cancel()
        spin = ObjectAnimator.ofFloat(refreshIcon, "rotation", 0f, 360f).apply {
            duration = 720
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun stopSpin() {
        spin?.cancel()
        spin = null
        refreshIcon.animate().cancel()
        // 停在任意角度都会让图标歪着，补一小段转到 360° 后归零
        val current = refreshIcon.rotation % 360f
        refreshIcon.rotation = current
        refreshIcon.animate()
            .rotation(360f)
            .setDuration(180)
            .withEndAction { refreshIcon.rotation = 0f }
            .start()
    }

    private fun scheduleFinishRefresh(seq: Int) {
        // 本地接口往往几十毫秒就返回；留一个最短展示时间，动画才不会被闪一下吃掉
        val wait = (refreshStartedAt + 560L - SystemClock.uptimeMillis()).coerceAtLeast(0L)
        list.postDelayed({
            if (isFinishing || isDestroyed) return@postDelayed
            if (seq == refreshSeq && refreshing) finishRefresh()
        }, wait)
    }

    private fun finishRefresh() {
        refreshing = false
        refreshBtn.isEnabled = true
        refreshBtn.animate().alpha(1f).setDuration(160).start()
        stopSpin()
        list.animate().cancel()
        list.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(240)
            .setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
            .start()
    }

    private fun loadMore() {
        if (!hasMore || loadingMore) return
        loadingMore = true
        page += 1
        load()
    }

    private fun load(manual: Boolean = false, seq: Int = 0) {
        val p = page
        if (p == 1 && !manual) loading.show(true)
        job = lifecycleScope.launch {
            try {
                when (tab) {
                    0 -> {
                        val j = Api.get("/admin/skills/pending", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { Skill.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderSkills(items, p == 1)
                    }
                    1 -> {
                        val j = Api.get("/admin/skills/taken-down", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { Skill.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderSkills(items, p == 1)
                    }
                    else -> {
                        val j = Api.get("/admin/reports", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { ReportGroup.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderReports(items, p == 1)
                    }
                }
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                if (p == 1) {
                    if (manual) scheduleFinishRefresh(seq) else loading.show(false)
                }
                loadingMore = false
            }
        }
    }

    private fun renderSkills(items: List<Skill>, reset: Boolean) {
        // 手动刷新时旧列表要保留到数据返回，这里统一在替换瞬间清空
        if (reset) list.removeAllViews()
        if (reset && items.isEmpty()) {
            list.addView(emptyView(this, "没有内容", "换个筛选条件看看"))
            return
        }
        for (s in items) {
            val card = SkillCardView(this)
            card.bind(s, showStatus = true, subLine = "作者 " + s.author.nickname)
            card.setOnClickListener {
                startActivity(Intent(this, AdminDetailActivity::class.java).putExtra("id", s.id))
            }
            list.addView(card, lp(-1, -2).also { it.bottomMargin = dp(11) })
        }
    }

    override fun onDestroy() {
        spin?.cancel()
        super.onDestroy()
    }

    private fun renderReports(items: List<ReportGroup>, reset: Boolean) {
        if (reset) list.removeAllViews()
        if (reset && items.isEmpty()) {
            list.addView(emptyView(this, "没有待处理举报", "风平浪静"))
            return
        }
        for (g in items) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = roundBg(C.card, 18)
                elevation = 0f
                setPadding(dp(16), dp(15), dp(16), dp(14))
                isClickable = true
                setOnClickListener {
                    startActivity(
                        Intent(this@AdminActivity, AdminDetailActivity::class.java)
                            .putExtra("reportSkillId", g.skillId)
                    )
                }
            }
            val head = hrow()
            head.addView(skillSquare(g.skillName, "#5B8DEF", 32))
            val nameCol = vcol().apply { setPadding(dp(10), 0, 0, 0) }
            nameCol.addView(tv(g.skillName, 15.5f, C.text, bold = true, maxLines = 1))
            nameCol.addView(tv("作者 " + g.authorNickname + " · " + Time.rel(g.latestAt), 11.5f, C.text3).also {
                it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(3) }
            })
            head.addView(nameCol, LinearLayout.LayoutParams(0, -2, 1f))
            head.addView(badge("${g.pendingCount} 条", C.danger, C.dangerSoft))
            card.addView(head)

            val chips = hrow().apply { layoutParams = lp(-1, -2).also { it.topMargin = dp(10) } }
            for (r in g.reasons.take(4)) {
                chips.addView(tagChip(Enums.reason(r)).apply {
                    setTextColor(C.text2)
                    background = roundBg(C.soft, 8)
                    layoutParams = lp(-2, dp(24)).also { it.rightMargin = dp(6) }
                })
            }
            chips.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            val st = statusStyle(g.skillStatus)
            chips.addView(badge(st.label, st.ink, st.soft))
            card.addView(chips)

            list.addView(card, lp(-1, -2).also { it.bottomMargin = dp(11) })
        }
    }
}
