package com.skillhub.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.Skill
import com.skillhub.app.net.UpdateChecker
import com.skillhub.app.net.arr
import com.skillhub.app.net.i
import com.skillhub.app.net.objs
import com.skillhub.app.net.s
import com.skillhub.app.store.Session
import com.skillhub.app.ui.BaseActivity
import com.skillhub.app.ui.C
import com.skillhub.app.ui.Ico
import com.skillhub.app.ui.LoadingOverlay
import com.skillhub.app.ui.NavPill
import com.skillhub.app.ui.NoticeImage
import com.skillhub.app.ui.NoticeSheet
import com.skillhub.app.ui.SegmentedTabs
import com.skillhub.app.ui.SkillCardView
import com.skillhub.app.ui.Ink
import com.skillhub.app.ui.pressable
import com.skillhub.app.ui.pulse
import com.skillhub.app.ui.spinOnce
import com.skillhub.app.ui.staggerIn
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.attachFabGlass
import com.skillhub.app.ui.fab
import com.skillhub.app.ui.fabGlass
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.skillhub.app.ui.dropdownMenu
import kotlin.math.min

class MainActivity : BaseActivity() {

    private lateinit var panelHost: FrameLayout
    private lateinit var feedPanel: LinearLayout
    private lateinit var minePanel: LinearLayout
    private lateinit var pill: NavPill
    private lateinit var fabView: View
    private var tabAnimator: ValueAnimator? = null
    private var tabAnimGeneration = 0
    private var settledTab = 0
    private val loading by lazy { LoadingOverlay(this) }

    // ---- 发现 ----
    private lateinit var feedList: LinearLayout
    private lateinit var feedScroll: ScrollView
    private lateinit var feedFooter: TextView
    private val feedItems = ArrayList<Skill>()
    private var feedPage = 1
    private var feedHasMore = false
    private var feedLoading = false

    // ---- 我的 ----
    private lateinit var mineList: LinearLayout
    private lateinit var mineProfile: LinearLayout
    private lateinit var mineStats: LinearLayout
    private lateinit var mineTabs: SegmentedTabs
    private var mineTab = 0
    private val mineItems = ArrayList<Skill>()
    private var minePage = 1
    private var mineHasMore = false
    private var mineLoading = false
    // 我的页内容只构建一次：切换动画期间不再重建整页，避免掉帧。
    private var mineLoaded = false
    private var mineLoadedForToken: String? = null
    private var minePreloadStarted = false

    private var activeTab = 0
    private var autoRefreshJob: Job? = null
    private var noticeDot: View? = null
    private var noticePickCallback: ((String?) -> Unit)? = null

    /** 发布公告时选配图：取到 URI 后压成 base64 再回给弹窗，避免主线程做重活。 */
    private val pickNoticeImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val cb = noticePickCallback
        noticePickCallback = null
        if (uri == null) {
            cb?.invoke(null)
        } else {
            lifecycleScope.launch {
                val b64 = withContext(Dispatchers.IO) { NoticeImage.base64From(this@MainActivity, uri) }
                cb?.invoke(b64)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }

        // 两页放在同一个宿主里，切换时只在这个宿主内调整层级，
        // 底部的胶囊导航和 FAB 始终浮在页面之上。
        panelHost = FrameLayout(this)
        feedPanel = buildFeed()
        minePanel = buildMine()
        // 非当前页保持 VISIBLE 但 alpha=0：这样它的绘制缓存不会在隐藏时被丢弃，
        // 反向切换时不用在第一帧重录整页（尤其「发现」的 20 张卡片）。
        panelHost.addView(feedPanel, FrameLayout.LayoutParams(-1, -1))
        panelHost.addView(minePanel, FrameLayout.LayoutParams(-1, -1))
        snapTab(0)
        root.addView(panelHost, FrameLayout.LayoutParams(-1, -1))

        pill = NavPill(this)
        pill.onSelect = { switchTab(it) }
        pill.attachContent(panelHost, this)
        root.addView(pill)

        fabView = fab(activity = this) {
            requireLogin {
                startActivity(Intent(this, PublishActivity::class.java))
            }
        }
        fabView.attachFabGlass(panelHost, this)
        root.addView(fabView)

        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        loadFeed(reset = true)

        // 首页先落稳，再在后台把「我的」页预构建好；首次切过去时不用再
        // 现场创建 20 张卡片，动画就不会被主线程的布局/绑定工作打断。
        window.decorView.postDelayed({
            if (!minePreloadStarted) {
                minePreloadStarted = true
                loadMine(reset = true)
            }
        }, 450L)

        // 版本更新：静默检查，失败/跳过都不打扰
        lifecycleScope.launch { UpdateChecker.silentCheck(this@MainActivity) }
    }

