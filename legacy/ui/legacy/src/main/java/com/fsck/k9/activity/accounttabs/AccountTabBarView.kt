package com.fsck.k9.activity.accounttabs

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.R as AppCompatR
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import app.k9mail.core.ui.legacy.designsystem.atom.icon.Icons
import com.fsck.k9.ui.R
import com.google.android.material.R as MaterialR
import com.google.android.material.color.MaterialColors

/**
 * Horizontal top account tab bar providing 1-tap switching between Unified Inbox and
 * individual accounts directly from the main message list screen.
 */
class AccountTabBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    private val scrollView: HorizontalScrollView
    private val tabsContainer: LinearLayout
    private val bottomDivider: View

    private var lastRenderedState: AccountTabBarUiState? = null
    private var lastSelectedTabId: AccountTabId? = null
    private var renderedTabIds: List<AccountTabId> = emptyList()
    private var renderedShowAddAction: Boolean = false
    private val chipHolders = LinkedHashMap<AccountTabId, TabChipHolder>()

    private var onTabClickListener: ((AccountTabId) -> Unit)? = null
    private var onAddAccountClickListener: (() -> Unit)? = null

    init {
        orientation = VERTICAL
        setBackgroundColor(resolveAttrColor(MaterialR.attr.colorSurfaceContainer, Color.TRANSPARENT))

        scrollView = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = false
            overScrollMode = OVER_SCROLL_IF_CONTENT_SCROLLS
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        tabsContainer = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipToPadding = false
            setPaddingRelative(dp(12), 0, dp(12), dp(2))
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
            )
        }
        scrollView.addView(tabsContainer)
        addView(scrollView)

        val dividerColor = ColorUtils.setAlphaComponent(
            resolveAttrColor(MaterialR.attr.colorOutlineVariant, Color.GRAY),
            DIVIDER_ALPHA,
        )
        bottomDivider = View(context).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1))
        }
        addView(bottomDivider)
    }

    internal fun setListeners(
        onTabClick: (AccountTabId) -> Unit,
        onAddAccountClick: () -> Unit,
    ) {
        onTabClickListener = onTabClick
        onAddAccountClickListener = onAddAccountClick
    }

    internal fun render(state: AccountTabBarUiState) {
        if (state == lastRenderedState) return

        val previousSelectedId = lastSelectedTabId
        lastRenderedState = state

        isVisible = state.isVisible
        if (!state.isVisible) {
            lastSelectedTabId = null
            return
        }

        val currentSelectedId = state.tabs.firstOrNull { it.isSelected }?.id
        lastSelectedTabId = currentSelectedId

        val palette = resolvePalette()
        val newTabIds = state.tabs.map { it.id }
        val structureUnchanged = newTabIds == renderedTabIds &&
            state.showAddAccountAction == renderedShowAddAction &&
            chipHolders.size == state.tabs.size

        var selectedTabView: View? = null
        if (structureUnchanged) {
            for (item in state.tabs) {
                val holder = chipHolders[item.id] ?: continue
                bindTabChipHolder(holder, item, palette)
                if (item.isSelected) {
                    selectedTabView = holder.touchWrapper
                }
            }
        } else {
            tabsContainer.removeAllViews()
            chipHolders.clear()
            renderedTabIds = newTabIds
            renderedShowAddAction = state.showAddAccountAction

            state.tabs.forEachIndexed { index, item ->
                val isLastTab = index == state.tabs.lastIndex && !state.showAddAccountAction
                val holder = createTabChipHolder(item, hasTrailingMargin = !isLastTab)
                bindTabChipHolder(holder, item, palette)
                chipHolders[item.id] = holder
                tabsContainer.addView(holder.touchWrapper)
                if (item.isSelected) {
                    selectedTabView = holder.touchWrapper
                }
            }

            if (state.showAddAccountAction) {
                tabsContainer.addView(createAddAccountChipView(palette))
            }
        }

        if (selectedTabView != null && currentSelectedId != previousSelectedId) {
            val targetView = selectedTabView
            scrollView.post {
                scrollTabIntoView(targetView)
            }
        }
    }

    private fun createTabChipHolder(
        item: AccountTabItem,
        hasTrailingMargin: Boolean,
    ): TabChipHolder {
        val touchWrapper = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            minimumHeight = dp(MIN_TOUCH_TARGET_DP)
            setPaddingRelative(0, dp(6), 0, dp(6))
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                if (hasTrailingMargin) {
                    marginEnd = dp(8)
                }
            }
            setOnClickListener {
                onTabClickListener?.invoke(item.id)
            }
        }

        val pill = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isDuplicateParentStateEnabled = true
            minimumHeight = dp(34)
            setPaddingRelative(dp(12), dp(6), dp(12), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            )
        }
        touchWrapper.addView(pill)

        val leadingIcon: ImageView?
        val leadingDot: View?
        val dotDrawable: GradientDrawable?
        if (item.id == AccountTabId.UnifiedInbox) {
            leadingIcon = ImageView(context).apply {
                setImageDrawable(AppCompatResources.getDrawable(context, Icons.Outlined.Inbox))
                layoutParams = LayoutParams(dp(15), dp(15)).apply {
                    marginEnd = dp(6)
                }
            }
            pill.addView(leadingIcon)
            leadingDot = null
            dotDrawable = null
        } else {
            dotDrawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
            }
            leadingDot = View(context).apply {
                background = dotDrawable
                layoutParams = LayoutParams(dp(8), dp(8)).apply {
                    marginEnd = dp(6)
                }
            }
            pill.addView(leadingDot)
            leadingIcon = null
        }

        val labelView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(136)
            includeFontPadding = false
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
        }
        pill.addView(labelView)

        val badgeDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpFloat(CAPSULE_RADIUS_DP)
        }
        val badgeView = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            includeFontPadding = false
            minWidth = dp(18)
            minimumHeight = dp(18)
            setPaddingRelative(dp(6), dp(2), dp(6), dp(2))
            background = badgeDrawable
            isVisible = false
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(6)
            }
        }
        pill.addView(badgeView)

        val pillFillDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpFloat(CAPSULE_RADIUS_DP)
        }
        val pillMaskDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpFloat(CAPSULE_RADIUS_DP)
            setColor(Color.WHITE)
        }
        val rippleDrawable = RippleDrawable(
            ColorStateList.valueOf(Color.TRANSPARENT),
            pillFillDrawable,
            pillMaskDrawable,
        )
        pill.background = rippleDrawable

        return TabChipHolder(
            touchWrapper = touchWrapper,
            pillFillDrawable = pillFillDrawable,
            rippleDrawable = rippleDrawable,
            leadingIcon = leadingIcon,
            dotDrawable = dotDrawable,
            labelView = labelView,
            badgeView = badgeView,
            badgeDrawable = badgeDrawable,
        )
    }

    private fun bindTabChipHolder(
        holder: TabChipHolder,
        item: AccountTabItem,
        palette: TabBarPalette,
    ) {
        val badgeText = AccountTabBarStateBuilder.formatUnreadBadge(item.unreadCount)
        holder.touchWrapper.isSelected = item.isSelected
        holder.touchWrapper.contentDescription = if (badgeText != null) {
            context.getString(R.string.account_tab_unread_content_description, item.contentDescription, badgeText)
        } else {
            item.contentDescription
        }

        holder.rippleDrawable.setColor(ColorStateList.valueOf(palette.rippleColor))
        holder.pillFillDrawable.setColor(
            if (item.isSelected) palette.selectedContainer else palette.unselectedContainer,
        )
        if (item.isSelected) {
            holder.pillFillDrawable.setStroke(0, Color.TRANSPARENT)
        } else {
            holder.pillFillDrawable.setStroke(dp(1).coerceAtLeast(1), palette.outlineColor)
        }

        holder.leadingIcon?.imageTintList = ColorStateList.valueOf(
            if (item.isSelected) palette.onSelectedContainer else palette.onUnselectedContainer,
        )
        holder.dotDrawable?.apply {
            setColor(item.accentColor ?: palette.primary)
            if (item.isSelected) {
                setStroke(
                    dpFloat(1.5f).toInt().coerceAtLeast(1),
                    ColorUtils.setAlphaComponent(palette.onSelectedContainer, SELECTED_DOT_RING_ALPHA),
                )
            } else {
                setStroke(0, Color.TRANSPARENT)
            }
        }

        holder.labelView.text = item.label
        holder.labelView.setTextColor(
            if (item.isSelected) palette.onSelectedContainer else palette.onUnselectedContainer,
        )
        holder.labelView.typeface = if (item.isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT

        if (badgeText != null) {
            holder.badgeView.isVisible = true
            holder.badgeView.text = badgeText
            holder.badgeView.setTextColor(
                if (item.isSelected) palette.selectedBadgeText else palette.unselectedBadgeText,
            )
            holder.badgeDrawable.setColor(
                if (item.isSelected) palette.selectedBadgeBg else palette.unselectedBadgeBg,
            )
        } else {
            holder.badgeView.isVisible = false
        }
    }

    private fun createAddAccountChipView(palette: TabBarPalette): View {
        val touchWrapper = FrameLayout(context).apply {
            isClickable = true
            isFocusable = true
            minimumWidth = dp(MIN_TOUCH_TARGET_DP)
            minimumHeight = dp(MIN_TOUCH_TARGET_DP)
            contentDescription = context.getString(R.string.add_account_action)
            setPaddingRelative(dp(4), dp(6), dp(4), dp(6))
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
            setOnClickListener {
                onAddAccountClickListener?.invoke()
            }
        }

        val button = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER
            isDuplicateParentStateEnabled = true
            background = createPillBackground(
                fillColor = palette.unselectedContainer,
                strokeColor = palette.outlineColor,
                rippleColor = palette.rippleColor,
                cornerRadiusPx = dpFloat(CAPSULE_RADIUS_DP),
            )
            layoutParams = FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER)
        }

        val iconView = ImageView(context).apply {
            setImageDrawable(AppCompatResources.getDrawable(context, Icons.Outlined.Add))
            imageTintList = ColorStateList.valueOf(palette.onUnselectedContainer)
            layoutParams = LayoutParams(dp(18), dp(18))
        }
        button.addView(iconView)
        touchWrapper.addView(button)
        return touchWrapper
    }

    private fun createPillBackground(
        fillColor: Int,
        strokeColor: Int?,
        rippleColor: Int,
        cornerRadiusPx: Float,
    ): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(fillColor)
            if (strokeColor != null) {
                setStroke(dp(1).coerceAtLeast(1), strokeColor)
            }
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = cornerRadiusPx
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    private fun scrollTabIntoView(tabView: View) {
        val scrollWidth = scrollView.width
        if (scrollWidth <= 0) return

        val tabCenter = tabView.left + (tabView.width / 2)
        val targetScrollX = (tabCenter - (scrollWidth / 2)).coerceAtLeast(0)
        scrollView.smoothScrollTo(targetScrollX, 0)
    }

    private fun resolvePalette(): TabBarPalette {
        val primary = resolveAttrColor(AppCompatR.attr.colorPrimary, Color.BLUE)
        val onPrimary = resolveAttrColor(MaterialR.attr.colorOnPrimary, Color.WHITE)
        val onSurface = resolveAttrColor(MaterialR.attr.colorOnSurface, Color.BLACK)
        val outlineVariant = resolveAttrColor(MaterialR.attr.colorOutlineVariant, Color.GRAY)

        val selectedContainer = resolveAttrColor(MaterialR.attr.colorSecondaryContainer, primary)
        val onSelectedContainer = resolveAttrColor(MaterialR.attr.colorOnSecondaryContainer, onSurface)

        return TabBarPalette(
            primary = primary,
            selectedContainer = selectedContainer,
            onSelectedContainer = onSelectedContainer,
            unselectedContainer = resolveAttrColor(MaterialR.attr.colorSurfaceContainerHigh, Color.TRANSPARENT),
            onUnselectedContainer = resolveAttrColor(MaterialR.attr.colorOnSurfaceVariant, onSurface),
            outlineColor = ColorUtils.setAlphaComponent(outlineVariant, STROKE_ALPHA),
            selectedBadgeBg = ColorUtils.setAlphaComponent(onSelectedContainer, SELECTED_BADGE_BG_ALPHA),
            selectedBadgeText = selectedContainer,
            unselectedBadgeBg = resolveAttrColor(MaterialR.attr.colorSurfaceContainerHighest, outlineVariant),
            unselectedBadgeText = resolveAttrColor(MaterialR.attr.colorOnSurfaceVariant, onSurface),
            rippleColor = ColorUtils.setAlphaComponent(onSurface, RIPPLE_ALPHA),
        )
    }

    private fun resolveAttrColor(attrRes: Int, fallback: Int): Int {
        return MaterialColors.getColor(this, attrRes, fallback)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics,
        ).toInt()
    }

    private fun dpFloat(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics,
        )
    }

    private data class TabChipHolder(
        val touchWrapper: FrameLayout,
        val pillFillDrawable: GradientDrawable,
        val rippleDrawable: RippleDrawable,
        val leadingIcon: ImageView?,
        val dotDrawable: GradientDrawable?,
        val labelView: TextView,
        val badgeView: TextView,
        val badgeDrawable: GradientDrawable,
    )

    private data class TabBarPalette(
        val primary: Int,
        val selectedContainer: Int,
        val onSelectedContainer: Int,
        val unselectedContainer: Int,
        val onUnselectedContainer: Int,
        val outlineColor: Int,
        val selectedBadgeBg: Int,
        val selectedBadgeText: Int,
        val unselectedBadgeBg: Int,
        val unselectedBadgeText: Int,
        val rippleColor: Int,
    )

    companion object {
        private const val MIN_TOUCH_TARGET_DP = 48
        private const val CAPSULE_RADIUS_DP = 999f
        private const val DIVIDER_ALPHA = 128
        private const val STROKE_ALPHA = 150
        private const val RIPPLE_ALPHA = 38
        private const val SELECTED_DOT_RING_ALPHA = 190
        private const val SELECTED_BADGE_BG_ALPHA = 225
    }
}
