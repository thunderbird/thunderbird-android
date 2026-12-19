package com.fsck.k9.storage.messages

import app.k9mail.legacy.mailstore.CreateFolderInfo
import app.k9mail.legacy.mailstore.FolderMapper
import app.k9mail.legacy.mailstore.MessageMapper
import app.k9mail.legacy.mailstore.MessageStore
import app.k9mail.legacy.mailstore.MoreMessages
import app.k9mail.legacy.mailstore.SaveMessageData
import com.fsck.k9.mail.FolderType
import com.fsck.k9.mail.Header
import com.fsck.k9.mailstore.LockableDatabase
import com.fsck.k9.mailstore.StorageFilesProvider
import com.fsck.k9.message.extractors.BasicPartInfoExtractor
import java.util.Date
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.common.exception.MessagingException
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.feature.account.AccountId
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory
import net.thunderbird.feature.mail.folder.api.FolderDetails
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory
import net.thunderbird.feature.mail.message.LegacyThreadIdFactory
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.ThreadId
import net.thunderbird.feature.mail.message.list.LocalMessageUidPrefixProvider
import net.thunderbird.feature.search.legacy.SearchConditionTreeNode

class K9MessageStore(
    database: LockableDatabase,
    storageFilesProvider: StorageFilesProvider,
    basicPartInfoExtractor: BasicPartInfoExtractor,
    generalSettingsManager: GeneralSettingsManager,
    private val accountId: AccountId,
    localMessageUidPrefixProvider: LocalMessageUidPrefixProvider,
    logger: Logger,
) : MessageStore {
    private val attachmentFileManager = AttachmentFileManager(storageFilesProvider, generalSettingsManager, logger)
    private val threadMessageOperations = ThreadMessageOperations()
    private val saveMessageOperations = SaveMessageOperations(
        lockableDatabase = database,
        attachmentFileManager = attachmentFileManager,
        partInfoExtractor = basicPartInfoExtractor,
        threadMessageOperations = threadMessageOperations,
        accountId = accountId,
        localMessageUidPrefixProvider = localMessageUidPrefixProvider,
    )
    private val copyMessageOperations = CopyMessageOperations(
        lockableDatabase = database,
        attachmentFileManager = attachmentFileManager,
        threadMessageOperations = threadMessageOperations,
        accountId = accountId,
        localMessageUidPrefixProvider = localMessageUidPrefixProvider,
    )
    private val moveMessageOperations = MoveMessageOperations(
        database = database,
        threadMessageOperations = threadMessageOperations,
        accountId = accountId,
        localMessageUidPrefixProvider = localMessageUidPrefixProvider,
        logger = logger,
    )
    private val flagMessageOperations = FlagMessageOperations(database)
    private val updateMessageOperations = UpdateMessageOperations(database)
    private val retrieveMessageOperations = RetrieveMessageOperations(database, localMessageUidPrefixProvider)
    private val retrieveMessageListOperations = RetrieveMessageListOperations(database, accountId)
    private val deleteMessageOperations = DeleteMessageOperations(database, attachmentFileManager)
    private val createFolderOperations = CreateFolderOperations(database, accountId)
    private val retrieveFolderOperations = RetrieveFolderOperations(database, accountId)
    private val checkFolderOperations = CheckFolderOperations(database)
    private val updateFolderOperations = UpdateFolderOperations(database, accountId)
    private val deleteFolderOperations = DeleteFolderOperations(database, attachmentFileManager)
    private val keyValueStoreOperations = KeyValueStoreOperations(database)
    private val databaseOperations = DatabaseOperations(database, storageFilesProvider, logger)

    override fun saveRemoteMessage(folderId: FolderId, messageServerId: String, messageData: SaveMessageData) {
        saveMessageOperations.saveRemoteMessage(folderId.toLegacyId(), messageServerId, messageData)
    }

    override fun saveLocalMessage(
        folderId: FolderId,
        messageData: SaveMessageData,
        existingMessageId: MessageId?,
    ): MessageId {
        val legacyMessageId = saveMessageOperations.saveLocalMessage(
            folderId.toLegacyId(),
            messageData,
            existingMessageId?.toLegacyId(),
        )
        return LegacyMessageIdFactory.of(accountId.value, legacyMessageId)
    }

    override fun copyMessage(messageId: MessageId, destinationFolderId: FolderId): MessageId {
        val legacyMessageId = copyMessageOperations.copyMessage(
            messageId.toLegacyId(),
            destinationFolderId.toLegacyId(),
        )
        return LegacyMessageIdFactory.of(accountId.value, legacyMessageId)
    }

    override fun moveMessage(messageId: MessageId, destinationFolderId: FolderId): MessageId {
        val legacyMessageId = moveMessageOperations.moveMessage(
            messageId.toLegacyId(),
            destinationFolderId.toLegacyId(),
        )
        return LegacyMessageIdFactory.of(accountId.value, legacyMessageId)
    }

    override fun setFlag(messageIds: Collection<MessageId>, flag: Flag, set: Boolean) {
        flagMessageOperations.setFlag(messageIds.map { it.toLegacyId() }, flag, set)
    }

    override fun setMessageFlag(folderId: FolderId, messageServerId: String, flag: Flag, set: Boolean) {
        flagMessageOperations.setMessageFlag(folderId.toLegacyId(), messageServerId, flag, set)
    }

    override fun setNewMessageState(folderId: FolderId, messageServerId: String, newMessage: Boolean) {
        updateMessageOperations.setNewMessageState(folderId.toLegacyId(), messageServerId, newMessage)
    }

    override fun clearNewMessageState() {
        updateMessageOperations.clearNewMessageState()
    }

    override fun getMessageServerId(messageId: MessageId): String? {
        return retrieveMessageOperations.getMessageServerId(messageId.toLegacyId())
    }

    override fun getMessageServerIds(messageIds: Collection<MessageId>): Map<MessageId, String> {
        return retrieveMessageOperations.getMessageServerIds(messageIds.map { it.toLegacyId() })
            .mapKeys { (legacyMessageId, _) -> LegacyMessageIdFactory.of(accountId.value, legacyMessageId) }
    }

    override fun getMessageServerIds(folderId: FolderId): Set<String> {
        return retrieveMessageOperations.getMessageServerIds(folderId.toLegacyId())
    }

    override fun isMessagePresent(folderId: FolderId, messageServerId: String): Boolean {
        return retrieveMessageOperations.isMessagePresent(folderId.toLegacyId(), messageServerId)
    }

    override fun getMessageId(folderId: FolderId, messageServerId: String): MessageId? {
        return retrieveMessageOperations.getMessageId(folderId.toLegacyId(), messageServerId)
            ?.let { legacyMessageId -> LegacyMessageIdFactory.of(accountId.value, legacyMessageId) }
    }

    override fun getMessageFlags(folderId: FolderId, messageServerId: String): Set<Flag> {
        return retrieveMessageOperations.getMessageFlags(folderId.toLegacyId(), messageServerId)
    }

    override fun getAllMessagesAndEffectiveDates(folderId: FolderId): Map<String, Long?> {
        return retrieveMessageOperations.getAllMessagesAndEffectiveDates(folderId.toLegacyId())
    }

    override fun <T> getMessages(
        selection: String,
        selectionArgs: Array<String>,
        sortOrder: String,
        messageMapper: MessageMapper<out T?>,
    ): List<T> {
        return retrieveMessageListOperations.getMessages(selection, selectionArgs, sortOrder, messageMapper)
    }

    override fun <T> getThreadedMessages(
        selection: String,
        selectionArgs: Array<String>,
        sortOrder: String,
        messageMapper: MessageMapper<out T?>,
    ): List<T> {
        return retrieveMessageListOperations.getThreadedMessages(selection, selectionArgs, sortOrder, messageMapper)
    }

    override fun <T> getThread(threadId: ThreadId, sortOrder: String, messageMapper: MessageMapper<out T?>): List<T> {
        return retrieveMessageListOperations.getThread(threadId.toLegacyId(), sortOrder, messageMapper)
    }

    override fun getOldestMessageDate(folderId: FolderId): Date? {
        return retrieveMessageOperations.getOldestMessageDate(folderId.toLegacyId())
    }

    override fun getHeaders(folderId: FolderId, messageServerId: String): List<Header> {
        return retrieveMessageOperations.getHeaders(folderId.toLegacyId(), messageServerId)
    }

    override fun getHeaders(folderId: FolderId, messageServerId: String, headerNames: Set<String>): List<Header> {
        return retrieveMessageOperations.getHeaders(folderId.toLegacyId(), messageServerId, headerNames)
    }

    override fun destroyMessages(folderId: FolderId, messageServerIds: Collection<String>) {
        deleteMessageOperations.destroyMessages(folderId.toLegacyId(), messageServerIds)
    }

    @Throws(MessagingException::class)
    override fun createFolders(folders: List<CreateFolderInfo>): Set<FolderId> =
        createFolderOperations.createFolders(folders).mapTo(mutableSetOf()) { legacyFolderId ->
            LegacyFolderIdFactory.of(accountId.value, legacyFolderId)
        }

    override fun <T> getFolder(folderId: FolderId, mapper: FolderMapper<T>): T? {
        return retrieveFolderOperations.getFolder(folderId.toLegacyId(), mapper)
    }

    override fun <T> getFolder(folderServerId: String, mapper: FolderMapper<T>): T? {
        return retrieveFolderOperations.getFolder(folderServerId, mapper)
    }

    override fun <T> getFolders(excludeLocalOnly: Boolean, mapper: FolderMapper<T>): List<T> {
        return retrieveFolderOperations.getFolders(excludeLocalOnly, mapper)
    }

    override fun <T> getDisplayFolders(
        includeHiddenFolders: Boolean,
        outboxFolderId: FolderId?,
        mapper: FolderMapper<T>,
    ): List<T> {
        return retrieveFolderOperations.getDisplayFolders(includeHiddenFolders, outboxFolderId?.toLegacyId(), mapper)
    }

    override fun getFolderId(folderServerId: String): FolderId? {
        return retrieveFolderOperations.getFolderId(folderServerId)?.let { legacyFolderId ->
            LegacyFolderIdFactory.of(accountId.value, legacyFolderId)
        }
    }

    override fun getFolderServerId(folderId: FolderId): String? {
        return retrieveFolderOperations.getFolderServerId(folderId.toLegacyId())
    }

    override fun getMessageCount(folderId: FolderId): Int {
        return retrieveFolderOperations.getMessageCount(folderId.toLegacyId())
    }

    override fun getUnreadMessageCount(folderId: FolderId): Int {
        return retrieveFolderOperations.getUnreadMessageCount(folderId.toLegacyId())
    }

    override fun getUnreadMessageCount(conditions: SearchConditionTreeNode?): Int {
        return retrieveFolderOperations.getUnreadMessageCount(conditions)
    }

    override fun getStarredMessageCount(conditions: SearchConditionTreeNode?): Int {
        return retrieveFolderOperations.getStarredMessageCount(conditions)
    }

    override fun getSize(): Long {
        return databaseOperations.getSize()
    }

    override fun changeFolder(folderServerId: String, name: String, type: FolderType) {
        updateFolderOperations.changeFolder(folderServerId, name, type)
    }

    override fun updateFolderSettings(folderDetails: FolderDetails) {
        updateFolderOperations.updateFolderSettings(folderDetails)
    }

    override fun setVisible(folderId: FolderId, visible: Boolean) {
        updateFolderOperations.setVisible(folderId.toLegacyId(), visible)
    }

    override fun setSyncEnabled(folderId: FolderId, enable: Boolean) {
        updateFolderOperations.setSyncEnabled(folderId.toLegacyId(), enable)
    }

    override fun setPushEnabled(folderId: FolderId, enable: Boolean) {
        updateFolderOperations.setPushEnabled(folderId.toLegacyId(), enable)
    }

    override fun setNotificationsEnabled(folderId: FolderId, enable: Boolean) {
        updateFolderOperations.setNotificationsEnabled(folderId.toLegacyId(), enable)
    }

    override fun hasMoreMessages(folderId: FolderId): MoreMessages {
        return retrieveFolderOperations.hasMoreMessages(folderId.toLegacyId())
    }

    override fun setMoreMessages(folderId: FolderId, moreMessages: MoreMessages) {
        updateFolderOperations.setMoreMessages(folderId.toLegacyId(), moreMessages)
    }

    override fun setLastChecked(folderId: FolderId, timestamp: Long) {
        updateFolderOperations.setLastChecked(folderId.toLegacyId(), timestamp)
    }

    override fun setStatus(folderId: FolderId, status: String?) {
        updateFolderOperations.setStatus(folderId.toLegacyId(), status)
    }

    override fun setVisibleLimit(folderId: FolderId, visibleLimit: Int) {
        updateFolderOperations.setVisibleLimit(folderId.toLegacyId(), visibleLimit)
    }

    override fun setPushDisabled() {
        updateFolderOperations.setPushDisabled()
    }

    override fun hasPushEnabledFolder(): Boolean {
        return checkFolderOperations.hasPushEnabledFolder()
    }

    override fun deleteFolders(folderServerIds: List<String>) {
        deleteFolderOperations.deleteFolders(folderServerIds)
    }

    override fun getExtraString(name: String): String? {
        return keyValueStoreOperations.getExtraString(name)
    }

    override fun setExtraString(name: String, value: String) {
        keyValueStoreOperations.setExtraString(name, value)
    }

    override fun getExtraNumber(name: String): Long? {
        return keyValueStoreOperations.getExtraNumber(name)
    }

    override fun setExtraNumber(name: String, value: Long) {
        keyValueStoreOperations.setExtraNumber(name, value)
    }

    override fun getFolderExtraString(folderId: FolderId, name: String): String? {
        return keyValueStoreOperations.getFolderExtraString(folderId.toLegacyId(), name)
    }

    override fun setFolderExtraString(folderId: FolderId, name: String, value: String?) {
        return keyValueStoreOperations.setFolderExtraString(folderId.toLegacyId(), name, value)
    }

    override fun getFolderExtraNumber(folderId: FolderId, name: String): Long? {
        return keyValueStoreOperations.getFolderExtraNumber(folderId.toLegacyId(), name)
    }

    override fun setFolderExtraNumber(folderId: FolderId, name: String, value: Long) {
        return keyValueStoreOperations.setFolderExtraNumber(folderId.toLegacyId(), name, value)
    }

    override fun compact() {
        return databaseOperations.compact()
    }

    private fun FolderId.toLegacyId(): Long {
        require(LegacyFolderIdFactory.isLegacy(this)) { "Folder ID is not backed by legacy storage" }
        require(LegacyFolderIdFactory.belongsToAccount(this, accountId.value)) {
            "Folder ID does not belong to this account"
        }
        return LegacyFolderIdFactory.toLegacyId(this)
    }

    private fun MessageId.toLegacyId(): Long {
        require(LegacyMessageIdFactory.isLegacy(this)) { "Message ID is not backed by legacy storage" }
        require(LegacyMessageIdFactory.belongsToAccount(this, accountId.value)) {
            "Message ID does not belong to this account"
        }
        return LegacyMessageIdFactory.toLegacyId(this)
    }

    private fun ThreadId.toLegacyId(): Long {
        require(LegacyThreadIdFactory.isLegacy(this)) { "Thread ID is not backed by legacy storage" }
        require(LegacyThreadIdFactory.belongsToAccount(this, accountId.value)) {
            "Thread ID does not belong to this account"
        }
        return LegacyThreadIdFactory.toLegacyId(this)
    }
}
