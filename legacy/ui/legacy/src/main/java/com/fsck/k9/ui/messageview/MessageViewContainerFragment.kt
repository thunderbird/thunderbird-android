package com.fsck.k9.ui.messageview

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.MenuHost
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.MarginPageTransformer
import androidx.viewpager2.widget.ViewPager2
import app.k9mail.legacy.message.controller.MessageReference
import com.fsck.k9.ui.R
import com.fsck.k9.ui.base.extensions.withArguments
import com.fsck.k9.ui.messagelist.MessageListItem
import com.fsck.k9.ui.messagelist.MessageListViewModel

/**
 * A fragment that uses [ViewPager2] to allow the user to swipe between messages.
 *
 * Individual messages are displayed using a [MessageViewFragment].
 */
class MessageViewContainerFragment : Fragment() {
    var isActive: Boolean = false
        set(value) {
            field = value
            setMenuVisibility(value)
            (requireActivity() as MenuHost).invalidateMenu()
        }

    /**
     * `true` while the animation that opens this fragment is running.
     *
     * Displaying the message body blocks the UI thread, so [MessageViewFragment] waits for the end of the animation.
     * Updates of the message list, e.g. because the message was marked as read, are held back for the same reason.
     */
    var isOpening: Boolean = false
        private set

    private val openingTimeout = Runnable { onOpened() }

    private var messageListViewModel: MessageListViewModel? = null

    private var showAccountIndicator: Boolean = true

    lateinit var messageReference: MessageReference
        private set

    private var activeMessageReference: MessageReference? = null

    private lateinit var fragmentListener: MessageViewContainerListener
    private lateinit var viewPager: ViewPager2
    private lateinit var adapter: MessageViewContainerAdapter

    // Hotkeys can arrive before this is resumed, before the MessageViewFragment exists, or before its message loads
    private inline fun withMessageView(action: MessageViewFragment.() -> Unit) {
        val fragment = if (isResumed) findMessageViewFragment() else null
        if (fragment?.isMessageLoaded == true) fragment.action()
    }

    private fun findMessageViewFragment(): MessageViewFragment? {
        val itemId = adapter.findItemId(messageReference) ?: return null

        // ViewPager2/FragmentStateAdapter don't provide an easy way to get hold of the Fragment for the active
        // page. So we're using an implementation detail (the fragment tag) to find the fragment.
        return childFragmentManager.findFragmentByTag("f$itemId") as? MessageViewFragment
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        messageReference = if (savedInstanceState == null) {
            MessageReference.parse(arguments?.getString(ARG_REFERENCE))
                ?: error("Missing argument $ARG_REFERENCE")
        } else {
            MessageReference.parse(savedInstanceState.getString(STATE_MESSAGE_REFERENCE))
                ?: error("Missing state $STATE_MESSAGE_REFERENCE")
        }

        showAccountIndicator = arguments?.getBoolean(ARG_SHOW_ACCOUNT_INDICATOR) ?: showAccountIndicator

        adapter = MessageViewContainerAdapter(this, showAccountIndicator)
    }

