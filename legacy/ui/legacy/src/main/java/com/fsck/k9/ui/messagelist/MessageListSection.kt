package com.fsck.k9.ui.messagelist

import kotlinx.datetime.LocalDate
import net.thunderbird.core.android.account.SortType

/**
 * A group of consecutive messages in the message list, e.g. all messages of one day.
 *
 * @property key Identifies the section independently of the language its title is displayed in.
 * @property title The localized text to show above the messages of the section.
 */
internal data class MessageListSection(val key: LocalDate, val title: String)

/**
 * The place of a message within the stack of messages it's displayed in. Decides which corners are rounded.
 */
enum class MessageListItemPosition(val isFirst: Boolean, val isLast: Boolean) {
    Single(isFirst = true, isLast = true),
    First(isFirst = true, isLast = false),
    Middle(isFirst = false, isLast = false),
    Last(isFirst = false, isLast = true),
}

/**
 * The timestamp messages are grouped by when sorted by [SortType], or `null` if the order isn't chronological.
 */
internal fun SortType.sectionTimestamp(item: MessageListItem): Long? = when (this) {
    SortType.SORT_DATE -> item.messageDate
    SortType.SORT_ARRIVAL -> item.internalDate
    else -> null
}

/**
 * Creates the list items for [messages] with a header above each section.
 *
 * @param getSection Returns the section a message belongs to. Messages without a section are displayed as one stack.
 */
internal fun buildMessageListViewItems(
    messages: List<MessageListItem>,
    getSection: (MessageListItem) -> MessageListSection?,
): List<MessageListViewItem> {
    val sections = messages.map(getSection)
    val headerCount = mutableMapOf<LocalDate, Int>()

    return buildList {
        messages.forEachIndexed { index, message ->
            val section = sections[index]
            val isFirst = index == 0 || sections[index - 1]?.key != section?.key
            val isLast = index == messages.lastIndex || sections[index + 1]?.key != section?.key

            if (isFirst && section != null) {
                // Usually a section occurs only once. Count anyway, because list items must never share an ID.
                val occurrence = headerCount.getOrDefault(section.key, 0)
                headerCount[section.key] = occurrence + 1
                add(MessageListViewItem.SectionHeader(section.key, occurrence, section.title))
            }

            val position = when {
                isFirst && isLast -> MessageListItemPosition.Single
                isFirst -> MessageListItemPosition.First
                isLast -> MessageListItemPosition.Last
                else -> MessageListItemPosition.Middle
            }
            add(MessageListViewItem.Message(message, position))
        }
    }
}
