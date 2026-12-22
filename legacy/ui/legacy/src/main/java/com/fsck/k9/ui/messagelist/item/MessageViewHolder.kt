package com.fsck.k9.ui.messagelist.item

import android.content.res.ColorStateList
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.ColorInt
import androidx.annotation.DimenRes
import androidx.constraintlayout.widget.Guideline
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.isVisible
import app.k9mail.core.ui.legacy.designsystem.atom.icon.Icons
import com.fsck.k9.FontSizes
import com.fsck.k9.contacts.ContactPictureLoader
import com.fsck.k9.helper.Utility
import com.fsck.k9.mail.Address
import com.fsck.k9.ui.R
import com.fsck.k9.ui.messagelist.MessageListAppearance
import com.fsck.k9.ui.messagelist.MessageListItem
import com.fsck.k9.ui.messagelist.MessageListItemKey
import com.fsck.k9.ui.messagelist.MessageListItemPosition
import com.google.android.material.textview.MaterialTextView
import java.util.Locale
import kotlin.math.max
import net.thunderbird.core.preference.display.visualSettings.message.list.UiDensity
import net.thunderbird.feature.mail.message.list.R as MessageListR

@Suppress("TooManyFunctions")
class MessageViewHolder(
    view: View,
    private val appearance: () -> MessageListAppearance,
    private val theme: Resources.Theme,
    private val res: Resources,
    private val contactsPictureLoader: ContactPictureLoader,
    private val colors: MessageViewHolderColors,
) : MessageListViewHolder(view) {

    var itemKey: MessageListItemKey? = null

    /**
     * The corner radii of the card in the format used by [GradientDrawable.setCornerRadii].
     */
    var cornerRadii: FloatArray = FloatArray(CORNER_VALUES)
        private set

    val selectedView: View = view.findViewById(R.id.selected)
    val contactPictureView: ImageView = view.findViewById(R.id.contact_picture)
    val contactPictureClickArea: View = view.findViewById(R.id.contact_picture_click_area)
    val subjectView: MaterialTextView = view.findViewById(R.id.subject)
    val previewView: MaterialTextView = view.findViewById(R.id.preview)
    val previewTextView: MaterialTextView = view.findViewById(R.id.preview_text)
    val dateView: MaterialTextView = view.findViewById(R.id.date)
    val chipView: ImageView = view.findViewById(R.id.account_color_chip)
    val threadCountView: MaterialTextView = view.findViewById(R.id.thread_count)
    val starView: ImageView = view.findViewById(R.id.star)
    val starClickAreaView: View = view.findViewById(R.id.star_click_area)
    val attachmentView: ImageView = view.findViewById(R.id.attachment)
    val statusView: ImageView = view.findViewById(R.id.status)

    private val readTypeface: Typeface = subjectView.typeface ?: Typeface.DEFAULT
    private val unreadTypeface: Typeface = createUnreadTypeface(readTypeface)

    @Suppress("LongMethod", "CyclomaticComplexMethod")
    fun bind(
        messageListItem: MessageListItem,
        isActive: Boolean,
        isSelected: Boolean,
        position: MessageListItemPosition,
    ) {
        val appearance = appearance()
        if (appearance.showContactPicture) {
            contactPictureClickArea.isSelected = isSelected
            if (isSelected) {
                contactPictureView.isVisible = false
                selectedView.isVisible = true
            } else {
                selectedView.isVisible = false
                contactPictureView.isVisible = true
            }
            contactPictureClickArea.contentDescription = if (isSelected) {
                res.getString(MessageListR.string.swipe_action_deselect)
            } else {
                res.getString(MessageListR.string.swipe_action_select)
            }
        }

        itemKey = messageListItem.key

        with(messageListItem) {
            val foregroundColor = selectForegroundColor(isSelected, isRead, isActive)
            val typeface = if (isRead) readTypeface else unreadTypeface
            val secondaryColor = selectPreviewTextColor(isSelected, isRead, isActive)
            val displayThreadCount = if (appearance.showingThreadedList) threadCount else 0
            val subject = buildSubject(
                subject = subject,
                noSubjectText = res.getString(R.string.general_no_subject),
                threadCount = displayThreadCount,
            )

            if (appearance.showAccountIndicator) {
                val accountIndicatorDrawable = chipView.drawable.mutate()
                DrawableCompat.setTint(accountIndicatorDrawable, account.profile.color)
                chipView.setImageDrawable(accountIndicatorDrawable)
            }

            if (appearance.stars) {
                starView.isSelected = isStarred
                if (isStarred) {
                    starView.clearColorFilter()
                } else {
                    starView.setColorFilter(secondaryColor)
                }
                starClickAreaView.contentDescription = if (isStarred) {
                    res.getString(R.string.unflag_action)
                } else {
                    res.getString(R.string.flag_action)
                }
            }

            if (appearance.showContactPicture && contactPictureView.isVisible) {
                setContactPicture(contactPictureView, displayAddress)
            }
            cornerRadii = getCornerRadii(position, isHighlighted = isSelected || isActive)
            itemView.background = createCard(selectBackgroundColor(isSelected, isRead, isActive))
            itemView.foreground = createRipple()
            updateWithThreadCount(displayThreadCount)
            threadCountView.backgroundTintList = ColorStateList.valueOf(
                if (isRead) colors.threadCountBackground else colors.threadCountUnreadBackground,
            )

            val firstLineText = if (appearance.senderAboveSubject) displayName else subject
            subjectView.typeface = typeface
            subjectView.setTextColor(foregroundColor)
            subjectView.text = firstLineText
            subjectView.contentDescription = if (isRead) {
                null
            } else {
                res.getString(R.string.message_list_content_description_unread_prefix, firstLineText)
            }

            previewView.typeface = typeface
            previewView.setTextColor(foregroundColor)
            previewView.text = if (appearance.senderAboveSubject) subject else displayName

            val preview = if (appearance.previewLines > 0) getPreview(isMessageEncrypted, previewText) else ""
            previewTextView.isVisible = preview.isNotEmpty()
            previewTextView.setTextColor(secondaryColor)
            previewTextView.text = preview

            dateView.typeface = typeface
            dateView.setTextColor(selectDateColor(isSelected, isRead, isActive))
            dateView.text = messageListItem.displayMessageDateTime
            attachmentView.isVisible = hasAttachments
            attachmentView.setColorFilter(secondaryColor)

            val statusHolder = buildStatusHolder(isForwarded, isAnswered)
            if (statusHolder != null) {
                statusView.setImageDrawable(statusHolder)
                statusView.setColorFilter(secondaryColor)
                statusView.isVisible = true
            } else {
                statusView.isVisible = false
            }
        }
    }

    private fun buildSubject(
        subject: String?,
        noSubjectText: String,
        threadCount: Int,
    ): String = if (subject.isNullOrEmpty()) {
        noSubjectText
    } else if (threadCount > 1) {
        // If this is a thread, strip the RE/FW from the subject.  "Be like Outlook."
        Utility.stripSubject(subject)
    } else {
        subject
    }

    private fun getPreview(isMessageEncrypted: Boolean, previewText: String): String {
        return if (isMessageEncrypted) {
            res.getString(R.string.preview_encrypted)
        } else {
            previewText
        }
    }

    private fun setContactPicture(contactPictureView: ImageView, displayAddress: Address?) {
        if (displayAddress != null) {
            contactsPictureLoader.setContactPicture(contactPictureView, displayAddress)
        } else {
            contactPictureView.setImageResource(Icons.Outlined.Check)
        }
    }

    private fun updateWithThreadCount(count: Int) {
        if (count > 1) {
            threadCountView.text = String.format(Locale.US, "%d", count)
            threadCountView.isVisible = true
        } else {
            threadCountView.isVisible = false
        }
    }

    private fun selectForegroundColor(selected: Boolean, read: Boolean, active: Boolean): Int {
        return when {
            selected -> colors.selected
            active -> colors.active
            read -> colors.read
            !read -> colors.unread
            else -> colors.regular
        }
    }

    private fun selectBackgroundColor(selected: Boolean, read: Boolean, active: Boolean): Int {
        val backGroundAsReadIndicator = appearance().backGroundAsReadIndicator
        return when {
            selected -> colors.selectedBackground
            active -> colors.activeBackground
            !read -> colors.unreadBackground
            backGroundAsReadIndicator -> colors.readBackground
            else -> colors.regularBackground
        }
    }

    /**
     * Messages are displayed as a stack of cards. The outer corners of the stack are rounded. Selected and active
     * messages stand out from the stack by being rounded on all sides.
     */
    private fun getCornerRadii(position: MessageListItemPosition, isHighlighted: Boolean): FloatArray {
        val outerRadius = res.getDimension(R.dimen.messageListCardOuterRadius)
        val innerRadius = res.getDimension(R.dimen.messageListCardInnerRadius)
        val topRadius = if (isHighlighted || position.isFirst) outerRadius else innerRadius
        val bottomRadius = if (isHighlighted || position.isLast) outerRadius else innerRadius

        return FloatArray(CORNER_VALUES) { index -> if (index < CORNER_VALUES / 2) topRadius else bottomRadius }
    }

    private fun createCard(@ColorInt color: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadii = this@MessageViewHolder.cornerRadii
        }
    }

    private fun createRipple(): Drawable {
        return RippleDrawable(ColorStateList.valueOf(colors.ripple), null, createCard(Color.WHITE))
    }

    private fun selectDateColor(selected: Boolean, read: Boolean, active: Boolean): Int {
        return if (read || selected || active) selectPreviewTextColor(selected, read, active) else colors.unreadDate
    }

    private fun selectPreviewTextColor(selected: Boolean, read: Boolean, active: Boolean): Int {
        return when {
            selected -> colors.previewSelectedText
            active -> colors.previewActiveText
            !read -> colors.previewUnreadText
            else -> colors.previewText
        }
    }

    private fun buildStatusHolder(forwarded: Boolean, answered: Boolean): Drawable? {
        return if (forwarded && answered) {
            ResourcesCompat.getDrawable(res, Icons.Outlined.CompareArrows, theme)!!
        } else if (answered) {
            ResourcesCompat.getDrawable(res, Icons.Outlined.Reply, theme)!!
        } else if (forwarded) {
            ResourcesCompat.getDrawable(res, Icons.Outlined.Forward, theme)!!
        } else {
            null
        }
    }

    companion object {
        private const val UNREAD_FONT_WEIGHT = 600
        private const val CORNER_VALUES = 8

        @Suppress("LongParameterList")
        fun create(
            layoutInflater: LayoutInflater,
            parent: ViewGroup?,
            appearance: () -> MessageListAppearance,
            theme: Resources.Theme,
            res: Resources,
            contactsPictureLoader: ContactPictureLoader,
            colors: MessageViewHolderColors,
            onClickListener: View.OnClickListener,
            onLongClickListener: View.OnLongClickListener,
            contactPictureContainerClickListener: View.OnClickListener,
            starClickListener: View.OnClickListener,
        ): MessageViewHolder {
            val view = layoutInflater.inflate(R.layout.message_list_item, parent, false)
            view.setOnClickListener(onClickListener)
            view.setOnLongClickListener(onLongClickListener)

            val holder = MessageViewHolder(
                view = view,
                appearance = appearance,
                theme = theme,
                res = res,
                contactsPictureLoader = contactsPictureLoader,
                colors = colors,
            )
            val appearance = appearance()

            applyFontSizes(holder, appearance.fontSizes, appearance.senderAboveSubject)
            applyDensityValue(holder, appearance.density, res)

            if (appearance.showContactPicture) {
                holder.contactPictureClickArea.setOnClickListener(contactPictureContainerClickListener)
            } else {
                holder.contactPictureClickArea.isVisible = false
                holder.selectedView.isVisible = false
                holder.contactPictureView.isVisible = false
            }

            holder.chipView.isVisible = appearance.showAccountIndicator

            holder.previewTextView.maxLines = max(appearance.previewLines, 1)
            appearance.fontSizes.setViewTextSize(holder.previewTextView, appearance.fontSizes.messageListPreview)
            appearance.fontSizes.setViewTextSize(
                holder.threadCountView,
                appearance.fontSizes.messageListSubject,
            ) // thread count is next to subject

            holder.starView.isVisible = appearance.stars
            holder.starClickAreaView.isVisible = appearance.stars
            holder.starClickAreaView.setOnClickListener(starClickListener)

            view.tag = holder

            return holder
        }

        private fun applyFontSizes(holder: MessageViewHolder, fontSizes: FontSizes, senderAboveSubject: Boolean) {
            if (senderAboveSubject) {
                fontSizes.setViewTextSize(holder.subjectView, fontSizes.messageListSender)
                fontSizes.setViewTextSize(holder.previewView, fontSizes.messageListSubject)
            } else {
                fontSizes.setViewTextSize(holder.subjectView, fontSizes.messageListSubject)
                fontSizes.setViewTextSize(holder.previewView, fontSizes.messageListSender)
            }

            fontSizes.setViewTextSize(holder.dateView, fontSizes.messageListDate)
        }

        private fun applyDensityValue(holder: MessageViewHolder, density: UiDensity, res: Resources) {
            val verticalPadding: Int
            val textViewMarginTop: Int
            val lineSpacingMultiplier: Float
            when (density) {
                UiDensity.Compact -> {
                    verticalPadding = res.getDimensionPixelSize(R.dimen.messageListCompactVerticalPadding)
                    textViewMarginTop = res.getDimensionPixelSize(R.dimen.messageListCompactTextViewMargin)
                    lineSpacingMultiplier = res.getFloatCompat(R.dimen.messageListCompactLineSpacingMultiplier)
                }

                UiDensity.Default -> {
                    verticalPadding = res.getDimensionPixelSize(R.dimen.messageListDefaultVerticalPadding)
                    textViewMarginTop = res.getDimensionPixelSize(R.dimen.messageListDefaultTextViewMargin)
                    lineSpacingMultiplier = res.getFloatCompat(R.dimen.messageListDefaultLineSpacingMultiplier)
                }

                UiDensity.Relaxed -> {
                    verticalPadding = res.getDimensionPixelSize(R.dimen.messageListRelaxedVerticalPadding)
                    textViewMarginTop = res.getDimensionPixelSize(R.dimen.messageListRelaxedTextViewMargin)
                    lineSpacingMultiplier = res.getFloatCompat(R.dimen.messageListRelaxedLineSpacingMultiplier)
                }
            }

            holder.itemView.findViewById<Guideline>(R.id.top_guideline).setGuidelineBegin(verticalPadding)
            holder.itemView.findViewById<Guideline>(R.id.bottom_guideline).setGuidelineEnd(verticalPadding)
            holder.previewView.setMarginTop(textViewMarginTop)
            holder.previewTextView.apply {
                setMarginTop(textViewMarginTop)
                setLineSpacing(lineSpacingExtra, lineSpacingMultiplier)
            }
        }

        private fun createUnreadTypeface(typeface: Typeface): Typeface {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                Typeface.create(typeface, UNREAD_FONT_WEIGHT, false)
            } else {
                Typeface.create(typeface, Typeface.BOLD)
            }
        }

        private fun View.setMarginTop(margin: Int) {
            (layoutParams as? ViewGroup.MarginLayoutParams)?.topMargin = margin
        }

        private fun Resources.getFloatCompat(@DimenRes resId: Int) = ResourcesCompat.getFloat(this, resId)
    }
}
