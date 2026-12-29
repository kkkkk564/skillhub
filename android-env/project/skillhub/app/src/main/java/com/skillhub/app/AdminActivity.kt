package com.skillhub.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.lifecycle.Lifecycle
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
import com.skillhub.app.ui.SegmentedTabs
import com.skillhub.app.ui.SkillCardView
import com.skillhub.app.ui.badge
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.skillSquare
import com.skillhub.app.ui.staggerIn
import com.skillhub.app.ui.statusStyle
import com.skillhub.app.ui.tagChip
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AdminActivity : BaseActivity() {

    private var tab = 0
    private var page = 1
    private var hasMore = false
    private var loadingMore = false
    private var job: Job? = null

    private lateinit var tabsRow: SegmentedTabs
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var refreshBtn: FrameLayout
    private lateinit var refreshIcon: IconView
    private var refreshing = false
    private var refreshSeq = 0
    private var refreshStartedAt = 0L
    private var spin: ObjectAnimator? = null
    private var autoRefreshJob: Job? = null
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

        // 与「我的」页「我发布的 / 我收藏的」同款分段控件：白滑块平滑平移，不再整块重建
        tabsRow = SegmentedTabs(this, titles).apply {
            layoutParams = lp(-1, dp(46)).also { it.topMargin = dp(14) }
            // 必须显式限定接收者：apply 块内裸写 select 会解析到组件自身的
            // select，造成 onSelect → select → onSelect 无限递归
            onSelect = { this@AdminActivity.select(it) }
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
        tab = tabIndex
        tabsRow.select(tabIndex)
        reload()
    }

    override fun onResume() {
        super.onResume()
        if (seen) reload(silent = true) else seen = true
        startAutoRefresh()
    }

    override fun onPause() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        super.onPause()
    }

    /** 前台每 10 秒静默刷新当前页签；只在第一页、列表顶部时执行。 */
    private fun startAutoRefresh() {
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = lifecycleScope.launch {
            while (isActive) {
                delay(10_000L)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    page == 1 && !loadingMore && !refreshing &&
                    scroll.scrollY <= dp(8) && job?.isActive != true
                ) {
                    reload(silent = true)
                }
            }
        }
    }

    private fun select(i: Int) {
        if (i == tab && list.childCount > 0) return
        tab = i
        reload()
    }

    private fun reload(manual: Boolean = false, seq: Int = 0, silent: Boolean = false) {
        page = 1
        hasMore = false
        loadingMore = false
        job?.cancel()
        // 手动/静默刷新先保留旧内容，等新数据回来再替换，避免整页先变空再弹出
        if (!manual && !silent) list.removeAllViews()
        load(manual, seq, silent)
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

    private fun load(manual: Boolean = false, seq: Int = 0, silent: Boolean = false) {
        val p = page
        if (p == 1 && !manual && !silent) loading.show(true)
        job = lifecycleScope.launch {
            try {
                when (tab) {
                    0 -> {
                        val j = Api.get("/admin/skills/pending", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { Skill.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderSkills(items, p == 1, animate = !silent)
                    }
                    1 -> {
                        val j = Api.get("/admin/skills/taken-down", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { Skill.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderSkills(items, p == 1, animate = !silent)
                    }
                    else -> {
                        val j = Api.get("/admin/reports", mapOf("page" to "$p", "pageSize" to "20"))
                        val items = j.arr("items").objs().map { ReportGroup.from(it) }
                        hasMore = j.optBoolean("hasMore", false)
                        renderReports(items, p == 1, animate = !silent)
                    }
                }
            } catch (e: Throwable) {
                if (!silent) onApiError(e)
            } finally {
                if (p == 1) {
                    when {
                        manual -> scheduleFinishRefresh(seq)
                        !silent -> loading.show(false)
                    }
                }
                loadingMore = false
            }
        }
    }

    private fun renderSkills(items: List<Skill>, reset: Boolean, animate: Boolean = true) {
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
        // 与「我的」页一致：切换页签后卡片逐条淡入上移，替代整列直接弹出
        if (reset && animate && items.isNotEmpty()) list.staggerIn()
    }

    override fun onDestroy() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        spin?.cancel()
        super.onDestroy()
    }

    private fun renderReports(items: List<ReportGroup>, reset: Boolean, animate: Boolean = true) {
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
        if (reset && animate && items.isNotEmpty()) list.staggerIn()
    }
}
