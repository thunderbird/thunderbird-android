package com.fsck.k9.view

import android.graphics.Color
import android.widget.ImageView
import androidx.core.view.children
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.fsck.k9.ui.resolveColorAttribute
import com.google.android.material.R as MaterialR
import com.google.android.material.loadingindicator.LoadingIndicator

/**
 * Displays Material's loading indicator instead of the circular arrow of [SwipeRefreshLayout].
 *
 * [SwipeRefreshLayout] has no API to change its indicator, but the indicator is displayed by an [ImageView].
 */
fun SwipeRefreshLayout.useLoadingIndicator() {
    val indicatorView = children.filterIsInstance<ImageView>().firstOrNull() ?: return
    val theme = context.theme

    val loadingIndicator = LoadingIndicator(context).apply {
        setContainerColor(Color.TRANSPARENT)
        setIndicatorColor(theme.resolveColorAttribute(MaterialR.attr.colorOnPrimaryContainer))
    }

    setProgressBackgroundColorSchemeColor(theme.resolveColorAttribute(MaterialR.attr.colorPrimaryContainer))
    indicatorView.setImageDrawable(loadingIndicator.drawable)
}
