package com.fsck.k9.ui.messagelist

import android.annotation.SuppressLint
import android.content.res.Resources
import android.content.res.Resources.Theme
import android.view.LayoutInflater
import android.view.View
import android.view.View.OnClickListener
import android.view.View.OnLongClickListener
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.contacts.ContactPictureLoader
import com.fsck.k9.ui.messagelist.item.BannerInlineListInAppNotificationViewHolder
import com.fsck.k9.ui.messagelist.item.ComposableMessageViewHolder
import com.fsck.k9.ui.messagelist.item.FooterViewHolder
import com.fsck.k9.ui.messagelist.item.MessageListViewHolder
import com.fsck.k9.ui.messagelist.item.MessageViewHolder
import com.fsck.k9.ui.messagelist.item.MessageViewHolderColors
import com.fsck.k9.ui.messagelist.item.SectionHeaderViewHolder
import kotlinx.datetime.LocalDate
import net.thunderbird.core.android.common.contact.ContactRepository
import net.thunderbird.core.featureflag.FeatureFlagProvider
import net.thunderbird.core.featureflag.FeatureFlagResult
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.account.avatar.AvatarMonogramCreator
import net.thunderbird.feature.notification.api.content.InAppNotification
import net.thunderbird.feature.notification.api.ui.action.NotificationAction

private const val FOOTER_ID = 1L
private const val IN_APP_NOTIFICATION_BANNER_INLINE_LIST_ID = -1L

private const val TYPE_MESSAGE = 0
private const val TYPE_FOOTER = 1
private const val TYPE_IN_APP_NOTIFICATION_BANNER_INLINE_LIST = 2
private const val TYPE_SECTION_HEADER = 3

private const val SECTION_HEADER_ID_OFFSET = -1_000L
private const val MAXIMUM_SECTION_OCCURRENCES = 1_000L

