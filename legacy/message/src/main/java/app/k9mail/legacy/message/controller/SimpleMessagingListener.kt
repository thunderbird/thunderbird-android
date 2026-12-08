
package app.k9mail.legacy.message.controller;


import java.util.List;

import android.content.Context;
import com.fsck.k9.mail.Message;
import com.fsck.k9.mail.Part;
import net.thunderbird.feature.account.AccountId;
import net.thunderbird.feature.mail.folder.FolderId;


public abstract class SimpleMessagingListener implements MessagingListener {
    @Override
    public void synchronizeMailboxStarted(AccountId accountId, FolderId folderId) {
    }

    @Override
    public void synchronizeMailboxHeadersStarted(AccountId accountId, String folderServerId) {
    }

    @Override
    public void synchronizeMailboxHeadersProgress(AccountId accountId, String folderServerId, int completed, int total) {
    }

    @Override
    public void synchronizeMailboxHeadersFinished(AccountId accountId, String folderServerId, int totalMessagesInMailbox,
            int numNewMessages) {
    }

    @Override
    public void synchronizeMailboxProgress(AccountId accountId, FolderId folderId, int completed, int total) {
    }

    @Override
    public void synchronizeMailboxNewMessage(AccountId accountId, String folderServerId, Message message) {
    }

    @Override
    public void synchronizeMailboxRemovedMessage(AccountId accountId, String folderServerId, String messageServerId) {
    }

    @Override
    public void synchronizeMailboxFinished(AccountId accountId, FolderId folderId) {
    }

    @Override
    public void synchronizeMailboxFailed(AccountId accountId, FolderId folderId, String message) {
    }

    @Override
    public void loadMessageRemoteFinished(AccountId accountId, FolderId folderId, String uid) {
    }

    @Override
    public void loadMessageRemoteFailed(AccountId accountId, FolderId folderId, String uid, Throwable t) {
    }

    @Override
    public void checkMailStarted(Context context, AccountId accountId) {
    }

    @Override
    public void checkMailFinished(Context context, AccountId accountId) {
    }

    @Override
    public void folderStatusChanged(AccountId accountId, FolderId folderId) {
    }

    @Override
    public void messageUidChanged(AccountId accountId, FolderId folderId, String oldUid, String newUid) {
    }

    @Override
    public void loadAttachmentFinished(AccountId accountId, Message message, Part part) {
    }

    @Override
    public void loadAttachmentFailed(AccountId accountId, Message message, Part part, String reason) {
    }

    @Override
    public void remoteSearchStarted(FolderId folderId) {
    }

    @Override
    public void remoteSearchServerQueryComplete(FolderId folderId, int numResults, int maxResults) {
    }

    @Override
    public void remoteSearchFinished(FolderId folderId, int numResults, int maxResults, List<String> extraResults) {
    }

    @Override
    public void remoteSearchFailed(String folderServerId, String err) {
    }

    @Override
    public void enableProgressIndicator(boolean enable) {
    }

    @Override
    public void updateProgress(int progress) {

    }
}
