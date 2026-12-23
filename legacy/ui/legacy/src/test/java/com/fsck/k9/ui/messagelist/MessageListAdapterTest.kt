package com.fsck.k9.ui.messagelist

import android.content.Context
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Composable
import androidx.core.view.isGone
import androidx.core.view.isVisible
import assertk.Assert
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotEqualTo
import assertk.assertions.support.expected
import app.k9mail.core.ui.legacy.theme2.common.R as ThemeR
import com.fsck.k9.FontSizes
import com.fsck.k9.FontSizes.Companion.FONT_DEFAULT
import com.fsck.k9.FontSizes.Companion.LARGE
import com.fsck.k9.contacts.ContactPictureLoader
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.AuthType
import com.fsck.k9.mail.ConnectionSecurity
import com.fsck.k9.mail.ServerSettings
import com.fsck.k9.ui.R
import com.fsck.k9.ui.messagelist.item.MessageViewHolderColors
import com.google.android.material.textview.MaterialTextView
import kotlinx.datetime.LocalDate
import net.thunderbird.core.android.account.Identity
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.testing.RobolectricTest
import net.thunderbird.core.featureflag.FeatureFlagKey
import net.thunderbird.core.featureflag.FeatureFlagProvider
import net.thunderbird.core.featureflag.FeatureFlagResult
import net.thunderbird.core.preference.display.visualSettings.message.list.MessageListDateTimeFormat
import net.thunderbird.core.preference.display.visualSettings.message.list.UiDensity
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.account.AccountIdFactory
import net.thunderbird.feature.account.storage.profile.AvatarDto
import net.thunderbird.feature.account.storage.profile.AvatarTypeDto
import net.thunderbird.feature.account.storage.profile.ProfileDto
import net.thunderbird.feature.mail.folder.FolderId
import net.thunderbird.feature.mail.folder.FolderIdFactory
import net.thunderbird.feature.mail.message.MessageId
import net.thunderbird.feature.mail.message.MessageIdFactory
import org.junit.Test
import org.mockito.kotlin.mock
import org.robolectric.Robolectric

private val SOME_ACCOUNT_ID = AccountIdFactory.of("6b84207b-25de-4dab-97c3-953bbf03fec6")
private const val FIRST_LINE_DEFAULT_FONT_SIZE = 16f
private const val SECOND_LINE_DEFAULT_FONT_SIZE = 14f
private const val PREVIEW_DEFAULT_FONT_SIZE = 14f
private const val DATE_DEFAULT_FONT_SIZE = 12f

private val DATE_TIME_FORMAT = MessageListDateTimeFormat.Contextual

class MessageListAdapterTest : RobolectricTest() {
    val activity = Robolectric.buildActivity(AppCompatActivity::class.java).create().get()
    val context: Context = ContextThemeWrapper(activity, ThemeR.style.Theme2_Main_Light_Common)

    val contactsPictureLoader: ContactPictureLoader = mock()
    val listItemListener: MessageListItemActionListener = mock()

    @Test
    fun withShowAccountIndicator_shouldShowAccountIndicator() {
        val adapter = createAdapter(showAccountIndicator = true)

        val view = adapter.createAndBindView()

        assertThat(view.accountIndicatorView).isVisible()
    }

    @Test
    fun `selectMessage should only select the given message when another message has the same row id`() {
        // Arrange
        val testSubject = createAdapter()
        val message = createMessageListItem(uniqueId = 42L)
        val otherMessage = createMessageListItem(uniqueId = 42L)
        testSubject.viewItems = listOf(MessageListViewItem.Message(message), MessageListViewItem.Message(otherMessage))

        // Act
        testSubject.selectMessage(message)

        // Assert
        assertThat(testSubject.selectedMessages).containsExactly(message)
        assertThat(testSubject.isSelected(otherMessage)).isFalse()
    }

    @Test
    fun `selectAll should select all messages when messages have the same row id`() {
        // Arrange
        val testSubject = createAdapter()
        val message = createMessageListItem(uniqueId = 42L)
        val otherMessage = createMessageListItem(uniqueId = 42L)
        testSubject.viewItems = listOf(MessageListViewItem.Message(message), MessageListViewItem.Message(otherMessage))

        // Act
        testSubject.selectAll()

        // Assert
        assertThat(testSubject.selectedMessages).containsExactlyInAnyOrder(message, otherMessage)
    }

