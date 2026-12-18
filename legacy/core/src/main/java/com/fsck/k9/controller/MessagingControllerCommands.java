package com.fsck.k9.controller;


import java.util.List;
import java.util.Map;
import net.thunderbird.core.common.mail.Flag;
import net.thunderbird.core.common.exception.MessagingException;
import net.thunderbird.feature.account.AccountId;
import net.thunderbird.feature.mail.folder.FolderId;
import net.thunderbird.feature.mail.message.MessageId;

import static com.fsck.k9.controller.Preconditions.requireNotNull;
import static com.fsck.k9.controller.Preconditions.requireValidUids;


public class MessagingControllerCommands {
    static final String COMMAND_APPEND = "append";
    static final String COMMAND_REPLACE = "replace";
    static final String COMMAND_MARK_ALL_AS_READ = "mark_all_as_read";
    static final String COMMAND_SET_FLAG = "set_flag";
    static final String COMMAND_DELETE = "delete";
    static final String COMMAND_EXPUNGE = "expunge";
    static final String COMMAND_MOVE_OR_COPY = "move_or_copy";
    static final String COMMAND_MOVE_AND_MARK_AS_READ = "move_and_mark_as_read";
    static final String COMMAND_EMPTY_SPAM = "empty_spam";
    static final String COMMAND_EMPTY_TRASH = "empty_trash";

    public abstract static class PendingCommand {
        public long databaseId;


        PendingCommand() { }

        public abstract String getCommandName();
        public abstract void execute(MessagingController controller, AccountId accountId) throws MessagingException;
    }

    public static class PendingMoveOrCopy extends PendingCommand {
        public final FolderId srcFolderId;
        public final FolderId destFolderId;
        public final boolean isCopy;
        public final List<String> uids;
        public final Map<String, String> newUidMap;


        public static PendingMoveOrCopy create(FolderId srcFolderId, FolderId destFolderId, boolean isCopy,
                Map<String, String> uidMap) {
            requireValidUids(uidMap);
            return new PendingMoveOrCopy(srcFolderId, destFolderId, isCopy, null, uidMap);
        }

        private PendingMoveOrCopy(FolderId srcFolderId, FolderId destFolderId, boolean isCopy, List<String> uids,
                Map<String, String> newUidMap) {
            this.srcFolderId = srcFolderId;
            this.destFolderId = destFolderId;
            this.isCopy = isCopy;
            this.uids = uids;
            this.newUidMap = newUidMap;
        }

        @Override
        public String getCommandName() {
            return COMMAND_MOVE_OR_COPY;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingMoveOrCopy(this, accountId);
        }
    }

    public static class PendingMoveAndMarkAsRead extends PendingCommand {
        public final FolderId srcFolderId;
        public final FolderId destFolderId;
        public final Map<String, String> newUidMap;


        public static PendingMoveAndMarkAsRead create(FolderId srcFolderId, FolderId destFolderId,
                Map<String, String> uidMap) {
            requireValidUids(uidMap);
            return new PendingMoveAndMarkAsRead(srcFolderId, destFolderId, uidMap);
        }

        private PendingMoveAndMarkAsRead(FolderId srcFolderId, FolderId destFolderId, Map<String, String> newUidMap) {
            this.srcFolderId = srcFolderId;
            this.destFolderId = destFolderId;
            this.newUidMap = newUidMap;
        }

        @Override
        public String getCommandName() {
            return COMMAND_MOVE_AND_MARK_AS_READ;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingMoveAndRead(this, accountId);
        }
    }

    public static class PendingEmptySpam extends PendingCommand {
        public static PendingEmptySpam create() {
            return new PendingEmptySpam();
        }

        @Override
        public String getCommandName() {
            return COMMAND_EMPTY_SPAM;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingEmptySpam(accountId);
        }
    }

    public static class PendingEmptyTrash extends PendingCommand {
        public static PendingEmptyTrash create() {
            return new PendingEmptyTrash();
        }

        @Override
        public String getCommandName() {
            return COMMAND_EMPTY_TRASH;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingEmptyTrash(accountId);
        }
    }

    public static class PendingSetFlag extends PendingCommand {
        public final FolderId folderId;
        public final boolean newState;
        public final Flag flag;
        public final List<String> uids;


        public static PendingSetFlag create(FolderId folderId, boolean newState, Flag flag, List<String> uids) {
            requireNotNull(flag);
            requireValidUids(uids);
            return new PendingSetFlag(folderId, newState, flag, uids);
        }

        private PendingSetFlag(FolderId folderId, boolean newState, Flag flag, List<String> uids) {
            this.folderId = folderId;
            this.newState = newState;
            this.flag = flag;
            this.uids = uids;
        }

        @Override
        public String getCommandName() {
            return COMMAND_SET_FLAG;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingSetFlag(this, accountId);
        }
    }

    public static class PendingAppend extends PendingCommand {
        public final FolderId folderId;
        public final String uid;


        public static PendingAppend create(FolderId folderId, String uid) {
            requireNotNull(uid);
            return new PendingAppend(folderId, uid);
        }

        private PendingAppend(FolderId folderId, String uid) {
            this.folderId = folderId;
            this.uid = uid;
        }

        @Override
        public String getCommandName() {
            return COMMAND_APPEND;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingAppend(this, accountId);
        }
    }

    public static class PendingReplace extends PendingCommand {
        public final FolderId folderId;
        public final MessageId uploadMessageId;
        public final MessageId deleteMessageId;


        public static PendingReplace create(FolderId folderId, MessageId uploadMessageId, MessageId deleteMessageId) {
            return new PendingReplace(folderId, uploadMessageId, deleteMessageId);
        }

        private PendingReplace(FolderId folderId, MessageId uploadMessageId, MessageId deleteMessageId) {
            this.folderId = folderId;
            this.uploadMessageId = uploadMessageId;
            this.deleteMessageId = deleteMessageId;
        }

        @Override
        public String getCommandName() {
            return COMMAND_REPLACE;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingReplace(this, accountId);
        }
    }

    public static class PendingMarkAllAsRead extends PendingCommand {
        public final FolderId folderId;


        public static PendingMarkAllAsRead create(FolderId folderId) {
            return new PendingMarkAllAsRead(folderId);
        }

        private PendingMarkAllAsRead(FolderId folderId) {
            this.folderId = folderId;
        }

        @Override
        public String getCommandName() {
            return COMMAND_MARK_ALL_AS_READ;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingMarkAllAsRead(this, accountId);
        }
    }

    public static class PendingDelete extends PendingCommand {
        public final FolderId folderId;
        public final List<String> uids;


        public static PendingDelete create(FolderId folderId, List<String> uids) {
            requireValidUids(uids);
            return new PendingDelete(folderId, uids);
        }

        private PendingDelete(FolderId folderId, List<String> uids) {
            this.folderId = folderId;
            this.uids = uids;
        }

        @Override
        public String getCommandName() {
            return COMMAND_DELETE;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingDelete(this, accountId);
        }
    }

    public static class PendingExpunge extends PendingCommand {
        public final FolderId folderId;


        public static PendingExpunge create(FolderId folderId) {
            return new PendingExpunge(folderId);
        }

        private PendingExpunge(FolderId folderId) {
            this.folderId = folderId;
        }

        @Override
        public String getCommandName() {
            return COMMAND_EXPUNGE;
        }

        @Override
        public void execute(MessagingController controller, AccountId accountId) throws MessagingException {
            controller.processPendingExpunge(this, accountId);
        }
    }
}
