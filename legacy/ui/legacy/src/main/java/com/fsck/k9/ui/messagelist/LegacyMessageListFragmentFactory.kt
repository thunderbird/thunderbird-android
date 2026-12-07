package com.fsck.k9.ui.messagelist

import android.os.Bundle
import com.fsck.k9.ui.messagelist.MessageListFragmentBridgeContract.Companion.ARG_IS_THREAD_DISPLAY
import com.fsck.k9.ui.messagelist.MessageListFragmentBridgeContract.Companion.ARG_SEARCH
import com.fsck.k9.ui.messagelist.MessageListFragmentBridgeContract.Companion.ARG_THREADED_LIST
import net.thunderbird.feature.search.legacy.LocalMessageSearch
import net.thunderbird.feature.search.legacy.serialization.LocalMessageSearchSerializer

internal class LegacyMessageListFragmentFactory : MessageListFragmentBridgeContract.Factory {
    override fun newInstance(
        search: LocalMessageSearch,
        isThreadDisplay: Boolean,
        threadedList: Boolean,
    ): LegacyMessageListFragment {
        val searchBytes = LocalMessageSearchSerializer.serialize(search)

        return LegacyMessageListFragment().apply {
            arguments = Bundle().apply {
                putByteArray(ARG_SEARCH, searchBytes)
                putBoolean(ARG_IS_THREAD_DISPLAY, isThreadDisplay)
                putBoolean(ARG_THREADED_LIST, threadedList)
            }
        }
    }
}