    override fun onResume() {
        super.onResume()
        val dirty = Session.consumeDirty()
        Session.consumeFeedDirty()
        // 发布 / 编辑 / 删除后「我的」也需要重新取数；先标脏，等切换到该页再加载。
        if (dirty) mineLoaded = false
        // 从详情页 / 发布页 / 后台回到首页时总是拉一次第一页：
        // 其他用户发布的新技能没有本地 dirty 标记，不能只靠标记判断。
        // 已有列表时静默刷新，避免每次返回都整页闪一下“加载中”。
        if (activeTab == 1) loadMine(reset = true) else loadFeed(reset = true, silent = feedItems.isNotEmpty())
        refreshNoticeDot()
        startAutoRefresh()
        panelHost.post {
            pill.markContentDirty()
            fabView.fabGlass()?.markContentDirty()
        }
    }

    override fun onPause() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        super.onPause()
    }

    override fun onDestroy() {
        autoRefreshJob?.cancel()
        autoRefreshJob = null
        super.onDestroy()
    }

    /** 前台每 10 秒静默刷新一次发现页；只在列表顶部且没有请求时执行，避免打断浏览。 */
    private fun startAutoRefresh() {
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = lifecycleScope.launch {
            while (isActive) {
                delay(10_000L)
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    activeTab == 0 && !feedLoading && feedScroll.scrollY <= dp(8)
                ) {
                    loadFeed(reset = true, silent = true)
                }
            }
        }
    }

    private fun switchTab(i: Int) {
        if (i == activeTab) return

        // 如果上一次切换还没跑完，先把它落回「已经稳定显示」的那一页，
        // 再从干净状态开始新动画，快速连点时也不会出现残影或跳帧。
        val wasAnimating = tabAnimator != null
        val from = if (wasAnimating) settledTab else activeTab
        tabAnimGeneration++
        tabAnimator?.cancel()
        tabAnimator = null
        snapTab(from)
        settledTab = from
        activeTab = i
        pill.setActive(i)

        // 动画途中又点回起始页：直接落回稳定态，避免同一页同时充当进出两页。
        if (from == i) {
            animateFab(i == 0)
            return
        }

        animateTab(from, i)
        animateFab(i == 0)
        panelHost.postDelayed({
            pill.markContentDirty()
            fabView.fabGlass()?.markContentDirty()
        }, 400L)
        if (i == 1) {
            // 内容已预构建时不碰「我的」页；确实要取数也等动画落幕后，
            // 避免网络回包在主线程增删卡片、和动画抢同一帧。
            val needsLoad = !mineLoaded || mineLoadedForToken != Session.token
            if (needsLoad) {
                minePreloadStarted = true
                panelHost.postDelayed({
                    if (activeTab == 1 && !mineLoading &&
                        (!mineLoaded || mineLoadedForToken != Session.token)
                    ) {
                        loadMine(reset = true)
                    }
                }, 380L)
            }
        } else {
            // 从「我的」切回发现页时也拉一次，避免看到离开前的旧列表。
            panelHost.postDelayed({
                if (activeTab == 0 && !feedLoading) loadFeed(reset = true, silent = true)
            }, 380L)
        }
    }

    /** 把两页瞬间还原到某一页的稳定状态，只在动画开始前使用。 */
    private fun snapTab(tab: Int) {
        for (p in arrayOf(feedPanel, minePanel)) {
            p.alpha = 1f
            p.translationX = 0f
            p.scaleX = 1f
            p.scaleY = 1f
            p.visibility = View.VISIBLE
        }
        // 不隐藏离屏页，只把它变透明：离屏页的绘制缓存因此得以保留，
        // 下次切回来时第一帧不需要重新录制整页。
        feedPanel.alpha = if (tab == 0) 1f else 0f
        minePanel.alpha = if (tab == 1) 1f else 0f
        // 透明页仍然可见，必须让当前页吃掉空白区域的触摸，避免事件穿透到
        // 下面那张看不见的页面；同时把离屏页从无障碍树里摘掉。
        feedPanel.isClickable = tab == 0
        minePanel.isClickable = tab == 1
        feedPanel.importantForAccessibility =
            if (tab == 0) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        minePanel.importantForAccessibility =
            if (tab == 1) View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            else View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        panelHost.bringChildToFront(if (tab == 0) feedPanel else minePanel)
    }

    /**
     * 共享轴横向切换：新页从右侧滑入并淡入，旧页反向轻移并淡出。
     * 两页同屏交叉，背景色一致，所以中间不会闪白/闪灰。
     */
    private fun animateTab(from: Int, to: Int) {
        val incoming = if (to == 0) feedPanel else minePanel
        val outgoing = if (from == 0) feedPanel else minePanel
        val width = if (panelHost.width > 0) panelHost.width else resources.displayMetrics.widthPixels
        val dir = if (to > from) 1f else -1f
        // 位移控制在 52dp 以内：大屏上不会显得夸张，小屏上也有足够的空间感。
        val travel = min(width * 0.11f, dp(52).toFloat())

        panelHost.bringChildToFront(incoming)
        incoming.visibility = View.VISIBLE
        incoming.alpha = 0f
        incoming.translationX = dir * travel
        incoming.scaleX = 1f
        incoming.scaleY = 1f

        outgoing.visibility = View.VISIBLE
        outgoing.alpha = 1f
        outgoing.translationX = 0f
        outgoing.scaleX = 1f
        outgoing.scaleY = 1f

        // 动画一开始就交换点击/无障碍归属：新页在前景，负责接住空白区域的触摸；
        // 旧页即使还没完全淡出，也不再响应点击。
        incoming.isClickable = true
        outgoing.isClickable = false
        incoming.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        outgoing.importantForAccessibility =
            View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS

        val generation = ++tabAnimGeneration
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 340L
            // 起步轻快、尾段柔和收住；比线性或 FastOutSlowIn 更有「丝滑」的余韵。
            interpolator = PathInterpolator(0.22f, 1f, 0.36f, 1f)
            addUpdateListener { va ->
                val f = va.animatedValue as Float

                // 两页内容都很满，直接交叉淡化会糊成双重曝光。
                // 这里用「先退场、再进场」的 fade-through：旧页先干净地淡出，
                // 新页随后带着一点位移落位，中间只留极短的同色底。
                val out = (f / 0.38f).coerceIn(0f, 1f)
                outgoing.alpha = 1f - out
                outgoing.translationX = -dir * travel * 0.55f * out

                val inn = ((f - 0.34f) / 0.66f).coerceIn(0f, 1f)
                incoming.alpha = inn
                incoming.translationX = dir * travel * (1f - inn)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (generation != tabAnimGeneration) return
                    incoming.alpha = 1f
                    incoming.translationX = 0f
                    incoming.scaleX = 1f
                    incoming.scaleY = 1f

                    outgoing.alpha = 0f
                    outgoing.translationX = 0f
                    outgoing.scaleX = 1f
                    outgoing.scaleY = 1f

                    incoming.isClickable = true
                    outgoing.isClickable = false
                    incoming.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    outgoing.importantForAccessibility =
                        View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS

                    settledTab = to
                    tabAnimator = null
                }
            })
        }
        tabAnimator = animator
        animator.start()
    }

    /** FAB 跟着页面一起进退，避免切到「我的」时按钮突然消失。 */
    private fun animateFab(show: Boolean) {
        fabView.animate().cancel()
        if (show) {
            if (fabView.visibility != View.VISIBLE) {
                fabView.visibility = View.VISIBLE
                fabView.alpha = 0f
                fabView.scaleX = 0.84f
                fabView.scaleY = 0.84f
            }
            fabView.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setStartDelay(70L)
                .setDuration(250L)
                .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
                .start()
        } else {
            fabView.animate()
                .alpha(0f)
                .scaleX(0.84f)
                .scaleY(0.84f)
                .setDuration(170L)
                .setInterpolator(PathInterpolator(0.4f, 0f, 1f, 1f))
                .withEndAction {
                    // 用 INVISIBLE 而不是 GONE：GONE→VISIBLE 会让根布局重新测量，
                    // 正好卡在从「我的」切回「发现」的第一帧。
                    if (activeTab == 1) fabView.visibility = View.INVISIBLE
                }
                .start()
        }
    }

    // ------------------------------------------------------------ 公共：顶栏

    private fun topBar(title: String, buttons: List<View>): LinearLayout {
        val row = hrow().apply { setPadding(dp(20), dp(12), dp(14), dp(2)) }
        row.addView(tv(title, 30f, C.text, bold = true))
        row.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
        for (b in buttons) {
            row.addView(b, LinearLayout.LayoutParams(dp(42), dp(42)).also { it.leftMargin = dp(9) })
        }
        return row
    }

    // ------------------------------------------------------------ 发现页

    private fun buildFeed(): LinearLayout {
        val panel = vcol()
        val moreBtn = roundBtn(Ico.MORE) { }
        moreBtn.setOnClickListener {
            moreBtn.dropdownMenu(arrayOf("刷新列表", "我的技能与收藏", "设置")) { w ->
                when (w) {
                    0 -> loadFeed(reset = true)
                    1 -> switchTab(1)
                    2 -> startActivity(Intent(this, SettingsActivity::class.java))
                }
            }
        }
        panel.addView(
            topBar(
                "发现", listOf(
                    roundBtn(Ico.SEARCH, onClick = { startActivity(Intent(this, SearchActivity::class.java)) }),
                    noticeButton(),
                    moreBtn,
                )
            )
        )

        feedList = vcol().apply { setPadding(dp(18), dp(12), dp(18), dp(112)) }
        feedFooter = tv("", 12.5f, C.text3).apply {
            gravity = Gravity.CENTER
            layoutParams = lp(-1, -2).also { it.topMargin = dp(12); it.bottomMargin = dp(20) }
        }
        feedList.addView(feedFooter)
        feedScroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(feedList)
            setOnScrollChangeListener { _, _, y, _, _ ->
                pill.markContentDirty()
                fabView.fabGlass()?.markContentDirty()
                val child = getChildAt(0) ?: return@setOnScrollChangeListener
                if (y + height >= child.height - dp(320)) maybeMoreFeed()
            }
        }
        panel.addView(feedScroll, lp(-1, 0, 1f))
        return panel
    }

    /** 喇叭按钮 + 未读红点：公告列表真正加载出来后才写「已读」，红点随之消失 */
    private fun noticeButton(): View {
        val btn = roundBtn(Ico.NOTICE) { openNotice() }
        val dot = View(this).apply {
            background = roundBg(C.danger, 4.5f)
            visibility = View.GONE
        }
        noticeDot = dot
        val wrap = FrameLayout(this).apply {
            addView(btn, FrameLayout.LayoutParams(dp(42), dp(42)))
            addView(
                dot,
                FrameLayout.LayoutParams(dp(9), dp(9), Gravity.TOP or Gravity.END).also {
                    it.topMargin = dp(3)
                    it.rightMargin = dp(3)
                }
            )
        }
        refreshNoticeDot()
        return wrap
    }

    private fun openNotice() {
        NoticeSheet.show(
            this,
            { noticeDot?.visibility = View.GONE },
            object : NoticeSheet.Picker {
                override fun pick(onPicked: (String?) -> Unit) {
                    noticePickCallback = onPicked
                    pickNoticeImage.launch("image/*")
                }
            }
        )
    }

    /** 和服务端最新公告 id 比一次；失败时保留原状态，不打扰用户 */
    private fun refreshNoticeDot() {
        val dot = noticeDot ?: return
        lifecycleScope.launch {
            try {
                val j = Api.get("/announcements", mapOf("page" to "1", "pageSize" to "1"))
                val newest = j.arr("items").objs().maxOfOrNull { it.optLong("id", 0L) } ?: 0L
                dot.visibility = if (newest > Session.lastSeenNoticeId()) View.VISIBLE else View.GONE
            } catch (e: Throwable) {
                // 静默
            }
        }
    }


    private fun loadFeed(reset: Boolean, silent: Boolean = false) {
        if (feedLoading) return
        if (reset) {
            if (!silent) {
                feedItems.clear()
                feedList.removeAllViews()
                feedList.addView(feedFooter)
            }
            feedPage = 1
        }
        if (feedPage > 1 && !feedHasMore) return
        val p = feedPage
        feedLoading = true
        if (!silent) setFeedFooter("加载中…")

        lifecycleScope.launch {
            try {
                val j = Api.get(
                    "/skills",
                    mapOf(
                        "sort" to "new", "page" to p.toString(), "pageSize" to "20"
                    )
                )
                val items = j.arr("items").objs().map { Skill.from(it) }
                feedHasMore = j.optBoolean("hasMore", false)
                val firstPage = p == 1
                // 静默刷新要等请求成功后再替换，旧列表在加载期间保持可见；
                // 网络失败时也不会把已有内容清空。
                if (silent && firstPage) {
                    feedItems.clear()
                    feedList.removeAllViews()
                }
                feedItems.addAll(items)
                for (s in items) addFeedCard(s)
                if (feedItems.isEmpty()) {
                    feedList.addView(emptyView(this@MainActivity, "还没有技能", "点右下角 + 发布第一个"))
                }
                // 页脚始终保持在列表末尾
                feedList.removeView(feedFooter)
                feedList.addView(feedFooter)
                if (firstPage && !silent && items.isNotEmpty()) feedList.staggerIn()
                setFeedFooter(if (feedHasMore) "上拉加载更多" else if (feedItems.isNotEmpty()) "— 没有更多了 —" else "")
                feedPage = p + 1
            } catch (e: Throwable) {
                if (!silent) {
                    onApiError(e)
                    setFeedFooter("加载失败，点此重试", true) { loadFeed(reset = false) }
                }
            } finally {
                feedLoading = false
            }
        }
    }

    private fun addFeedCard(s: Skill) {
        val card = SkillCardView(this)
        card.bind(s)
        card.isClickable = true
        card.setOnClickListener { openDetail(s.id) }
        feedList.addView(
            card,
            lp(-1, -2).also { it.bottomMargin = dp(11) }
        )
    }

    private fun maybeMoreFeed() {
        if (feedLoading || !feedHasMore) return
        loadFeed(reset = false)
    }

    private fun setFeedFooter(text: String, clickable: Boolean = false, onTap: (() -> Unit)? = null) {
        if (feedFooter.parent == null) feedList.addView(feedFooter)
        feedFooter.text = text
        feedFooter.visibility = if (text.isEmpty()) View.GONE else View.VISIBLE
        feedFooter.isClickable = clickable
        feedFooter.setOnClickListener(if (clickable && onTap != null) View.OnClickListener { onTap() } else null)
    }


    private fun openDetail(id: String) {
        if (!Session.loggedIn) {
            startActivity(Intent(this, LoginActivity::class.java).putExtra("redirectSkillId", id))
            return
        }
        startActivity(Intent(this, DetailActivity::class.java).putExtra("id", id))
    }

    // ------------------------------------------------------------ 我的页

    private fun buildMine(): LinearLayout {
        val panel = vcol()
        val gearBtn = roundBtn(Ico.GEAR, onClick = { startActivity(Intent(this, SettingsActivity::class.java)) })
        val gearIcon = gearBtn.getChildAt(0)
        gearBtn.pressable(scale = 0.88f, radiusDp = 21f, onRelease = { gearIcon.spinOnce(30f) })
        panel.addView(
            topBar(
                "我的", listOf(
                    gearBtn,
                    roundBtn(Ico.MORE, onClick = {
                        if (Session.isAdmin) {
                            startActivity(Intent(this, AdminActivity::class.java))
                        } else {
                            startActivity(Intent(this, SettingsActivity::class.java))
                        }
                    }),
                )
            )
        )

        mineProfile = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mineProfile.layoutParams = lp(-1, -2).also {
            it.leftMargin = dp(18); it.rightMargin = dp(18); it.topMargin = dp(10)
        }
        panel.addView(mineProfile)

        mineStats = hrow().apply {
            layoutParams = lp(-1, -2).also {
                it.leftMargin = dp(18); it.rightMargin = dp(18); it.topMargin = dp(11)
            }
        }
        panel.addView(mineStats)

        mineTabs = SegmentedTabs(this, arrayOf("我发布的", "我收藏的")).apply {
            layoutParams = lp(-1, dp(46)).also {
                it.leftMargin = dp(18); it.rightMargin = dp(18); it.topMargin = dp(14)
            }
            onSelect = { i ->
                mineTab = i
                loadMine(reset = true)
            }
        }
        panel.addView(mineTabs)

        mineList = vcol().apply { setPadding(dp(18), dp(10), dp(18), dp(112)) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(mineList)
            setOnScrollChangeListener { _, _, _, _, _ ->
                pill.markContentDirty()
                fabView.fabGlass()?.markContentDirty()
            }
        }
        panel.addView(sv, lp(-1, 0, 1f))
        return panel
    }

    private fun renderProfile() {
        mineProfile.removeAllViews()
        val me = Session.me
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 18)
            elevation = 0f
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        if (me == null) {
            card.addView(avatar("访", null, 46))
            val col = vcol().apply { setPadding(dp(12), 0, 0, 0) }
            col.addView(tv("未登录", 17f, C.text, bold = true))
            col.addView(tv("登录后可以看全文、下载 md", 12f, C.text3).also {
                it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(4) }
            })
            card.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
            val btn = tv("登录", 13f, C.white, bold = true).apply {
                gravity = Gravity.CENTER
                background = roundBg(C.primary, 16)
                setPadding(dp(18), dp(8), dp(18), dp(8))
                isClickable = true
                setOnClickListener { startActivity(Intent(this@MainActivity, LoginActivity::class.java)) }
                pressable(scale = 0.94f, ink = Ink.onDark, radiusDp = 16f)
            }
            card.addView(btn)
        } else {
            card.addView(avatar(me.nickname, me.avatarColor, 46, me.avatarUrl))
            val col = vcol().apply { setPadding(dp(12), 0, 0, 0) }
            val nameRow = hrow()
            nameRow.addView(tv(me.nickname, 17f, C.text, bold = true))
            // 昵称本身就叫「管理员」时不重复挂徽章
            if (me.isAdmin && !me.nickname.contains("管理员")) {
                nameRow.addView(
                    tv("管理员", 10.5f, C.okInk).apply {
                        setPadding(dp(8), dp(2), dp(8), dp(2))
                        background = roundBg(C.okSoft, 9)
                        layoutParams = lp(-2, -2).also { p -> p.leftMargin = dp(7) }
                    }
                )
            }
            col.addView(nameRow)
            col.addView(tv(me.email, 12f, C.text3).also {
                it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(4) }
            })
            card.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        }
        mineProfile.addView(card, lp(-1, -2))
    }

    private fun renderStats(pending: Int, reports: Int) {
        mineStats.removeAllViews()
        if (!Session.isAdmin) {
            mineStats.visibility = View.GONE
            return
        }
        mineStats.visibility = View.VISIBLE
        mineStats.addView(statCard("审核列表", pending, C.warn) {
            startActivity(Intent(this, AdminActivity::class.java).putExtra("tab", 0))
        }, lp(0, -2, 1f).also { it.rightMargin = dp(11) })
        mineStats.addView(statCard("举报列表", reports, C.danger) {
            startActivity(Intent(this, AdminActivity::class.java).putExtra("tab", 2))
        }, lp(0, -2, 1f))
    }

    private fun statCard(title: String, count: Int, dot: Int, onTap: () -> Unit): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(C.card, 18, 1, C.hairline)
            elevation = 0f
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            setOnClickListener { onTap() }
        }
        val col = vcol()
        col.addView(tv(title, 14.5f, C.text, bold = true))
        col.addView(tv("待处理", 11f, C.text3).also {
            it.layoutParams = lp(-2, -2).also { p -> p.topMargin = dp(3) }
        })
        card.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val countTv = tv(count.toString(), 12f, if (count == 0) C.text3 else C.white, bold = true).apply {
            gravity = Gravity.CENTER
            background = roundBg(if (count == 0) C.track else dot, 11)
            minWidth = dp(22)
            setPadding(dp(7), dp(4), dp(7), dp(4))
        }
        card.addView(countTv)
        val ink = when (dot) {
            C.warn -> Ink.warn
            C.danger -> Ink.danger
            else -> Ink.primary
        }
        card.pressable(scale = 0.97f, ink = ink, radiusDp = 18f, borderPress = true,
            onRelease = { if (count > 0) countTv.pulse() })
        return card
    }

    private fun loadMine(reset: Boolean) {
        renderProfile()
        if (!Session.loggedIn) {
            mineList.removeAllViews()
            mineStats.visibility = View.GONE
            mineTabs.visibility = View.GONE
            mineList.addView(emptyView(this, "登录后查看", "我发布的技能、收藏都在这里"))
            mineLoaded = true
            mineLoadedForToken = Session.token
            return
        }
        mineStats.visibility = if (Session.isAdmin) View.VISIBLE else View.GONE
        mineTabs.visibility = View.VISIBLE
        refreshAdminCounts()
        refreshMe()

        if (mineLoading) return
        if (reset) {
            mineItems.clear()
            mineList.removeAllViews()
            minePage = 1
            mineHasMore = true
        }
        if (minePage > 1 && !mineHasMore) return
        mineLoading = true
        lifecycleScope.launch {
            try {
                val path = if (mineTab == 0) "/users/me/skills" else "/users/me/favorites"
                val j = Api.get(path, mapOf("page" to minePage.toString(), "pageSize" to "20"))
                val items = j.arr("items").objs().map { Skill.from(it) }
                mineHasMore = j.optBoolean("hasMore", false)
                val firstPage = minePage == 1
                mineItems.addAll(items)
                for (s in items) {
                    val card = SkillCardView(this@MainActivity)
                    val sub = when {
                        s.status == "pending" -> "提交于 " + Time.rel(s.createdAt)
                        s.status == "rejected" -> "未通过审核"
                        s.status == "taken_down" -> "已下架"
                        else -> s.useCount.toString() + " 次使用"
                    }
                    card.bind(s, showStatus = mineTab == 0, subLine = sub)
                    card.isClickable = true
                    card.setOnClickListener {
                        startActivity(Intent(this@MainActivity, DetailActivity::class.java).putExtra("id", s.id))
                    }
                    mineList.addView(card, lp(-1, -2).also { it.bottomMargin = dp(11) })
                }
                if (mineItems.isEmpty()) {
                    mineList.addView(
                        emptyView(
                            this@MainActivity,
                            if (mineTab == 0) "还没发布过技能" else "还没有收藏",
                            ""
                        )
                    )
                }
                if (firstPage && items.isNotEmpty()) mineList.staggerIn()
                minePage++
                mineLoaded = true
                mineLoadedForToken = Session.token
            } catch (e: Throwable) {
                onApiError(e)
            } finally {
                mineLoading = false
            }
        }
    }

    private fun refreshMe() {
        lifecycleScope.launch {
            try {
                val me = com.skillhub.app.net.Me.from(Api.get("/users/me"))
                Session.saveMe(me)
                renderProfile()
                mineStats.visibility = if (me.isAdmin) View.VISIBLE else View.GONE
            } catch (_: Throwable) {
            }
        }
    }

    private fun refreshAdminCounts() {
        if (!Session.isAdmin) return
        lifecycleScope.launch {
            var pending = 0
            var reports = 0
            try {
                pending = Api.get("/admin/skills/pending", mapOf("pageSize" to "1")).i("total")
            } catch (_: Throwable) {
            }
            try {
                reports = Api.get("/admin/reports", mapOf("pageSize" to "1")).i("total")
            } catch (_: Throwable) {
            }
            renderStats(pending, reports)
        }
    }
}