    @Test
    fun `selectMessage should only select the given message when a message of another account has the same id`() {
        // Arrange
        val testSubject = createAdapter()
        val messageId = MessageIdFactory.create()
        val message = createMessageListItem(messageId = messageId)
        val otherAccount = createLegacyAccount().copy(id = AccountIdFactory.create())
        val otherMessage = createMessageListItem(account = otherAccount, messageId = messageId)
        testSubject.viewItems = listOf(MessageListViewItem.Message(message), MessageListViewItem.Message(otherMessage))

        // Act
        testSubject.selectMessage(message)

        // Assert
        assertThat(testSubject.selectedMessages).containsExactly(message)
        assertThat(testSubject.isSelected(otherMessage)).isFalse()
    }

    @Test
    fun withoutShowAccountIndicator_shouldHideAccountIndicator() {
        val adapter = createAdapter(showAccountIndicator = false)

        val view = adapter.createAndBindView()

        assertThat(view.accountIndicatorView).isGone()
    }

    @Test
    fun withoutStars_shouldHideStarView() {
        val adapter = createAdapter(stars = false)

        val view = adapter.createAndBindView()

        assertThat(view.starView).isGone()
    }

    @Test
    fun withStars_shouldShowStarView() {
        val adapter = createAdapter(stars = true)

        val view = adapter.createAndBindView()

        assertThat(view.starView).isVisible()
    }