@Suppress("LongParameterList")
class MessageListAdapter internal constructor(
    private val theme: Theme,
    private val res: Resources,
    private val layoutInflater: LayoutInflater,
    private val contactsPictureLoader: ContactPictureLoader,
    private val listItemListener: MessageListItemActionListener,
    private val appearance: () -> MessageListAppearance,
    private val themeProvider: FeatureThemeProvider,
    private val featureFlagProvider: FeatureFlagProvider,
    private val contactRepository: ContactRepository,
    private val avatarMonogramCreator: AvatarMonogramCreator,
    private val formatDate: (Long) -> String,
) : RecyclerView.Adapter<MessageListViewHolder>() {

    val colors: MessageViewHolderColors = MessageViewHolderColors.resolveColors(theme)

    var viewItems: List<MessageListViewItem> = emptyList()
        @SuppressLint("NotifyDataSetChanged")
        set(value) {
            val oldMessageList = field

            field = value
            val messages = value.filterMessageListItem()
            accountUuids = messages.map { it.account.id.toString() }.toSet()
            messagesMap = messages.associateBy { it.key }

            if (selected.isNotEmpty()) {
                val keys = messagesMap.keys
                selected = selected.intersect(keys)
            }

            val diffResult = DiffUtil.calculateDiff(
                MessageListDiffCallback(oldMessageList = oldMessageList, newMessageList = value),
            )
            diffResult.dispatchUpdatesTo(this)
        }

    private val messages get() = viewItems.filterMessageListItem()
    private var messagesMap = emptyMap<MessageListItemKey, MessageListItem>()
    private var accountUuids = emptySet<String>()

    var activeMessage: MessageReference? = null
        set(value) {
            if (value == field) return

            val oldPosition = getPosition(field)
            val newPosition = getPosition(value)

            field = value

            oldPosition?.let { position -> notifyItemChanged(position) }
            newPosition?.let { position -> notifyItemChanged(position) }
        }

    var selected: Set<MessageListItemKey> = emptySet()
        private set(value) {
            if (value == field) return

            // Selection removed
            field.asSequence()
                .filter { key -> key !in value }
                .mapNotNull { key -> messagesMap[key] }
                .mapNotNull { messageListItem -> getPosition(messageListItem) }
                .forEach { position ->
                    notifyItemChanged(position)
                }

            // Selection added
            value.asSequence()
                .filter { key -> key !in field }
                .mapNotNull { key -> messagesMap[key] }
                .mapNotNull { messageListItem -> getPosition(messageListItem) }
                .forEach { position ->
                    notifyItemChanged(position)
                }

            field = value
            selectedCount = calculateSelectionCount()
        }

    val selectedMessages: List<MessageListItem>
        get() = selected.map { messagesMap[it]!! }

    val isAllSelected: Boolean
        get() = selected.isNotEmpty() && selected.size == messages.size

    var selectedCount: Int = 0
        private set

    private val messageClickedListener = OnClickListener { view: View ->
        val messageListItem = getItemFromView(view) ?: return@OnClickListener
        listItemListener.onMessageClicked(messageListItem)
    }

    private val messageLongClickedListener = OnLongClickListener { view: View ->
        getItemFromView(view)?.let { messageListItem ->
            listItemListener.onToggleMessageSelection(messageListItem)
        }
        true
    }

    private val footerClickListener = OnClickListener {
        listItemListener.onFooterClicked()
    }

    private val starClickListener = OnClickListener { view: View ->
        val parentView = view.parent as View
        val messageListItem = getItemFromView(parentView) ?: return@OnClickListener
        listItemListener.onToggleMessageFlag(messageListItem)
    }

    private val contactPictureContainerClickListener = OnClickListener { view: View ->
        val parentView = view.parent as View
        val messageListItem = getItemFromView(parentView) ?: return@OnClickListener
        listItemListener.onToggleMessageSelection(messageListItem)
    }

    private val isInAppNotificationEnabled: Boolean
        get() = featureFlagProvider
            .provide(GeneratedFeatureFlagKey.DISPLAY_IN_APP_NOTIFICATIONS) == FeatureFlagResult.Enabled

    init {
        setHasStableIds(true)
    }

    override fun getItemCount(): Int = viewItems.size

    override fun getItemId(position: Int): Long {
        return viewItems[position].viewId
    }

    override fun getItemViewType(position: Int): Int {
        return viewItems[position].viewType
    }

    fun refreshFormattedDates() {
        notifyItemRangeChanged(0, itemCount)
    }

    fun getItemByKey(key: MessageListItemKey): MessageListItem? {
        return messagesMap[key]
    }

    fun getItem(messageReference: MessageReference): MessageListItem? {
        return viewItems
            .filterMessageListItem()
            .firstOrNull {
                it.account.id == messageReference.accountId &&
                    it.folderId == messageReference.folderId &&
                    it.messageUid == messageReference.uid
            }
    }

    fun getPosition(messageListItem: MessageListItem): Int? {
        return viewItems
            .map { (it as? MessageListViewItem.Message)?.item }
            .indexOf(messageListItem).takeIf { it != -1 }
    }

    private fun getPosition(messageReference: MessageReference?): Int? {
        if (messageReference == null) return null

        return viewItems
            .map { (it as? MessageListViewItem.Message)?.item }
            .indexOfFirst {
                it != null &&
                    messageReference.equals(it.account.id, it.folderId, it.messageUid)
            }
            .takeIf { it != -1 }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageListViewHolder {
        return when (viewType) {
            TYPE_MESSAGE -> {
                val result = featureFlagProvider.provide(GeneratedFeatureFlagKey.USE_COMPOSE_FOR_MESSAGE_LIST_ITEMS)
                if (result.isEnabled()) {
                    createComposableMessageViewHolder(parent)
                } else {
                    createMessageViewHolder(parent)
                }
            }

            TYPE_SECTION_HEADER -> SectionHeaderViewHolder.create(layoutInflater, parent)

            TYPE_FOOTER -> FooterViewHolder.create(layoutInflater, parent, footerClickListener)

            TYPE_IN_APP_NOTIFICATION_BANNER_INLINE_LIST if isInAppNotificationEnabled ->
                BannerInlineListInAppNotificationViewHolder(
                    view = ComposeView(context = parent.context),
                    eventFilter = listItemListener::filterInAppNotificationEvents,
                    onNotificationActionClick = listItemListener::onNotificationActionClicked,
                )

            else -> error("Unsupported type: $viewType")
        }
    }

    private fun createMessageViewHolder(parent: ViewGroup): MessageViewHolder =
        MessageViewHolder.create(
            layoutInflater = layoutInflater,
            parent = parent,
            appearance = appearance,
            res = res,
            contactsPictureLoader = contactsPictureLoader,
            colors = colors,
            theme = theme,
            onClickListener = messageClickedListener,
            onLongClickListener = messageLongClickedListener,
            contactPictureContainerClickListener = contactPictureContainerClickListener,
            starClickListener = starClickListener,
        )

    private fun createComposableMessageViewHolder(parent: ViewGroup): MessageListViewHolder =
        ComposableMessageViewHolder.create(
            context = parent.context,
            themeProvider = themeProvider,
            contactRepository = contactRepository,
            avatarMonogramCreator = avatarMonogramCreator,
            onClick = { listItemListener.onMessageClicked(it) },
            onLongClick = { listItemListener.onToggleMessageSelection(it) },
            onFavouriteClick = { listItemListener.onToggleMessageFlag(it) },
            onAvatarClick = { listItemListener.onToggleMessageSelection(it) },
            appearance = appearance,
        )

    override fun onBindViewHolder(holder: MessageListViewHolder, position: Int) {
        when (val viewType = getItemViewType(position)) {
            TYPE_IN_APP_NOTIFICATION_BANNER_INLINE_LIST if isInAppNotificationEnabled ->
                (holder as BannerInlineListInAppNotificationViewHolder).bind()

            TYPE_MESSAGE -> {
                val viewItem = viewItems[position] as MessageListViewItem.Message
                val messageListItem = viewItem.item
                val formattedMessageListItem = messageListItem.withFormattedDate()
                val result = featureFlagProvider.provide(GeneratedFeatureFlagKey.USE_COMPOSE_FOR_MESSAGE_LIST_ITEMS)
                if (result.isEnabled()) {
                    val messageViewHolder = holder as ComposableMessageViewHolder
                    messageViewHolder.bind(
                        item = formattedMessageListItem,
                        isActive = isActiveMessage(messageListItem),
                        isSelected = isSelected(messageListItem),
                    )
                } else {
                    val messageViewHolder = holder as MessageViewHolder
                    messageViewHolder.bind(
                        messageListItem = formattedMessageListItem,
                        isActive = isActiveMessage(messageListItem),
                        isSelected = isSelected(messageListItem),
                        position = viewItem.position,
                    )
                }
            }

            TYPE_SECTION_HEADER -> {
                val sectionHeader = viewItems[position] as MessageListViewItem.SectionHeader
                (holder as SectionHeaderViewHolder).bind(sectionHeader.title)
            }

            TYPE_FOOTER -> {
                val footerViewHolder = holder as FooterViewHolder
                val footer = viewItems[position] as MessageListViewItem.Footer
                footerViewHolder.bind(footer.text)
            }

            else -> {
                error("Unsupported type: $viewType")
            }
        }
    }

    private fun isActiveMessage(item: MessageListItem): Boolean {
        val activeMessage = this.activeMessage ?: return false

        return item.account.id == activeMessage.accountId &&
            item.folderId == activeMessage.folderId &&
            item.messageUid == activeMessage.uid
    }

    private fun MessageListItem.withFormattedDate(): MessageListItem {
        return copy(displayMessageDateTime = formatDate(messageDate))
    }

    fun isSelected(item: MessageListItem): Boolean {
        return item.key in selected
    }

    fun toggleSelection(item: MessageListItem) {
        if (messagesMap[item.key] == null) {
            // MessageListItem is no longer in the list
            return
        }

        if (item.key in selected) {
            deselectMessage(item)
        } else {
            selectMessage(item)
        }
    }

    fun selectMessage(item: MessageListItem) {
        selected = selected + item.key
    }

    fun deselectMessage(item: MessageListItem) {
        selected = selected - item.key
    }

    fun selectAll() {
        val keys = messagesMap.keys.toSet()
        selected = keys
    }

    fun clearSelected() {
        selected = emptySet()
    }

    fun restoreSelected(selectedKeys: Set<MessageListItemKey>) {
        if (selectedKeys.isEmpty()) {
            clearSelected()
        } else {
            val keys = messagesMap.keys
            selected = selectedKeys.intersect(keys)
        }
    }

    private fun calculateSelectionCount(): Int {
        return when {
            selected.isEmpty() -> 0
            !appearance().showingThreadedList -> selected.size
            else ->
                viewItems
                    .asSequence()
                    .filterIsInstance<MessageListViewItem.Message>()
                    .map { it.item }
                    .filter { it.key in selected }
                    .sumOf { it.threadCount.coerceAtLeast(1) }
        }
    }

    private fun getItemFromView(view: View): MessageListItem? {
        if (featureFlagProvider.provide(GeneratedFeatureFlagKey.USE_COMPOSE_FOR_MESSAGE_LIST_ITEMS).isEnabled()) {
            val messageViewHolder = view.tag as ComposableMessageViewHolder
            return messageViewHolder.itemKey?.let { getItemByKey(it) }
        } else {
            val messageViewHolder = view.tag as MessageViewHolder
            return messageViewHolder.itemKey?.let { getItemByKey(it) }
        }
    }

    private fun List<MessageListViewItem>.filterMessageListItem(): List<MessageListItem> =
        filterIsInstance<MessageListViewItem.Message>()
            .map { it.item }
}

private class MessageListDiffCallback(
    private val oldMessageList: List<MessageListViewItem>,
    private val newMessageList: List<MessageListViewItem>,
) : DiffUtil.Callback() {
    override fun getOldListSize(): Int = oldMessageList.size

    override fun getNewListSize(): Int = newMessageList.size

    override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        val oldItem = oldMessageList[oldItemPosition]
        val newItem = newMessageList[newItemPosition]
        return when (oldItem) {
            is MessageListViewItem.InAppNotificationBannerList
                if newItem is MessageListViewItem.InAppNotificationBannerList -> true

            is MessageListViewItem.Message
                if newItem is MessageListViewItem.Message -> oldItem.item.key == newItem.item.key

            is MessageListViewItem.SectionHeader
                if newItem is MessageListViewItem.SectionHeader -> oldItem.viewId == newItem.viewId

            is MessageListViewItem.Footer if newItem is MessageListViewItem.Footer -> true
            else -> false
        }
    }

    override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
        return oldMessageList[oldItemPosition] == newMessageList[newItemPosition]
    }
}