    override fun onAttach(context: Context) {
        super.onAttach(context)

        fragmentListener = try {
            context as MessageViewContainerListener
        } catch (_: ClassCastException) {
            throw ClassCastException("This fragment must be attached to a MessageViewContainerListener")
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.message_view_container, container, false)

        val resources = inflater.context.resources
        val pageMargin = resources.getDimension(R.dimen.message_view_pager_page_margin).toInt()

        viewPager = view.findViewById(R.id.message_viewpager)
        viewPager.isUserInputEnabled = true
        viewPager.offscreenPageLimit = ViewPager2.OFFSCREEN_PAGE_LIMIT_DEFAULT
        viewPager.setPageTransformer(MarginPageTransformer(pageMargin))
        viewPager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                // The message list is updated each time the active message is changed. To avoid message list updates
                // during the animation, we only set the active message after the animation has finished.
                override fun onPageScrollStateChanged(state: Int) {
                    if (state == ViewPager2.SCROLL_STATE_IDLE) {
                        setActiveMessage(viewPager.currentItem)
                    }
                }

                override fun onPageSelected(position: Int) {
                    if (viewPager.scrollState == ViewPager2.SCROLL_STATE_IDLE) {
                        setActiveMessage(position)
                    }
                }
            },
        )

        val recyclerView = viewPager.getChildAt(0) as? RecyclerView
        recyclerView?.reduceHorizontalDragSensitivity(
            viewPager = viewPager,
            threshold = VIEW_PAGER_SWIPE_THRESHOLD,
            velocityThreshold = VIEW_PAGER_SWIPE_VELOCITY_THRESHOLD,
        )

        return view
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_MESSAGE_REFERENCE, messageReference.toIdentityString())
    }

    /**
     * Call this when the animation that opens this fragment starts.
     *
     * @param onMessageViewCreated Called when the view of the first message has been created.
     */
    fun onOpening(onMessageViewCreated: () -> Unit) {
        val view = view ?: return

        isOpening = true
        messageListViewModel?.pauseUpdates()
        view.postDelayed(openingTimeout, OPENING_TIMEOUT_MILLIS)

        childFragmentManager.registerFragmentLifecycleCallbacks(
            object : FragmentManager.FragmentLifecycleCallbacks() {
                override fun onFragmentViewCreated(
                    fragmentManager: FragmentManager,
                    fragment: Fragment,
                    view: View,
                    savedInstanceState: Bundle?,
                ) {
                    fragmentManager.unregisterFragmentLifecycleCallbacks(this)
                    onMessageViewCreated()
                }
            },
            false,
        )
    }

    /**
     * Call this when the animation that opens this fragment has ended.
     */
    fun onOpened() {
        if (!isOpening) return

        isOpening = false
        view?.removeCallbacks(openingTimeout)
        childFragmentManager.fragments.filterIsInstance<MessageViewFragment>().forEach { it.onOpened() }
        messageListViewModel?.resumeUpdates()
    }

    override fun onDestroyView() {
        view?.removeCallbacks(openingTimeout)
        if (isOpening) {
            isOpening = false
            messageListViewModel?.resumeUpdates()
        }
        super.onDestroyView()
    }

    fun setViewModel(viewModel: MessageListViewModel) {
        messageListViewModel = viewModel
        viewModel.getMessageListLiveData().observe(this) { messageListInfo ->
            updateMessageList(messageListInfo.messageListItems)
        }
    }

    private fun updateMessageList(messageListItems: List<MessageListItem>) {
        if (messageListItems.isEmpty() || messageListItems.none { it.messageReference == messageReference }) {
            fragmentListener.closeMessageView()
            return
        }

        val oldPosition = viewPager.currentItem

        adapter.messageList = messageListItems

        // We only set the adapter on ViewPager2 after the message list has been loaded. This way ViewPager2 can
        // restore its saved state after a configuration change.
        if (viewPager.adapter == null) {
            viewPager.adapter = adapter
        }

        val position = adapter.getPosition(messageReference)
        if (position != oldPosition) {
            // The current message now has a different position in the updated list. So point the view pager to it.
            // Note: This cancels ongoing swipe actions/animations. We might want to change this to defer list updates
            // until after swipe actions have been completed.
            viewPager.setCurrentItem(position, false)
        }
    }

    private fun setActiveMessage(position: Int) {
        val newMessageReference = adapter.getMessageReference(position) ?: return
        if (newMessageReference == activeMessageReference) {
            // If the position of current message changes (e.g. because messages were added or removed from the list),
            // we ignore the event.
            return
        }

        messageReference = newMessageReference
        activeMessageReference = newMessageReference
        fragmentListener.setActiveMessage(newMessageReference)
    }

    fun showPreviousMessage(): Boolean {
        val newPosition = viewPager.currentItem - 1
        return if (newPosition >= 0) {
            setActiveMessage(newPosition)
            viewPager.setCurrentItem(newPosition, false)
            true
        } else {
            false
        }
    }

    fun showNextMessage(): Boolean {
        val newPosition = viewPager.currentItem + 1
        return if (newPosition < adapter.itemCount) {
            setActiveMessage(newPosition)
            viewPager.setCurrentItem(newPosition, false)
            true
        } else {
            false
        }
    }

    fun onToggleFlagged() = withMessageView { onToggleFlagged() }
    fun onMove() = withMessageView { onMove() }
    fun onArchive() = withMessageView { onArchive() }
    fun onCopy() = withMessageView { onCopy() }
    fun onToggleRead() = withMessageView { onToggleRead() }
    fun onForward() = withMessageView { onForward() }
    fun onReplyAll() = withMessageView { onReplyAll() }
    fun onReply() = withMessageView { onReply() }
    fun onDelete() = withMessageView { onDelete() }

    private class MessageViewContainerAdapter(
        fragment: Fragment,
        private val showAccountIndicator: Boolean,
    ) : FragmentStateAdapter(fragment) {

        var messageList: List<MessageListItem> = emptyList()
            set(value) {
                val diffResult = DiffUtil.calculateDiff(
                    MessageListDiffCallback(oldMessageList = messageList, newMessageList = value),
                )

                field = value

                diffResult.dispatchUpdatesTo(this)
            }

        override fun getItemCount(): Int {
            return messageList.size
        }

        override fun getItemId(position: Int): Long {
            return messageList[position].uniqueId
        }

        override fun containsItem(itemId: Long): Boolean {
            return messageList.any { it.uniqueId == itemId }
        }

        override fun createFragment(position: Int): Fragment {
            check(position in messageList.indices)

            val messageReference = messageList[position].messageReference
            return MessageViewFragment.newInstance(messageReference, showAccountIndicator)
        }

        fun getMessageReference(position: Int): MessageReference? {
            return messageList.getOrNull(position)?.messageReference
        }

        fun getPosition(messageReference: MessageReference): Int {
            return messageList.indexOfFirst { it.messageReference == messageReference }
        }

        fun findItemId(messageReference: MessageReference): Long? {
            return messageList.firstOrNull { it.messageReference == messageReference }?.uniqueId
        }
    }

    private class MessageListDiffCallback(
        private val oldMessageList: List<MessageListItem>,
        private val newMessageList: List<MessageListItem>,
    ) : DiffUtil.Callback() {
        override fun getOldListSize(): Int = oldMessageList.size

        override fun getNewListSize(): Int = newMessageList.size

        override fun areItemsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            return oldMessageList[oldItemPosition].uniqueId == newMessageList[newItemPosition].uniqueId
        }

        override fun areContentsTheSame(oldItemPosition: Int, newItemPosition: Int): Boolean {
            // Let MessageViewFragment deal with content changes
            return areItemsTheSame(oldItemPosition, newItemPosition)
        }
    }

    interface MessageViewContainerListener {
        fun closeMessageView()
        fun setActiveMessage(messageReference: MessageReference)
    }

    companion object {
        /** Upper limit in case the end of the animation is never reported */
        private const val OPENING_TIMEOUT_MILLIS = 600L

        private const val VIEW_PAGER_SWIPE_THRESHOLD = 0.4f
        private const val VIEW_PAGER_SWIPE_VELOCITY_THRESHOLD = 3.0f

        private const val ARG_REFERENCE = "reference"
        private const val ARG_SHOW_ACCOUNT_INDICATOR = "showAccountIndicator"

        private const val STATE_MESSAGE_REFERENCE = "messageReference"

        fun newInstance(
            reference: MessageReference,
            isShowAccountIndicator: Boolean,
        ): MessageViewContainerFragment {
            return MessageViewContainerFragment().withArguments {
                putString(ARG_REFERENCE, reference.toIdentityString())
                putBoolean(ARG_SHOW_ACCOUNT_INDICATOR, isShowAccountIndicator)
            }
        }
    }
}

