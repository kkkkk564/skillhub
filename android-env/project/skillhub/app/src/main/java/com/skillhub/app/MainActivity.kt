package com.skillhub.app

import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.skillhub.app.net.Api
import com.skillhub.app.net.Skill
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
import com.skillhub.app.ui.SkillCardView
import com.skillhub.app.ui.avatar
import com.skillhub.app.ui.dp
import com.skillhub.app.ui.emptyView
import com.skillhub.app.ui.fab
import com.skillhub.app.ui.hrow
import com.skillhub.app.ui.lp
import com.skillhub.app.ui.roundBg
import com.skillhub.app.ui.roundBtn
import com.skillhub.app.ui.tv
import com.skillhub.app.ui.vcol
import com.skillhub.app.util.Time
import kotlinx.coroutines.launch
import com.skillhub.app.ui.Dlg
import com.skillhub.app.ui.dropdownMenu

class MainActivity : BaseActivity() {

    private lateinit var feedPanel: LinearLayout
    private lateinit var minePanel: LinearLayout
    private lateinit var pill: NavPill
    private lateinit var fabView: View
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
    private lateinit var mineTabs: LinearLayout
    private var mineTab = 0
    private val mineItems = ArrayList<Skill>()
    private var minePage = 1
    private var mineHasMore = false
    private var mineLoading = false

    private var activeTab = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this).apply { setBackgroundColor(C.bg) }

        feedPanel = buildFeed()
        minePanel = buildMine()
        minePanel.visibility = View.GONE
        root.addView(feedPanel, FrameLayout.LayoutParams(-1, -1))
        root.addView(minePanel, FrameLayout.LayoutParams(-1, -1))

        pill = NavPill(this)
        pill.onSelect = { switchTab(it) }
        root.addView(pill)

        fabView = fab {
            requireLogin {
                startActivity(Intent(this, PublishActivity::class.java))
            }
        }
        root.addView(fabView)

        root.addView(loading, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        loadFeed(reset = true)
    }

    override fun onResume() {
        super.onResume()
        val dirty = Session.consumeDirty()
        if (activeTab == 1) loadMine(reset = true)
        else if (dirty) {
            loadFeed(reset = true)
        }
    }

    private fun switchTab(i: Int) {
        activeTab = i
        feedPanel.visibility = if (i == 0) View.VISIBLE else View.GONE
        minePanel.visibility = if (i == 1) View.VISIBLE else View.GONE
        fabView.visibility = if (i == 0) View.VISIBLE else View.GONE
        if (i == 1) loadMine(reset = true)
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
                    1 -> { switchTab(1); pill.setActive(1) }
                    2 -> startActivity(Intent(this, SettingsActivity::class.java))
                }
            }
        }
        panel.addView(
            topBar(
                "发现", listOf(
                    roundBtn(Ico.SEARCH, onClick = { startActivity(Intent(this, SearchActivity::class.java)) }),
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
                val child = getChildAt(0) ?: return@setOnScrollChangeListener
                if (y + height >= child.height - dp(320)) maybeMoreFeed()
            }
        }
        panel.addView(feedScroll, lp(-1, 0, 1f))
        return panel
    }


    private fun loadFeed(reset: Boolean) {
        if (feedLoading) return
        if (reset) {
            feedItems.clear()
            feedList.removeAllViews()
            feedList.addView(feedFooter)
            feedPage = 1
        }
        if (feedPage > 1 && !feedHasMore) return
        feedLoading = true
        setFeedFooter("加载中…")

        lifecycleScope.launch {
            try {
                val j = Api.get(
                    "/skills",
                    mapOf(
                        "sort" to "new", "page" to feedPage.toString(), "pageSize" to "20"
                    )
                )
                val items = j.arr("items").objs().map { Skill.from(it) }
                feedHasMore = j.optBoolean("hasMore", false)
                feedItems.addAll(items)
                for (s in items) addFeedCard(s)
                if (feedItems.isEmpty()) {
                    feedList.addView(emptyView(this@MainActivity, "还没有技能", "点右下角 + 发布第一个"))
                }
                // 页脚始终保持在列表末尾
                feedList.removeView(feedFooter)
                feedList.addView(feedFooter)
                setFeedFooter(if (feedHasMore) "上拉加载更多" else if (feedItems.isNotEmpty()) "— 没有更多了 —" else "")
                feedPage++
            } catch (e: Throwable) {
                onApiError(e)
                setFeedFooter("加载失败，点此重试", true) { loadFeed(reset = false) }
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
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        startActivity(Intent(this, DetailActivity::class.java).putExtra("id", id))
    }

    // ------------------------------------------------------------ 我的页

    private fun buildMine(): LinearLayout {
        val panel = vcol()
        panel.addView(
            topBar(
                "我的", listOf(
                    roundBtn(Ico.GEAR, onClick = { startActivity(Intent(this, SettingsActivity::class.java)) }),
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

        mineTabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(C.track, 14)
            setPadding(dp(4), dp(4), dp(4), dp(4))
            layoutParams = lp(-1, dp(46)).also {
                it.leftMargin = dp(18); it.rightMargin = dp(18); it.topMargin = dp(14)
            }
        }
        panel.addView(mineTabs)
        renderTabs()

        mineList = vcol().apply { setPadding(dp(18), dp(10), dp(18), dp(112)) }
        val sv = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            addView(mineList)
        }
        panel.addView(sv, lp(-1, 0, 1f))
        return panel
    }

    private fun renderTabs() {
        mineTabs.removeAllViews()
        val labels = arrayOf("我发布的", "我收藏的")
        for (i in labels.indices) {
            val active = i == mineTab
            val t = tv(labels[i], 14f, if (active) C.text else C.text2, bold = active)
            t.gravity = Gravity.CENTER
            if (active) {
                t.background = roundBg(C.card, 11)
                t.elevation = 0f
            }
            t.isClickable = true
            t.setOnClickListener {
                if (mineTab != i) {
                    mineTab = i
                    renderTabs()
                    loadMine(reset = true)
                }
            }
            mineTabs.addView(t, LinearLayout.LayoutParams(0, -1, 1f))
        }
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
            }
            card.addView(btn)
        } else {
            card.addView(avatar(me.nickname, me.avatarColor, 46))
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
            background = roundBg(C.card, 18)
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
        card.addView(tv(count.toString(), 12f, if (count == 0) C.text3 else C.white, bold = true).apply {
            gravity = Gravity.CENTER
            background = roundBg(if (count == 0) C.track else dot, 11)
            minWidth = dp(22)
            setPadding(dp(7), dp(4), dp(7), dp(4))
        })
        return card
    }

    private fun loadMine(reset: Boolean) {
        renderProfile()
        if (!Session.loggedIn) {
            mineList.removeAllViews()
            mineStats.visibility = View.GONE
            mineTabs.visibility = View.GONE
            mineList.addView(emptyView(this, "登录后查看", "我发布的技能、收藏都在这里"))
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
                minePage++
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