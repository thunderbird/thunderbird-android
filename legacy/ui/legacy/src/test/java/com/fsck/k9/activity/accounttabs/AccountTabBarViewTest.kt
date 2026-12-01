package com.fsck.k9.activity.accounttabs

import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isGreaterThanOrEqualTo
import assertk.assertions.isSameInstanceAs
import assertk.assertions.isTrue
import com.fsck.k9.K9RobolectricTest
import com.fsck.k9.ui.R
import org.junit.Before
import org.junit.Test
import org.robolectric.Robolectric

class AccountTabBarViewTest : K9RobolectricTest() {

    private lateinit var view: AccountTabBarView

    @Before
    fun setUp() {
        val activity = Robolectric.buildActivity(AppCompatActivity::class.java).get()
        activity.setTheme(R.style.Theme_Legacy_Test)
        view = AccountTabBarView(activity)
    }

    @Test
    fun `renders visible tabs with 48dp touch targets, unread badges, and dispatches clicks`() {
        val clickedTabs = mutableListOf<AccountTabId>()
        var addAccountClicks = 0
        view.setListeners(
            onTabClick = { clickedTabs.add(it) },
            onAddAccountClick = { addAccountClicks++ },
        )

        val state = AccountTabBarUiState(
            isVisible = true,
            tabs = listOf(
                AccountTabItem(
                    id = AccountTabId.UnifiedInbox,
                    label = "全部",
                    contentDescription = "统一收件箱",
                    accentColor = null,
                    unreadCount = 120,
                    isSelected = true,
                ),
                AccountTabItem(
                    id = AccountTabId.Account("qq-uuid"),
                    label = "QQ",
                    contentDescription = "1234567890@qq.com",
                    accentColor = 0xFF1E88E5.toInt(),
                    unreadCount = 5,
                    isSelected = false,
                ),
                AccountTabItem(
                    id = AccountTabId.Account("gmail-uuid"),
                    label = "Gmail",
                    contentDescription = "alice@gmail.com",
                    accentColor = 0xFFE53935.toInt(),
                    unreadCount = 0,
                    isSelected = false,
                ),
            ),
            showAddAccountAction = true,
        )

        view.render(state)

        assertThat(view.visibility).isEqualTo(View.VISIBLE)

        val tabsContainer = (view.getChildAt(0) as HorizontalScrollView).getChildAt(0) as LinearLayout
        assertThat(tabsContainer.childCount).isEqualTo(4)

        val unifiedWrapper = tabsContainer.getChildAt(0) as FrameLayout
        val qqWrapper = tabsContainer.getChildAt(1) as FrameLayout
        val gmailWrapper = tabsContainer.getChildAt(2) as FrameLayout
        val addWrapper = tabsContainer.getChildAt(3) as FrameLayout

        assertThat(unifiedWrapper.minimumHeight).isGreaterThanOrEqualTo(48)
        assertThat(addWrapper.minimumWidth).isGreaterThanOrEqualTo(48)
        assertThat(addWrapper.minimumHeight).isGreaterThanOrEqualTo(48)

        assertThat(unifiedWrapper.isSelected).isTrue()
        assertThat(unifiedWrapper.contentDescription.toString()).isEqualTo("统一收件箱, 99+ unread")
        assertThat(qqWrapper.isSelected).isFalse()
        assertThat(qqWrapper.contentDescription.toString()).isEqualTo("1234567890@qq.com, 5 unread")
        assertThat(gmailWrapper.isSelected).isFalse()
        assertThat(gmailWrapper.contentDescription.toString()).isEqualTo("alice@gmail.com")

        val unifiedPill = unifiedWrapper.getChildAt(0) as LinearLayout
        val qqPill = qqWrapper.getChildAt(0) as LinearLayout
        val gmailPill = gmailWrapper.getChildAt(0) as LinearLayout

        assertThat((unifiedPill.getChildAt(1) as TextView).text.toString()).isEqualTo("全部")
        assertThat((unifiedPill.getChildAt(2) as TextView).visibility).isEqualTo(View.VISIBLE)
        assertThat((unifiedPill.getChildAt(2) as TextView).text.toString()).isEqualTo("99+")

        assertThat((qqPill.getChildAt(1) as TextView).text.toString()).isEqualTo("QQ")
        assertThat((qqPill.getChildAt(2) as TextView).visibility).isEqualTo(View.VISIBLE)
        assertThat((qqPill.getChildAt(2) as TextView).text.toString()).isEqualTo("5")

        assertThat((gmailPill.getChildAt(1) as TextView).text.toString()).isEqualTo("Gmail")
        assertThat((gmailPill.getChildAt(2) as TextView).visibility).isEqualTo(View.GONE)

        qqWrapper.performClick()
        unifiedWrapper.performClick()
        addWrapper.performClick()

        assertThat(clickedTabs).containsExactly(
            AccountTabId.Account("qq-uuid"),
            AccountTabId.UnifiedInbox,
        )
        assertThat(addAccountClicks).isEqualTo(1)

        // Updating selection & unread badges reuses existing views in-place without recreating hierarchy
        val updatedState = state.copy(
            tabs = listOf(
                state.tabs[0].copy(isSelected = false, unreadCount = 9),
                state.tabs[1].copy(isSelected = true, unreadCount = 0),
                state.tabs[2].copy(isSelected = false, unreadCount = 9),
            ),
        )
        view.render(updatedState)

        assertThat(tabsContainer.getChildAt(1)).isSameInstanceAs(qqWrapper)
        assertThat(qqWrapper.isSelected).isTrue()
        assertThat((qqPill.getChildAt(2) as TextView).visibility).isEqualTo(View.GONE)
        assertThat((gmailPill.getChildAt(2) as TextView).visibility).isEqualTo(View.VISIBLE)
        assertThat((gmailPill.getChildAt(2) as TextView).text.toString()).isEqualTo("9")
    }

    @Test
    fun `hides view when state is not visible`() {
        view.render(
            AccountTabBarUiState(
                isVisible = false,
                tabs = emptyList(),
                showAddAccountAction = false,
            ),
        )

        assertThat(view.visibility).isEqualTo(View.GONE)
    }
}