interface MessageListItemActionListener {
    fun onMessageClicked(messageListItem: MessageListItem)
    fun onToggleMessageSelection(item: MessageListItem)
    fun onToggleMessageFlag(item: MessageListItem)
    fun onFooterClicked()
    fun filterInAppNotificationEvents(notification: InAppNotification): Boolean
    fun onNotificationActionClicked(action: NotificationAction)
}

sealed interface MessageListViewItem {
    val viewId: Long
    val viewType: Int

    data object InAppNotificationBannerList : MessageListViewItem {
        override val viewId: Long = IN_APP_NOTIFICATION_BANNER_INLINE_LIST_ID
        override val viewType: Int = TYPE_IN_APP_NOTIFICATION_BANNER_INLINE_LIST
    }

    data class Message(
        val item: MessageListItem,
        val position: MessageListItemPosition = MessageListItemPosition.Single,
    ) : MessageListViewItem {
        override val viewId: Long get() = item.uniqueId
        override val viewType: Int = TYPE_MESSAGE
    }

    /**
     * @property date Identifies the section.
     * @property occurrence How many other sections with the same [date] come before this one.
     */
    data class SectionHeader(val date: LocalDate, val occurrence: Int, val title: String) : MessageListViewItem {
        // Messages have positive IDs, so negative values are free to be used here
        override val viewId: Long
            get() = SECTION_HEADER_ID_OFFSET - date.toEpochDays() * MAXIMUM_SECTION_OCCURRENCES - occurrence
        override val viewType: Int = TYPE_SECTION_HEADER
    }

    data class Footer(val text: String) : MessageListViewItem {
        override val viewId: Long = FOOTER_ID
        override val viewType: Int = TYPE_FOOTER
    }
}
