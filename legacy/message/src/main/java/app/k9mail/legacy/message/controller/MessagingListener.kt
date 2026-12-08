
package app.k9mail.legacy.message.controller;


import java.util.List;
import android.content.Context;
import com.fsck.k9.mail.Message;
import com.fsck.k9.mail.Part;
import net.thunderbird.feature.account.AccountId;
import net.thunderbird.feature.mail.folder.FolderId;


public interface MessagingListener {
    void synchronizeMailboxStarted(AccountId accountId, FolderId folderId);
    void synchronizeMailboxHeadersStarted(AccountId accountId, String folderServerId);
    void synchronizeMailboxHeadersProgress(AccountId accountId, String folderServerId, int completed, int total);
    void synchronizeMailboxHeadersFinished(AccountId accountId, String folderServerId, int totalMessagesInMailbox,
            int numNewMessages);
    void synchronizeMailboxProgress(AccountId accountId, FolderId folderId, int completed, int total);
    void synchronizeMailboxNewMessage(AccountId accountId, String folderServerId, Message message);
    void synchronizeMailboxRemovedMessage(AccountId accountId, String folderServerId, String messageServerId);
    void synchronizeMailboxFinished(AccountId accountId, FolderId folderId);
    void synchronizeMailboxFailed(AccountId accountId, FolderId folderId, String message);

    void loadMessageRemoteFinished(AccountId accountId, FolderId folderId, String uid);
    void loadMessageRemoteFailed(AccountId accountId, FolderId folderId, String uid, Throwable t);

    void checkMailStarted(Context context, AccountId accountId);
    void checkMailFinished(Context context, AccountId accountId);

    void folderStatusChanged(AccountId accountId, FolderId folderId);

    void messageUidChanged(AccountId accountId, FolderId folderId, String oldUid, String newUid);

    void loadAttachmentFinished(AccountId accountId, Message message, Part part);
    void loadAttachmentFailed(AccountId accountId, Message message, Part part, String reason);

    void remoteSearchStarted(FolderId folderId);
    void remoteSearchServerQueryComplete(FolderId folderId, int numResults, int maxResults);
    void remoteSearchFinished(FolderId folderId, int numResults, int maxResults, List<String> extraResults);
    void remoteSearchFailed(String folderServerId, String err);

    void enableProgressIndicator(boolean enable);

    void updateProgress(int progress);
}
