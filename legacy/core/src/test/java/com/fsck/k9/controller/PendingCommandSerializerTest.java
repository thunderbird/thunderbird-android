package com.fsck.k9.controller;


import java.util.HashMap;

import com.fsck.k9.K9RobolectricTest;
import com.fsck.k9.controller.MessagingControllerCommands.PendingAppend;
import com.fsck.k9.controller.MessagingControllerCommands.PendingCommand;
import com.fsck.k9.controller.MessagingControllerCommands.PendingEmptyTrash;
import com.fsck.k9.controller.MessagingControllerCommands.PendingMoveOrCopy;
import com.fsck.k9.controller.MessagingControllerCommands.PendingReplace;
import net.thunderbird.feature.account.AccountId;
import net.thunderbird.feature.account.AccountIdFactory;
import net.thunderbird.feature.mail.folder.FolderId;
import net.thunderbird.feature.mail.folder.FolderIdFactory;
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory;
import net.thunderbird.feature.mail.message.LegacyMessageIdFactory;
import net.thunderbird.feature.mail.message.MessageId;
import net.thunderbird.feature.mail.message.MessageIdFactory;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;



public class PendingCommandSerializerTest extends K9RobolectricTest {
    static final int DATABASE_ID = 123;
    static final String UID = "uid";
    static final AccountId ACCOUNT_ID = AccountIdFactory.INSTANCE.create();
    static final FolderId SOURCE_FOLDER_ID = LegacyFolderIdFactory.INSTANCE.of(ACCOUNT_ID.getValue(), 42);
    static final FolderId DEST_FOLDER_ID = LegacyFolderIdFactory.INSTANCE.of(ACCOUNT_ID.getValue(), 23);
    static final MessageId UPLOAD_MESSAGE_ID = LegacyMessageIdFactory.INSTANCE.of(ACCOUNT_ID.getValue(), 7);
    static final MessageId DELETE_MESSAGE_ID = LegacyMessageIdFactory.INSTANCE.of(ACCOUNT_ID.getValue(), 8);
    static final HashMap<String, String> UID_MAP = new HashMap<>();
    public static final boolean IS_COPY = true;

    static {
        UID_MAP.put("uid_1", "uid_other_1");
        UID_MAP.put("uid_2", "uid_other_2");
    }


    PendingCommandSerializer pendingCommandSerializer = new PendingCommandSerializer(ACCOUNT_ID);


    @Test
    public void testSerializeDeserialize__withoutArguments() {
        PendingCommand pendingCommand = PendingEmptyTrash.create();

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);
        PendingEmptyTrash unserializedCommand = (PendingEmptyTrash) pendingCommandSerializer.unserialize(
                DATABASE_ID, pendingCommand.getCommandName(), serializedCommand);