/**
 * Reduces the sensitivity of horizontal drag gestures.
 *
 * This is a workaround for the issue where ViewPager2 triggers a swipe when the user is scrolling vertically in
 * a WebView. By increasing the swipe threshold and swipe velocity threshold, we can make it harder for the
 * ViewPager2 to trigger a swipe.
 *
 * Note: This is a hack that relies on the internal implementation of ViewPager2, which uses a RecyclerView.
 * This might break in future versions of ViewPager2.
 *
 * @see <a href="https://issuetracker.google.com/issues/123006042">Issue 123006042</a>
 */
private fun RecyclerView.reduceHorizontalDragSensitivity(
    viewPager: ViewPager2,
    threshold: Float,
    velocityThreshold: Float,
) {
    val itemTouchHelper = ItemTouchHelper(
        object : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {
            override fun onMove(
                recyclerView: RecyclerView,
                viewHolder: RecyclerView.ViewHolder,
                target: RecyclerView.ViewHolder,
            ): Boolean {
                return false
            }

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                when (direction) {
                    ItemTouchHelper.LEFT -> viewPager.currentItem += 1
                    ItemTouchHelper.RIGHT -> viewPager.currentItem -= 1
                }
            }

            override fun getSwipeThreshold(viewHolder: RecyclerView.ViewHolder): Float {
                return threshold
            }

            override fun getSwipeVelocityThreshold(defaultValue: Float): Float {
                return velocityThreshold
            }
        },
    )
    itemTouchHelper.attachToRecyclerView(this)
}