    @Test
    fun withStarsAndStarredMessage_shouldSetStarViewToSelected() {
        val adapter = createAdapter(stars = true)
        val messageListItem = createMessageListItem(isStarred = true)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.starView).isSelected()
    }

    @Test
    fun withStarsAndUnstarredMessage_shouldNotSetStarViewToSelected() {
        val adapter = createAdapter(stars = true)
        val messageListItem = createMessageListItem(isStarred = false)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.starView).isNotSelected()
    }

    @Test
    fun withoutShowContactPicture_shouldHideContactPictureView() {
        val adapter = createAdapter(showContactPicture = false)

        val view = adapter.createAndBindView()

        assertThat(view.contactPictureContainerView).isGone()
    }

    @Test
    fun withShowContactPicture_shouldShowContactPictureView() {
        val adapter = createAdapter(showContactPicture = true)

        val view = adapter.createAndBindView()

        assertThat(view.contactPictureContainerView).isVisible()
    }

    @Test
    fun withThreadCountOne_shouldHideThreadCountView() {
        val adapter = createAdapter()
        val messageListItem = createMessageListItem(threadCount = 1)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.threadCountView).isGone()
    }

    @Test
    fun withThreadCountGreaterOne_shouldShowThreadCountViewWithExpectedValue() {
        val adapter = createAdapter()
        val messageListItem = createMessageListItem(threadCount = 13)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.threadCountView).isVisible()
        assertThat(view.threadCountView.textString).isEqualTo("13")
    }

    @Test
    fun withoutSenderAboveSubject_shouldShowSubjectInFirstLine() {
        val adapter = createAdapter(senderAboveSubject = false)
        val messageListItem = createMessageListItem(subject = "Subject")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.firstLineView.textString).isEqualTo("Subject")
    }

    @Test
    fun withSenderAboveSubject_shouldShowDisplayNameInFirstLine() {
        val adapter = createAdapter(senderAboveSubject = true)
        val messageListItem = createMessageListItem(displayName = "Display Name")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.firstLineView.textString).isEqualTo("Display Name")
    }

    @Test
    fun withoutSenderAboveSubjectAndZeroPreviewLines_shouldShowDisplayNameInSecondLine() {
        val adapter = createAdapter(senderAboveSubject = false, previewLines = 0)
        val messageListItem = createMessageListItem(displayName = "Display Name")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.secondLineView.textString).isEqualTo("Display Name")
    }

    @Test
    fun withoutSenderAboveSubjectAndPreviewLines_shouldShowDisplayNameInSecondLineAndPreviewBelow() {
        val adapter = createAdapter(senderAboveSubject = false, previewLines = 1)
        val messageListItem = createMessageListItem(displayName = "Display Name", previewText = "Preview")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.secondLineView.textString).isEqualTo("Display Name")
        assertThat(view.previewView).isVisible()
        assertThat(view.previewView.textString).isEqualTo("Preview")
    }

    @Test
    fun withSenderAboveSubjectAndZeroPreviewLines_shouldShowSubjectInSecondLine() {
        val adapter = createAdapter(senderAboveSubject = true, previewLines = 0)
        val messageListItem = createMessageListItem(subject = "Subject")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.secondLineView.textString).isEqualTo("Subject")
    }

    @Test
    fun withSenderAboveSubjectAndPreviewLines_shouldShowSubjectInSecondLineAndPreviewBelow() {
        val adapter = createAdapter(senderAboveSubject = true, previewLines = 1)
        val messageListItem = createMessageListItem(subject = "Subject", previewText = "Preview")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.secondLineView.textString).isEqualTo("Subject")
        assertThat(view.previewView).isVisible()
        assertThat(view.previewView.textString).isEqualTo("Preview")
    }

    @Test
    fun withMissingSubject_shouldDisplayNoSubjectIndicator() {
        val adapter = createAdapter(senderAboveSubject = false)
        val messageListItem = createMessageListItem(subject = null)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.firstLineView.textString).isMissingSubjectText()
    }

    @Test
    fun withEmptySubject_shouldDisplayNoSubjectIndicator() {
        val adapter = createAdapter(senderAboveSubject = false)
        val messageListItem = createMessageListItem(subject = "")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.firstLineView.textString).isMissingSubjectText()
    }

    @Test
    fun withoutAttachments_shouldHideAttachmentCountView() {
        val adapter = createAdapter()
        val messageListItem = createMessageListItem(hasAttachments = false)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.attachmentCountView).isGone()
    }

    @Test
    fun withAttachments_shouldShowAttachmentCountView() {
        val adapter = createAdapter()
        val messageListItem = createMessageListItem(hasAttachments = true)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.attachmentCountView).isVisible()
    }

    @Test
    fun withoutSenderAboveSubjectAndDefaultFontSize_shouldNotSetTextSizeOfFirstLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(subject = FONT_DEFAULT),
            senderAboveSubject = false,
        )

        val view = adapter.createAndBindView()

        assertThat(view.firstLineView.textSize).isEqualTo(FIRST_LINE_DEFAULT_FONT_SIZE)
    }

    @Test
    fun withoutSenderAboveSubjectAndNonDefaultFontSize_shouldSetTextSizeOfFirstLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(subject = LARGE),
            senderAboveSubject = false,
        )

        val view = adapter.createAndBindView()

        assertThat(view.firstLineView.textSize).isEqualTo(22f)
    }

    @Test
    fun withSenderAboveSubjectAndDefaultFontSize_shouldNotSetTextSizeOfFirstLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(sender = FONT_DEFAULT),
            senderAboveSubject = true,
        )

        val view = adapter.createAndBindView()

        assertThat(view.firstLineView.textSize).isEqualTo(FIRST_LINE_DEFAULT_FONT_SIZE)
    }

    @Test
    fun withSenderAboveSubjectAndNonDefaultFontSize_shouldSetTextSizeOfFirstLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(sender = LARGE),
            senderAboveSubject = true,
        )

        val view = adapter.createAndBindView()

        assertThat(view.firstLineView.textSize).isEqualTo(22f)
    }

    @Test
    fun withoutSenderAboveSubjectAndDefaultFontSize_shouldNotSetTextSizeOfSecondLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(sender = FONT_DEFAULT),
            senderAboveSubject = false,
        )

        val view = adapter.createAndBindView()

        assertThat(view.secondLineView.textSize).isEqualTo(SECOND_LINE_DEFAULT_FONT_SIZE)
    }

    @Test
    fun withoutSenderAboveSubjectAndNonDefaultFontSize_shouldSetTextSizeOfSecondLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(sender = LARGE),
            senderAboveSubject = false,
        )

        val view = adapter.createAndBindView()

        assertThat(view.secondLineView.textSize).isEqualTo(22f)
    }

    @Test
    fun withSenderAboveSubjectAndDefaultFontSize_shouldNotSetTextSizeOfSecondLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(subject = FONT_DEFAULT),
            senderAboveSubject = true,
        )

        val view = adapter.createAndBindView()

        assertThat(view.secondLineView.textSize).isEqualTo(SECOND_LINE_DEFAULT_FONT_SIZE)
    }

    @Test
    fun withSenderAboveSubjectAndNonDefaultFontSize_shouldSetTextSizeOfSecondLineView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(subject = LARGE),
            senderAboveSubject = true,
        )

        val view = adapter.createAndBindView()

        assertThat(view.secondLineView.textSize).isEqualTo(22f)
    }

    @Test
    fun dateWithDefaultFontSize_shouldNotSetTextSizeOfDateView() {
        val adapter = createAdapter(fontSizes = createFontSizes(date = FONT_DEFAULT))

        val view = adapter.createAndBindView()

        assertThat(view.dateView.textSize).isEqualTo(DATE_DEFAULT_FONT_SIZE)
    }

    @Test
    fun dateWithNonDefaultFontSize_shouldSetTextSizeOfDateView() {
        val adapter = createAdapter(fontSizes = createFontSizes(date = LARGE))

        val view = adapter.createAndBindView()

        assertThat(view.dateView.textSize).isEqualTo(22f)
    }

    @Test
    fun previewWithDefaultFontSize_shouldNotSetTextSizeOfPreviewView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(preview = FONT_DEFAULT),
            previewLines = 1,
        )

        val view = adapter.createAndBindView()

        assertThat(view.previewView.textSize).isEqualTo(PREVIEW_DEFAULT_FONT_SIZE)
    }

    @Test
    fun previewWithNonDefaultFontSize_shouldSetTextSizeOfPreviewView() {
        val adapter = createAdapter(
            fontSizes = createFontSizes(preview = LARGE),
            previewLines = 1,
        )

        val view = adapter.createAndBindView()

        assertThat(view.previewView.textSize).isEqualTo(22f)
    }

    @Test
    fun withZeroPreviewLines_shouldHidePreviewView() {
        val adapter = createAdapter(previewLines = 0)
        val messageListItem = createMessageListItem(previewText = "Preview")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.previewView).isGone()
    }

    @Test
    fun withEmptyPreviewText_shouldHidePreviewView() {
        val adapter = createAdapter(previewLines = 2)
        val messageListItem = createMessageListItem(previewText = "")

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.previewView).isGone()
    }

    @Test
    fun unreadMessage_shouldHaveDifferentBackgroundThanReadMessage() {
        val colors = MessageViewHolderColors.resolveColors(context.theme)

        assertThat(colors.unreadBackground).isNotEqualTo(colors.regularBackground)
        assertThat(colors.unreadBackground).isNotEqualTo(colors.readBackground)
    }

    @Test
    fun selectingMessage_shouldNotAddPaddingToItemView() {
        val adapter = createAdapter()
        val messageListItem = createMessageListItem()
        adapter.viewItems = listOf(MessageListViewItem.Message(messageListItem))
        adapter.selectMessage(messageListItem)

        val view = adapter.createAndBindView(messageListItem)

        assertThat(view.paddingLeft).isEqualTo(0)
        assertThat(view.paddingTop).isEqualTo(0)
    }

    @Test
    fun `message list items should have different types and unique ids`() {
        // Arrange
        val testSubject = createAdapter()
        val message = createMessageListItem(uniqueId = 1L)

        // Act
        testSubject.viewItems = buildMessageListViewItems(listOf(message)) {
            MessageListSection(key = LocalDate(2026, 12, 22), title = "Today")
        }

        // Assert
        assertThat(testSubject.itemCount).isEqualTo(2)
        assertThat(testSubject.getItemViewType(0)).isNotEqualTo(testSubject.getItemViewType(1))
        assertThat(testSubject.getItemId(0)).isNotEqualTo(testSubject.getItemId(1))
    }

    @Test
    fun `section header should display title`() {
        // Arrange
        val testSubject = createAdapter()
        testSubject.viewItems = buildMessageListViewItems(listOf(createMessageListItem())) {
            MessageListSection(key = LocalDate(2026, 12, 22), title = "Today")
        }

        // Act
        val holder = testSubject.onCreateViewHolder(LinearLayout(context), testSubject.getItemViewType(0))
        testSubject.onBindViewHolder(holder, 0)

        // Assert
        assertThat(holder.itemView.findViewById<MaterialTextView>(R.id.section_title).textString).isEqualTo("Today")
    }

    @Test
    fun `messages should be grouped into sections`() {
        // Arrange
        val today = MessageListSection(key = LocalDate(2026, 12, 22), title = "Today")
        val yesterday = MessageListSection(key = LocalDate(2026, 12, 21), title = "Yesterday")
        val sections = mapOf(1L to today, 2L to today, 3L to today, 4L to yesterday, 5L to today)
        val messages = sections.keys.map { createMessageListItem(uniqueId = it) }

        // Act
        val result = buildMessageListViewItems(messages) { sections[it.uniqueId] }

        // Assert
        assertThat(result).isEqualTo(
            listOf(
                MessageListViewItem.SectionHeader(today.key, occurrence = 0, title = "Today"),
                MessageListViewItem.Message(messages[0], MessageListItemPosition.First),
                MessageListViewItem.Message(messages[1], MessageListItemPosition.Middle),
                MessageListViewItem.Message(messages[2], MessageListItemPosition.Last),
                MessageListViewItem.SectionHeader(yesterday.key, occurrence = 0, title = "Yesterday"),
                MessageListViewItem.Message(messages[3], MessageListItemPosition.Single),
                MessageListViewItem.SectionHeader(today.key, occurrence = 1, title = "Today"),
                MessageListViewItem.Message(messages[4], MessageListItemPosition.Single),
            ),
        )
        assertThat(result.map { it.toString() }.toSet().size).isEqualTo(result.size)
    }

    @Test
    fun `messages without section should be displayed as one stack without header`() {
        val messages = listOf(createMessageListItem(uniqueId = 1L), createMessageListItem(uniqueId = 2L))

        val result = buildMessageListViewItems(messages) { null }

        assertThat(result).isEqualTo(
            listOf(
                MessageListViewItem.Message(messages[0], MessageListItemPosition.First),
                MessageListViewItem.Message(messages[1], MessageListItemPosition.Last),
            ),
        )
    }

    fun createFontSizes(
        subject: Int = FONT_DEFAULT,
        sender: Int = FONT_DEFAULT,
        preview: Int = FONT_DEFAULT,
        date: Int = FONT_DEFAULT,
    ): FontSizes {
        return FontSizes().apply {
            messageListSubject = subject
            messageListSender = sender
            messageListPreview = preview
            messageListDate = date
        }
    }

    fun createAdapter(
        fontSizes: FontSizes = createFontSizes(),
        previewLines: Int = 0,
        stars: Boolean = true,
        senderAboveSubject: Boolean = false,
        showContactPicture: Boolean = true,
        showingThreadedList: Boolean = true,
        backGroundAsReadIndicator: Boolean = false,
        showAccountIndicator: Boolean = false,
        density: UiDensity = UiDensity.Default,
        dateTimeFormat: MessageListDateTimeFormat = DATE_TIME_FORMAT,
    ): MessageListAdapter {
        val appearance = MessageListAppearance(
            fontSizes,
            previewLines,
            stars,
            senderAboveSubject,
            showContactPicture,
            showingThreadedList,
            backGroundAsReadIndicator,
            showAccountIndicator,
            density,
            dateTimeFormat = dateTimeFormat,
        )

        return MessageListAdapter(
            theme = context.theme,
            res = context.resources,
            layoutInflater = LayoutInflater.from(context),
            contactsPictureLoader = contactsPictureLoader,
            listItemListener = listItemListener,
            appearance = { appearance },
            themeProvider = FakeFeatureThemeProvider(),
            featureFlagProvider = FakeFeatureFlagProvider(),
            avatarMonogramCreator = mock(),
            contactRepository = mock(),
            formatDate = { "12:34" },
        )
    }

    fun createMessageListItem(
        account: LegacyAccount = createLegacyAccount(),
        subject: String? = "irrelevant",
        threadCount: Int = 0,
        messageDate: Long = 0L,
        internalDate: Long = 0L,
        displayName: CharSequence = "irrelevant",
        displayAddress: Address? = Address.parse("irrelevant@domain.example").first(),
        displayDateTime: String = "12:34",
        previewText: String = "irrelevant",
        isMessageEncrypted: Boolean = false,
        isRead: Boolean = false,
        isStarred: Boolean = false,
        isAnswered: Boolean = false,
        isForwarded: Boolean = false,
        hasAttachments: Boolean = false,
        uniqueId: Long = 0L,
        folderId: FolderId = FolderIdFactory.create(),
        messageUid: String = "irrelevant",
        messageId: MessageId = MessageIdFactory.create(),
        threadRoot: Long = 0L,
    ): MessageListItem {
        return MessageListItem(
            account,
            subject,
            threadCount,
            messageDate,
            internalDate,
            displayName,
            displayAddress,
            displayDateTime,
            previewText,
            isMessageEncrypted,
            isRead,
            isStarred,
            isAnswered,
            isForwarded,
            hasAttachments,
            uniqueId,
            folderId,
            messageUid,
            messageId,
            threadRoot,
            contactColor = -1,
        )
    }

    private fun createLegacyAccount(): LegacyAccount {
        return LegacyAccount(
            id = SOME_ACCOUNT_ID,
            name = "irrelevant",
            email = "irrelevant@example.com",
            profile = createProfile(),
            incomingServerSettings = createServerSettings(),
            outgoingServerSettings = createServerSettings(),
            identities = listOf(
                Identity(
                    description = null,
                    name = "irrelevant",
                    email = "irrelevant@example.com",
                ),
            ),
        )
    }

    private fun createProfile(): ProfileDto {
        return ProfileDto(
            id = SOME_ACCOUNT_ID,
            name = "irrelevant",
            color = 0xFF00FF,
            avatar = AvatarDto(
                accountId = SOME_ACCOUNT_ID,
                avatarType = AvatarTypeDto.MONOGRAM,
                avatarMonogram = "ab",
                avatarImageUri = null,
                avatarIconName = null,
            ),
        )
    }

    private fun createServerSettings(): ServerSettings {
        return ServerSettings(
            type = "imap",
            host = "irrelevant",
            port = 993,
            connectionSecurity = ConnectionSecurity.SSL_TLS_REQUIRED,
            authenticationType = AuthType.PLAIN,
            username = "irrelevant",
            password = "irrelevant",
            clientCertificateAlias = null,
        )
    }

    fun MessageListAdapter.createAndBindView(item: MessageListItem = createMessageListItem()): View {
        viewItems = listOf(MessageListViewItem.Message(item))
        val holder = onCreateViewHolder(LinearLayout(context), 0)
        onBindViewHolder(holder, 0)
        return holder.itemView
    }

    val View.accountIndicatorView: View get() = findViewById(R.id.account_color_chip)
    val View.starView: View get() = findViewById(R.id.star)
    val View.contactPictureContainerView: View get() = findViewById(R.id.contact_picture_click_area)
    val View.threadCountView: MaterialTextView get() = findViewById(R.id.thread_count)
    val View.firstLineView: MaterialTextView get() = findViewById(R.id.subject)
    val View.secondLineView: MaterialTextView get() = findViewById(R.id.preview)
    val View.previewView: MaterialTextView get() = findViewById(R.id.preview_text)
    val View.attachmentCountView: View get() = findViewById(R.id.attachment)
    val View.dateView: MaterialTextView get() = findViewById(R.id.date)

    private fun Assert<View>.isVisible() = given { actual ->
        if (!actual.isVisible) {
            expected("View to be visible ($actual)")
        }
    }

    private fun Assert<View>.isGone() = given { actual ->
        if (!actual.isGone) {
            expected("View to be gone ($actual)")
        }
    }

    private fun Assert<View>.isSelected() = given { actual ->
        if (!actual.isSelected) {
            expected("View to be selected ($actual)")
        }
    }

    private fun Assert<View>.isNotSelected() = given { actual ->
        if (actual.isSelected) {
            expected("View to not be selected ($actual)")
        }
    }

    private fun Assert<CharSequence>.isMissingSubjectText() {
        isEqualTo(context.getString(R.string.general_no_subject))
    }

    private val MaterialTextView.textString: String
        get() = text.toString()

    private class FakeFeatureThemeProvider : FeatureThemeProvider {
        @Composable
        override fun WithTheme(content: @Composable (() -> Unit)) {
            content()
        }

        @Composable
        override fun WithTheme(
            darkTheme: Boolean,
            content: @Composable (() -> Unit),
        ) {
            content()
        }
    }

    private class FakeFeatureFlagProvider : FeatureFlagProvider {
        // Disabled as the test is primarily concerned with the XML based UI
        override fun provide(key: FeatureFlagKey): FeatureFlagResult = FeatureFlagResult.Disabled
    }
}