        assertEquals(DATABASE_ID, unserializedCommand.databaseId);
    }

    @Test
    public void testSerializeDeserialize__withArguments() {
        PendingCommand pendingCommand = PendingAppend.create(SOURCE_FOLDER_ID, UID);

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);
        PendingAppend unserializedCommand = (PendingAppend) pendingCommandSerializer.unserialize(
                DATABASE_ID, pendingCommand.getCommandName(), serializedCommand);

        assertEquals(DATABASE_ID, unserializedCommand.databaseId);
        assertEquals(SOURCE_FOLDER_ID, unserializedCommand.folderId);
        assertEquals(UID, unserializedCommand.uid);
    }

    @Test
    public void testSerializeDeserialize__withComplexArguments() {
        PendingCommand pendingCommand = PendingMoveOrCopy.create(
                SOURCE_FOLDER_ID, DEST_FOLDER_ID, IS_COPY, UID_MAP);

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);
        PendingMoveOrCopy unserializedCommand = (PendingMoveOrCopy) pendingCommandSerializer.unserialize(
                DATABASE_ID, pendingCommand.getCommandName(), serializedCommand);

        assertEquals(DATABASE_ID, unserializedCommand.databaseId);
        assertEquals(SOURCE_FOLDER_ID, unserializedCommand.srcFolderId);
        assertEquals(DEST_FOLDER_ID, unserializedCommand.destFolderId);
        assertEquals(UID_MAP, unserializedCommand.newUidMap);
    }

    @Test
    public void testSerialize__shouldStoreFolderAsLegacyNumber() {
        PendingCommand pendingCommand = PendingAppend.create(SOURCE_FOLDER_ID, UID);

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);

        assertTrue(serializedCommand, serializedCommand.contains("\"folderId\":42"));
    }

    @Test
    public void testDeserialize__withFolderStoredAsLegacyNumber() {
        String storedCommand = "{\"folderId\":42,\"uid\":\"uid\"}";

        PendingAppend unserializedCommand = (PendingAppend) pendingCommandSerializer.unserialize(
                DATABASE_ID, MessagingControllerCommands.COMMAND_APPEND, storedCommand);

        assertEquals(SOURCE_FOLDER_ID, unserializedCommand.folderId);
        assertEquals(UID, unserializedCommand.uid);
    }

    @Test(expected = RuntimeException.class)
    public void testSerialize__withFolderNotBackedByLegacyStorage__shouldFail() {
        PendingCommand pendingCommand = PendingAppend.create(FolderIdFactory.INSTANCE.create(), UID);

        pendingCommandSerializer.serialize(pendingCommand);
    }

    @Test
    public void testSerializeDeserialize__withMessageIds() {
        PendingCommand pendingCommand = PendingReplace.create(SOURCE_FOLDER_ID, UPLOAD_MESSAGE_ID, DELETE_MESSAGE_ID);

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);
        PendingReplace unserializedCommand = (PendingReplace) pendingCommandSerializer.unserialize(
                DATABASE_ID, pendingCommand.getCommandName(), serializedCommand);

        assertEquals(DATABASE_ID, unserializedCommand.databaseId);
        assertEquals(SOURCE_FOLDER_ID, unserializedCommand.folderId);
        assertEquals(UPLOAD_MESSAGE_ID, unserializedCommand.uploadMessageId);
        assertEquals(DELETE_MESSAGE_ID, unserializedCommand.deleteMessageId);
    }

    @Test
    public void testSerialize__shouldStoreMessagesAsLegacyNumbers() {
        PendingCommand pendingCommand = PendingReplace.create(SOURCE_FOLDER_ID, UPLOAD_MESSAGE_ID, DELETE_MESSAGE_ID);

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);

        assertTrue(serializedCommand, serializedCommand.contains("\"uploadMessageId\":7"));
        assertTrue(serializedCommand, serializedCommand.contains("\"deleteMessageId\":8"));
    }

    @Test
    public void testDeserialize__withMessagesStoredAsLegacyNumbers() {
        String storedCommand = "{\"folderId\":42,\"uploadMessageId\":7,\"deleteMessageId\":8}";

        PendingReplace unserializedCommand = (PendingReplace) pendingCommandSerializer.unserialize(
                DATABASE_ID, MessagingControllerCommands.COMMAND_REPLACE, storedCommand);

        assertEquals(SOURCE_FOLDER_ID, unserializedCommand.folderId);
        assertEquals(UPLOAD_MESSAGE_ID, unserializedCommand.uploadMessageId);
        assertEquals(DELETE_MESSAGE_ID, unserializedCommand.deleteMessageId);
    }

    @Test(expected = RuntimeException.class)
    public void testSerialize__withMessageNotBackedByLegacyStorage__shouldFail() {
        PendingCommand pendingCommand = PendingReplace.create(
                SOURCE_FOLDER_ID, MessageIdFactory.INSTANCE.create(), DELETE_MESSAGE_ID);

        pendingCommandSerializer.serialize(pendingCommand);
    }

    @Test(expected = RuntimeException.class)
    public void testSerialize__withMessageOfAnotherAccount__shouldFail() {
        PendingCommand pendingCommand = PendingReplace.create(
                SOURCE_FOLDER_ID, LegacyMessageIdFactory.INSTANCE.of(AccountIdFactory.INSTANCE.create().getValue(), 7), DELETE_MESSAGE_ID);

        pendingCommandSerializer.serialize(pendingCommand);
    }

    @Test(expected = RuntimeException.class)
    public void testSerialize__withMessageCreatedWithoutAccount__shouldFail() {
        PendingCommand pendingCommand = PendingReplace.create(
                SOURCE_FOLDER_ID, LegacyMessageIdFactory.INSTANCE.of(7), DELETE_MESSAGE_ID);

        pendingCommandSerializer.serialize(pendingCommand);
    }

    @Test
    public void testSerialize__withFolderOfAnotherAccount__shouldFail() {
        AccountId otherAccountId = AccountIdFactory.INSTANCE.create();
        FolderId folderId = LegacyFolderIdFactory.INSTANCE.of(otherAccountId.getValue(), 42);
        PendingCommand pendingCommand = PendingAppend.create(folderId, UID);

        RuntimeException exception = assertThrows(RuntimeException.class,
                () -> pendingCommandSerializer.serialize(pendingCommand));

        assertTrue(exception.getCause() instanceof IllegalArgumentException);
        assertEquals("Folder ID does not belong to this account", exception.getCause().getMessage());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testDeserialize__withUnknownCommandName__shouldFail() {
        PendingCommand pendingCommand = PendingEmptyTrash.create();

        String serializedCommand = pendingCommandSerializer.serialize(pendingCommand);
        pendingCommandSerializer.unserialize(DATABASE_ID,  "BAD_COMMAND_NAME", serializedCommand);
    }

}
