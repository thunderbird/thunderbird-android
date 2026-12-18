package com.fsck.k9.ui.messageview

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.IntentSender.SendIntentException
import android.net.Uri
import android.os.Bundle
import android.os.Parcelable
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.setFragmentResultListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import app.k9mail.core.ui.legacy.designsystem.atom.icon.Icons
import app.k9mail.legacy.message.controller.MessageReference
import com.eygraber.uri.toKmpUri
import com.fsck.k9.activity.MessageCompose
import com.fsck.k9.activity.MessageLoaderHelper
import com.fsck.k9.activity.MessageLoaderHelper.MessageLoaderCallbacks
import com.fsck.k9.activity.MessageLoaderHelperFactory
import com.fsck.k9.activity.compose.MessageActions
import com.fsck.k9.controller.MessagingController
import com.fsck.k9.fragment.AttachmentDownloadDialogFragment
import com.fsck.k9.fragment.ConfirmationDialogFragment
import com.fsck.k9.fragment.ConfirmationDialogFragment.ConfirmationDialogFragmentListener
import com.fsck.k9.helper.HttpsUnsubscribeUri
import com.fsck.k9.helper.MailtoUnsubscribeUri
import com.fsck.k9.helper.UnsubscribeUri
import com.fsck.k9.mail.Message
import com.fsck.k9.mail.Part
import com.fsck.k9.mailstore.AttachmentViewInfo
import com.fsck.k9.mailstore.LocalMessage
import com.fsck.k9.mailstore.MessageViewInfo
import com.fsck.k9.provider.RawMessageProvider
import com.fsck.k9.ui.R
import com.fsck.k9.ui.base.extensions.withArguments
import com.fsck.k9.ui.choosefolder.ChooseFolderActivity
import com.fsck.k9.ui.choosefolder.ChooseFolderResultContract
import com.fsck.k9.ui.helper.SizeFormatter
import com.fsck.k9.ui.messagedetails.MessageDetailsFragment
import com.fsck.k9.ui.messagesource.MessageSourceActivity
import com.fsck.k9.ui.messageview.MessageCryptoPresenter.MessageCryptoMvpView
import com.fsck.k9.ui.settings.account.AccountSettingsActivity
import com.fsck.k9.ui.share.ShareIntentBuilder
import java.util.Locale
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.core.android.account.LegacyAccountManager
import net.thunderbird.core.android.common.activity.CreateDocumentResultContract
import net.thunderbird.core.common.mail.Flag
import net.thunderbird.core.common.provider.AppNameProvider
import net.thunderbird.core.featureflag.FeatureFlagProvider
import net.thunderbird.core.featureflag.keys.GeneratedFeatureFlagKey
import net.thunderbird.core.preference.GeneralSettingsManager
import net.thunderbird.core.preference.interaction.InteractionSettings
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.core.ui.theme.api.Theme
import net.thunderbird.core.ui.theme.manager.ThemeManager
import net.thunderbird.feature.mail.folder.api.OutboxFolderManager
import net.thunderbird.feature.mail.message.export.MessageExporter
import net.thunderbird.feature.mail.message.export.MessageFileNameSuggester
import net.thunderbird.feature.mail.message.reader.api.R as MessageReaderR
import net.thunderbird.feature.mail.message.reader.api.domain.ReplyAction
import net.thunderbird.feature.mail.message.reader.api.strategy.ReplyActionStrategy
import net.thunderbird.feature.mail.message.reader.api.ui.MessageReaderViewContract
import net.thunderbird.feature.mail.message.reader.api.ui.MessageReaderViewContract.Effect
import net.thunderbird.feature.mail.message.reader.api.ui.MessageReaderViewContract.Event
import net.thunderbird.feature.mail.message.reader.api.ui.bridge.MessageReaderBottomSheet
import org.koin.android.ext.android.inject
import net.zzr.thunderbird.translate.api.TranslationManagerApi
import net.zzr.thunderbird.translate.ui.TranslationSettingsActivity
import kotlinx.coroutines.Job
import net.zzr.thunderbird.translate.api.EngineConfig
import net.zzr.thunderbird.translate.ui.TranslationPanel
import net.zzr.thunderbird.translate.ui.TranslationPanelState
import net.zzr.thunderbird.translate.ui.TranslationPanelStatus
import net.zzr.thunderbird.translate.internal.InlineTranslationHtml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.compose.koinInject
import org.openintents.openpgp.util.OpenPgpIntentStarter

private const val TAG = "MessageViewFragment"

@Suppress("LargeClass", "TooManyFunctions")
class MessageViewFragment :
    Fragment(),
    ConfirmationDialogFragmentListener,
    AttachmentDisplayController,
    AttachmentViewCallback {

    private val themeManager: ThemeManager by inject()
    private val themeProvider: FeatureThemeProvider by inject()
    private val messageLoaderHelperFactory: MessageLoaderHelperFactory by inject()
    private val accountManager: LegacyAccountManager by inject()
    private val lastSelectedFolderStore: LastSelectedFolderStore by inject()
    private val messagingController: MessagingController by inject()
    private val attachmentLoadingController: AttachmentLoadingController by inject()
    private val shareIntentBuilder: ShareIntentBuilder by inject()
    private val generalSettingsManager: GeneralSettingsManager by inject()
    private val outboxFolderManager: OutboxFolderManager by inject()
    private val featureFlagProvider: FeatureFlagProvider by inject()
    private val appNameProvider: AppNameProvider by inject()
    private val messageReaderViewModel: MessageReaderViewContract.ViewModel<Part> by viewModel()
    private val logger: Logger by inject()
    private val translationManager: TranslationManagerApi by inject()
    private val replyAllStrategy: ReplyActionStrategy<LegacyAccount, Message> by inject()

    private val createDocumentLauncher: ActivityResultLauncher<CreateDocumentResultContract.Input> =
        registerForActivityResult(CreateDocumentResultContract()) { documentUri ->
            onCreateDocumentResult(documentUri)
        }
    private val openDocumentTreeLauncher: ActivityResultLauncher<Uri?> =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { directoryUri ->
            onOpenDocumentTreeResult(directoryUri)
        }
    private val chooseFolderForCopyLauncher: ActivityResultLauncher<ChooseFolderResultContract.Input> =
        registerForActivityResult(ChooseFolderResultContract(ChooseFolderActivity.Action.COPY)) { result ->
            onChooseFolderCopyResult(result)
        }
    private val chooseFolderForMoveLauncher: ActivityResultLauncher<ChooseFolderResultContract.Input> =
        registerForActivityResult(ChooseFolderResultContract(ChooseFolderActivity.Action.MOVE)) { result ->
            onChooseFolderMoveResult(result)
        }

    private lateinit var messageTopView: MessageTopView

    private var message: LocalMessage? = null
    private lateinit var messageLoaderHelper: MessageLoaderHelper
    private lateinit var messageCryptoPresenter: MessageCryptoPresenter
    private var showProgressThreshold: Long? = null
    private var mMessageViewInfo: MessageViewInfo? = null
    private var preferredUnsubscribeUri: UnsubscribeUri? = null

    private val messageExporter: MessageExporter by inject()

    private val fileNameSuggester: MessageFileNameSuggester by inject()

    /**
     * Used to temporarily store the destination folder for refile operations if a confirmation
     * dialog is shown.
     */
    private var destinationFolderId: Long? = null
    private lateinit var fragmentListener: MessageViewFragmentListener

    private lateinit var account: LegacyAccount
    lateinit var messageReference: MessageReference
    private var showAccountIndicator: Boolean = true

    private var currentAttachmentViewInfo: AttachmentViewInfo? = null
    private var isDeleteMenuItemDisabled: Boolean = false
    private var wasMessageMarkedAsOpened: Boolean = false

    // Tracks whether the current Create Document flow is for exporting EML (and not for attachments)
    private var pendingEmlExport: Boolean = false

    private var isActive: Boolean = false

    private val attachmentListBottomSheetState = MutableStateFlow(persistentListOf<AttachmentListItemModel>())

    private val interactionSettings: InteractionSettings
        get() = generalSettingsManager.getConfig().interaction

    override fun onAttach(context: Context) {
        super.onAttach(context)

        fragmentListener = try {
            activity as MessageViewFragmentListener
        } catch (_: ClassCastException) {
            throw ClassCastException("This fragment must be attached to a MessageViewFragmentListener")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Hide the toolbar menu when first creating this fragment. The menu will be set to visible once this fragment
        // becomes the active page of the view pager in MessageViewContainerFragment.
        if (savedInstanceState == null) {
            setMenuVisibility(false)
        }

        messageReference = MessageReference.parse(arguments?.getString(ARG_REFERENCE))
            ?: error("Invalid argument '$ARG_REFERENCE'")

        showAccountIndicator = arguments?.getBoolean(ARG_SHOW_ACCOUNT_INDICATOR)
            ?: error("Missing argument: '$ARG_SHOW_ACCOUNT_INDICATOR'")

        if (savedInstanceState != null) {
            wasMessageMarkedAsOpened = savedInstanceState.getBoolean(STATE_WAS_MESSAGE_MARKED_AS_OPENED)
            isActive = savedInstanceState.getBoolean(STATE_IS_ACTIVE)
        }

        messageCryptoPresenter = MessageCryptoPresenter(messageCryptoMvpView, logger)
        messageLoaderHelper = messageLoaderHelperFactory.createForMessageView(
            context = requireContext().applicationContext,
            loaderManager = loaderManager,
            fragmentManager = parentFragmentManager,
            callback = messageLoaderCallbacks,
        )

        setFragmentResultListener(MessageDetailsFragment.FRAGMENT_RESULT_KEY, ::onMessageDetailsResult)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val messageViewThemeResourceId = themeManager.messageViewThemeResourceId
        val themedContext = ContextThemeWrapper(inflater.context, messageViewThemeResourceId)
        val layoutInflater = LayoutInflater.from(themedContext)

        val view = layoutInflater.inflate(R.layout.message, container, false)
        messageTopView = view.findViewById(R.id.message_view)

        initializeMessageTopView(messageTopView)

        return view
    }

    private fun initializeMessageTopView(messageTopView: MessageTopView) {
        messageTopView.setShowAccountIndicator(showAccountIndicator)

        val sizeFormatter = SizeFormatter(resources)
        val composeView = messageTopView.findViewById<ComposeView>(R.id.bottom_sheet_compose_view)
        composeView.apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                themeProvider.WithTheme {
                    val attachments by attachmentListBottomSheetState.collectAsState()
                    val (stateHolder, dispatch) = messageReaderViewModel.observe { effect ->
                        when (effect) {
                            Effect.TriggerOnReplyAllListener -> onReplyAll()
                            Effect.TriggerOnReplyListener -> onReply(forceReplyAction = true)
                        }
                    }
                    val state by stateHolder
                    val messageReaderBottomSheetContent = koinInject<MessageReaderBottomSheet>()

                    when {
                        attachments.isNotEmpty() -> {
                            AttachmentListModalBottomSheet(
                                attachments = attachments,
                                sizeFormatter = sizeFormatter,
                                onDismissRequest = {
                                    attachmentListBottomSheetState.update { persistentListOf() }
                                },
                                onAttachmentClick = { attachment ->
                                    attachmentListBottomSheetState.update { persistentListOf() }
                                    onViewAttachment(attachment)
                                },
                                onSaveClick = { attachment ->
                                    onSaveAttachment(attachment)
                                },
                                onSaveAllClick = { onSaveAllAttachments() },
                            )
                        }

                        state.showReaderActionsBottomSheet -> messageReaderBottomSheetContent.Content(
                            actions = state.messageReaderActions,
                            onClick = { action -> dispatch(Event.OnMessageReaderBottomSheetActionClick(action)) },
                            onDismiss = { dispatch(Event.CloseMessageReaderBottomSheet()) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        messageTopView.setAttachmentCallback(this)
        messageTopView.setMessageReaderViewModel(messageReaderViewModel)
        messageTopView.setMessageCryptoPresenter(messageCryptoPresenter)

        messageTopView.setOnToggleFlagClickListener {
            onToggleFlagged()
        }

        messageTopView.setMessageHeaderClickListener(messageHeaderClickListener)

        messageTopView.setOnDownloadButtonClickListener {
            onDownloadButtonClicked()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val menuHost: MenuHost = requireActivity()
        menuHost.addMenuProvider(
            object : MenuProvider {
                override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
                    if (!isActive) return
                    menuInflater.inflate(R.menu.message_view_option_menu, menu)
                }

                override fun onPrepareMenu(menu: Menu) {
                    if (!isActive) return
                    prepareMenu(menu)
                }

                override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
                    if (!isActive) return false
                    return selectMenuItem(menuItem)
                }
            },
            viewLifecycleOwner,
            Lifecycle.State.RESUMED,
        )

        loadMessage(messageReference)
    }

    private fun loadMessage(messageReference: MessageReference) {
        logger.debug(tag = TAG) { "MessageViewFragment displaying message $messageReference" }

        account = accountManager.findById(messageReference.accountId)
            ?: error("Account ${messageReference.accountId} not found")

        messageLoaderHelper.asyncStartOrResumeLoadingMessage(messageReference, null)

        invalidateMenu()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_WAS_MESSAGE_MARKED_AS_OPENED, wasMessageMarkedAsOpened)
        outState.putBoolean(STATE_IS_ACTIVE, isActive)
    }

    override fun setMenuVisibility(menuVisible: Boolean) {
        isActive = menuVisible

        super.setMenuVisibility(menuVisible)

        if (menuVisible) {
            messageLoaderHelper.resumeCryptoOperationIfNecessary()
        } else {
            // When the menu is hidden, the message associated with this fragment is no longer active. If the user
            // returns to it, we want to mark the message as opened again.
            wasMessageMarkedAsOpened = false
        }
    }

    override fun onResume() {
        super.onResume()
        markMessageAsOpened()
        messageCryptoPresenter.onResume()
    }

    override fun onDestroy() {
        super.onDestroy()

        if (requireActivity().isChangingConfigurations) {
            messageLoaderHelper.onDestroyChangingConfigurations()
        } else {
            messageLoaderHelper.onDestroy()
        }
    }

    @Suppress("LongMethod")
    private fun prepareMenu(menu: Menu) {
        menu.findItem(R.id.delete).apply {
            isVisible = generalSettingsManager.getConfig()
                .display.visualSettings.isMessageViewDeleteActionVisible
            isEnabled = !isDeleteMenuItemDisabled
        }

        val showToggleUnread = !isOutbox
        menu.findItem(R.id.toggle_unread).isVisible = showToggleUnread

        if (showToggleUnread) {
            // Set title of menu item to toggle the read state of the currently displayed message
            if (isMessageRead) {
                menu.findItem(R.id.toggle_unread).setTitle(R.string.mark_as_unread_action)
            } else {
                menu.findItem(R.id.toggle_unread).setTitle(R.string.mark_as_read_action)
            }

            val drawableId = if (isMessageRead) {
                Icons.Outlined.MarkEmailUnread
            } else {
                Icons.Outlined.MarkEmailRead
            }

            val drawable = ContextCompat.getDrawable(requireContext(), drawableId)
            menu.findItem(R.id.toggle_unread).icon = drawable
        }

        if (isMoveCapable) {
            val canMessageBeArchived = canMessageBeArchived()
            val canMessageBeMovedToSpam = canMessageBeMovedToSpam()
            menu.findItem(R.id.move).isVisible =
                generalSettingsManager.getConfig().display.visualSettings.isMessageViewMoveActionVisible

            menu.findItem(R.id.archive).isVisible =
                canMessageBeArchived &&
                    generalSettingsManager.getConfig()
                        .display
                        .visualSettings
                        .isMessageViewArchiveActionVisible

            menu.findItem(R.id.spam).isVisible =
                canMessageBeMovedToSpam &&
                    generalSettingsManager.getConfig()
                        .display
                        .visualSettings
                        .isMessageViewSpamActionVisible

            menu.findItem(R.id.refile_move).isVisible = true
            menu.findItem(R.id.refile_archive).isVisible = canMessageBeArchived
            menu.findItem(R.id.refile_spam).isVisible = canMessageBeMovedToSpam

            menu.findItem(R.id.refile).isVisible = true
        } else {
            menu.findItem(R.id.move).isVisible = false
            menu.findItem(R.id.archive).isVisible = false
            menu.findItem(R.id.spam).isVisible = false

            menu.findItem(R.id.refile).isVisible = false
        }

        menu.findItem(R.id.set_format_plain).isVisible = !isRenderPlainFormat()
        menu.findItem(R.id.set_format_html).isVisible = isRenderPlainFormat()

        if (isCopyCapable) {
            menu.findItem(R.id.copy).isVisible = generalSettingsManager.getConfig()
                .display.visualSettings.isMessageViewCopyActionVisible
            menu.findItem(R.id.refile_copy).isVisible = true
        } else {
            menu.findItem(R.id.copy).isVisible = false
            menu.findItem(R.id.refile_copy).isVisible = false
        }

        menu.findItem(R.id.move_to_drafts).isVisible = isOutbox
        menu.findItem(R.id.unsubscribe).isVisible = canMessageBeUnsubscribed()
        menu.findItem(R.id.show_headers).isVisible = true
        menu.findItem(R.id.export_eml).isVisible =
            featureFlagProvider.provide(GeneratedFeatureFlagKey.MESSAGE_VIEW_ACTION_EXPORT_EML).isEnabled()
        menu.findItem(R.id.print)?.isVisible = true
        menu.findItem(R.id.view_compose).isVisible = true

        val toggleTheme = menu.findItem(R.id.toggle_message_view_theme)
        if (generalSettingsManager.getConfig().display.coreSettings.fixedMessageViewTheme) {
            toggleTheme.isVisible = false
        } else {
            // Set title of menu item to switch to dark/light theme
            if (themeManager.messageViewTheme === Theme.DARK) {
                toggleTheme.setTitle(R.string.message_view_theme_action_light)
            } else {
                toggleTheme.setTitle(R.string.message_view_theme_action_dark)
            }
            toggleTheme.isVisible = true
        }
    }

    @Suppress("CyclomaticComplexMethod", "ReturnCount")
    private fun selectMenuItem(item: MenuItem): Boolean {
        if (message == null) return false

        when (item.itemId) {
            R.id.toggle_message_view_theme -> onToggleTheme()
            R.id.delete -> onDelete()
            R.id.reply -> onReply()
            R.id.reply_all -> onReplyAll()
            R.id.forward -> onForward()
            R.id.forward_as_attachment -> onForwardAsAttachment()
            R.id.edit_as_new_message -> onEditAsNewMessage()
            R.id.share -> onSendAlternate()
            R.id.toggle_unread -> onToggleRead()
            R.id.archive, R.id.refile_archive -> onArchive()
            R.id.spam, R.id.refile_spam -> onSpam()
            R.id.move, R.id.refile_move -> onMove()
            R.id.copy, R.id.refile_copy -> onCopy()
            R.id.move_to_drafts -> onMoveToDrafts()
            R.id.unsubscribe -> onUnsubscribe()
            R.id.show_headers -> onShowHeaders()
            R.id.print -> {
                printMessage()
                return true
            }

            R.id.export_eml -> if (
                featureFlagProvider.provide(GeneratedFeatureFlagKey.MESSAGE_VIEW_ACTION_EXPORT_EML).isEnabled()
            ) {
                onExportEml()
            } else {
                return true
            }

            R.id.set_format_plain -> onDisplayPlainText()
            R.id.set_format_html -> onDisplayHTML()
            R.id.view_compose -> MessageActions.actionCompose(requireActivity(), account.id)
            R.id.translate_to_chinese -> onTranslateToChinese()
            else -> return false
        }

        return true
    }


    // ---- Thunderbird Translate: manual translation, result shown below the original body ----
    private val translationPanelState = MutableStateFlow(TranslationPanelState())
    private var translationJob: Job? = null
    private var translationForceRefreshNext = false

    /** Engine chosen via "更换引擎" for the current message; null = automatic primary + fallback. */
    private var translationChosenEngineId: String? = null

    /** Rendered HTML with translations inserted under paragraphs. Display only. */
    private var translationInlineHtml: String? = null
    private var translationInlineMessageId: String? = null

    private fun onTranslateToChinese() {
        val info = mMessageViewInfo
        if (info == null) {
            Toast.makeText(requireContext(), R.string.translate_to_chinese_action, Toast.LENGTH_SHORT).show()
            return
        }
        bindTranslationPanel()
        translationChosenEngineId = null
        if (translationManager.getPrimaryEngineChoice() == null) {
            translationPanelState.value = TranslationPanelState(
                status = TranslationPanelStatus.NEEDS_CONFIGURATION,
            )
            return
        }
        startTranslationWithConsent(forceRefresh = false)
    }

    private fun translationBody(): String {
        val info = mMessageViewInfo ?: return ""
        return info.textPlainFormatted?.takeIf { it.isNotBlank() } ?: info.text.orEmpty()
    }

    private fun enginesNeedingConsent(): List<EngineConfig> {
        val engines = translationManager.listEngines()
        val chosenId = translationChosenEngineId
        if (chosenId != null) {
            // Explicit engine: only that engine receives the body, so only its notice applies.
            return engines.filter { it.id == chosenId }
                .filterNot { translationManager.privacyAcceptedFor(it.id) }
        }
        val choice = translationManager.getPrimaryEngineChoice() ?: return emptyList()
        val primary = engines.firstOrNull { it.kind.name == choice.name }
        val fallbackId = translationManager.getFallbackEngineId()
        val fallback = fallbackId?.let { id -> engines.firstOrNull { it.id == id } }
        return listOfNotNull(primary, fallback)
            .distinctBy { it.id }
            .filterNot { translationManager.privacyAcceptedFor(it.id) }
    }

    private fun startTranslationWithConsent(forceRefresh: Boolean) {
        translationForceRefreshNext = forceRefresh
        val pending = enginesNeedingConsent()
        if (pending.isNotEmpty()) {
            translationPanelState.value = TranslationPanelState(
                status = TranslationPanelStatus.AWAITING_CONSENT,
                consentEngineIds = pending.map { it.id },
                consentEngineNames = pending.map { it.displayName },
            )
            return
        }
        runTranslation(forceRefresh)
    }

    private fun runTranslation(forceRefresh: Boolean) {
        val body = translationBody()
        if (body.isBlank()) {
            translationPanelState.value = TranslationPanelState(
                status = TranslationPanelStatus.FAILED,
                errorMessage = getString(net.zzr.thunderbird.translate.R.string.tt_empty_body),
                selectedEngineId = translationChosenEngineId,
                engineChoices = translationEngineChoices(),
            )
            return
        }
        val stableId = messageReference.toIdentityString()
        val chosenEngineId = translationChosenEngineId
        translationJob?.cancel()
        clearInlineTranslationDisplay()
        translationPanelState.value = TranslationPanelState(status = TranslationPanelStatus.LOADING)
        val sourceHtml = messageTopView.displayedSourceHtml()
        translationJob = viewLifecycleOwner.lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                translateForInlineDisplay(
                    fallbackBody = body,
                    sourceHtml = sourceHtml,
                    stableId = stableId,
                    forceRefresh = forceRefresh,
                    engineId = chosenEngineId,
                )
            }
            // Do not show a result that belongs to a different message.
            if (stableId != messageReference.toIdentityString()) return@launch
            val choices = withContext(Dispatchers.IO) { translationManager.listEngines() }
            if (stableId != messageReference.toIdentityString() || chosenEngineId != translationChosenEngineId) return@launch
            outcome.fold(
                onSuccess = { built ->
                    translationInlineHtml = built.inlineHtml
                    translationInlineMessageId = stableId
                    translationPanelState.value = built.panel.copy(
                        selectedEngineId = chosenEngineId,
                        engineChoices = choices,
                    )
                    applyInlineTranslationDisplay()
                },
                onFailure = { err ->
                    clearInlineTranslationDisplay()
                    translationPanelState.value = TranslationPanelState(
                        status = TranslationPanelStatus.FAILED,
                        errorMessage = err.message ?: err.toString(),
                        selectedEngineId = chosenEngineId,
                        engineChoices = choices,
                    )
                },
            )
        }
    }

    private data class InlineBuild(
        val panel: TranslationPanelState,
        val inlineHtml: String?,
    )

    private suspend fun translateForInlineDisplay(
        fallbackBody: String,
        sourceHtml: String?,
        stableId: String,
        forceRefresh: Boolean,
        engineId: String?,
    ): Result<InlineBuild> {
        val plan = sourceHtml?.let { InlineTranslationHtml.plan(it) }
        val paragraphs = plan?.paragraphs.orEmpty()
        if (plan == null || paragraphs.isEmpty()) {
            val result = translationManager.translateEmailBody(
                fallbackBody,
                messageStableId = stableId,
                forceRefresh = forceRefresh,
                engineId = engineId,
            )
            return result.map { InlineBuild(TranslationPanelState.fromResult(it), null) }
        }
        val joined = plan.sourceText()
        val whole = translationManager.translateEmailBody(
            joined,
            messageStableId = stableId,
            forceRefresh = forceRefresh,
            engineId = engineId,
        )
        val wholeResult = whole.getOrElse { return Result.failure(it) }
        val split = InlineTranslationHtml.splitTranslated(wholeResult.translatedText)
        val pieces = if (split.size == paragraphs.size) {
            split
        } else {
            val each = ArrayList<String>(paragraphs.size)
            var fallbackUsed = wholeResult.usedFallback
            var fallbackReason = wholeResult.fallbackReason
            for (paragraph in paragraphs) {
                val one = translationManager.translateEmailBody(
                    paragraph.text,
                    messageStableId = stableId,
                    forceRefresh = forceRefresh,
                    engineId = engineId,
                ).getOrElse { return Result.failure(it) }
                each += one.translatedText.trim()
                if (one.usedFallback) {
                    fallbackUsed = true
                    fallbackReason = one.fallbackReason ?: fallbackReason
                }
            }
            val panel = TranslationPanelState.fromResult(wholeResult).copy(
                translatedText = each.joinToString("\n\n"),
                usedFallback = fallbackUsed,
                fallbackReason = fallbackReason,
            )
            return Result.success(InlineBuild(panel, plan.render(each)))
        }
        val panel = TranslationPanelState.fromResult(wholeResult).copy(
            translatedText = pieces.joinToString("\n\n"),
        )
        return Result.success(InlineBuild(panel, plan.render(pieces)))
    }

    private fun applyInlineTranslationDisplay() {
        val html = translationInlineHtml ?: return
        val state = translationPanelState.value
        val success = state.status == TranslationPanelStatus.SUCCESS || state.status == TranslationPanelStatus.CACHE_HIT
        if (!success || state.collapsed) {
            messageTopView.clearInlineTranslation()
            return
        }
        if (translationInlineMessageId != messageReference.toIdentityString()) {
            messageTopView.clearInlineTranslation()
            return
        }
        messageTopView.showInlineTranslation(html)
    }

    private fun clearInlineTranslationDisplay() {
        translationInlineHtml = null
        translationInlineMessageId = null
        if (::messageTopView.isInitialized) {
            messageTopView.clearInlineTranslation()
        }
    }

    private fun cancelTranslation() {
        translationJob?.cancel()
        translationJob = null
        clearInlineTranslationDisplay()
        translationPanelState.value = TranslationPanelState(
            status = TranslationPanelStatus.CANCELLED,
            selectedEngineId = translationChosenEngineId,
            engineChoices = translationEngineChoices(),
        )
    }

    /** Configured engines for the panel's "更换引擎" chooser; empty if the settings cannot be read. */
    private fun translationEngineChoices(): List<EngineConfig> =
        runCatching { translationManager.listEngines() }.getOrDefault(emptyList())

    private fun changeTranslationEngine(engineId: String?) {
        translationJob?.cancel()
        translationChosenEngineId = engineId
        startTranslationWithConsent(forceRefresh = false)
    }

    private fun bindTranslationPanel() {
        val panel = view?.findViewById<ComposeView>(R.id.translation_panel) ?: return
        if (panel.getTag(R.id.translation_panel) == true) return
        panel.setTag(R.id.translation_panel, true)
        panel.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        panel.setContent {
            themeProvider.WithTheme {
                val state by translationPanelState.collectAsState()
                TranslationPanel(
                    state = state,
                    onCopy = {},
                    onRetry = { startTranslationWithConsent(forceRefresh = true) },
                    onToggleCollapse = {
                        translationPanelState.update { it.copy(collapsed = !it.collapsed) }
                        applyInlineTranslationDisplay()
                    },
                    onCancel = { cancelTranslation() },
                    onAcceptConsent = {
                        translationPanelState.value.consentEngineIds.forEach { translationManager.acceptPrivacy(it) }
                        runTranslation(translationForceRefreshNext)
                    },
                    onDeclineConsent = {
                        translationPanelState.value = TranslationPanelState()
                    },
                    onOpenSettings = {
                        startActivity(Intent(requireActivity(), TranslationSettingsActivity::class.java))
                    },
                    onChangeEngine = { engineId -> changeTranslationEngine(engineId) },
                )
            }
        }
    }

    private fun printMessage() {
        val messageViewInfo = mMessageViewInfo ?: return
        MessagePrinter(
            context = requireContext(),
            appName = appNameProvider.appName,
            noSubjectText = getString(R.string.general_no_subject),
        ).print(messageViewInfo)
    }

    private fun onShowHeaders() {
        val launchIntent = MessageSourceActivity.createLaunchIntent(requireActivity(), messageReference)
        startActivity(launchIntent)
    }

    private fun onToggleTheme() {
        themeManager.toggleMessageViewTheme()
        ActivityCompat.recreate(requireActivity())
    }

    private fun showMessage(messageViewInfo: MessageViewInfo) {
        hideKeyboard()

        val handledByCryptoPresenter = messageCryptoPresenter.maybeHandleShowMessage(
            messageTopView,
            account,
            messageViewInfo,
        )

        if (!handledByCryptoPresenter) {
            messageTopView.showMessage(account, messageViewInfo)

            if (account.isOpenPgpProviderConfigured()) {
                messageTopView.messageHeaderView.setCryptoStatusDisabled()
            } else {
                messageTopView.messageHeaderView.hideCryptoStatus()
            }
        }

        if (messageViewInfo.subject != null) {
            displaySubject(messageViewInfo.subject)
        }
    }

    private fun hideKeyboard() {
        val activity = activity ?: return

        val inputMethodManager = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        val decorView = activity.window.decorView
        inputMethodManager.hideSoftInputFromWindow(decorView.applicationWindowToken, 0)
    }

    private fun displayHeaderForLoadingMessage(message: LocalMessage) {
        val showStar = !isOutbox
        messageTopView.setHeaders(message, account, showStar)

        if (account.isOpenPgpProviderConfigured()) {
            messageTopView.messageHeaderView.setCryptoStatusLoading()
        }

        displaySubject(message.subject)
        invalidateMenu()
    }

    private fun displaySubject(subject: String) {
        val displaySubject = subject.ifEmpty { getString(R.string.general_no_subject) }
        messageTopView.setSubject(displaySubject)
    }

    private val messageHeaderClickListener = object : MessageHeaderClickListener {
        override fun onParticipantsContainerClick() {
            val messageDetailsFragment = MessageDetailsFragment.create(messageReference)
            messageDetailsFragment.cryptoResult = messageCryptoPresenter.cryptoResultAnnotation
            messageDetailsFragment.show(parentFragmentManager, "message_details")
        }

        override fun onMenuItemClick(itemId: Int) {
            when (itemId) {
                R.id.reply -> onReply()
                R.id.reply_all -> onReplyAll()
                R.id.forward -> onForward()
                R.id.forward_as_attachment -> onForwardAsAttachment()
                R.id.edit_as_new_message -> onEditAsNewMessage()
                R.id.share -> onSendAlternate()
                else -> error("Missing handler for reply menu item $itemId")
            }
        }

        override fun onViewAllAttachmentsClick() {
            showAttachmentListBottomSheet()
        }
    }

    private fun showAttachmentListBottomSheet() {
        val messageViewInfo = mMessageViewInfo ?: return

        val nonInlineAttachments = messageViewInfo.attachments
            ?.filter { !it.inlineAttachment }
            ?.map { AttachmentListItemModel(attachment = it, isLocked = false) }
            .orEmpty()

        val extraNonInlineAttachments = messageViewInfo.extraAttachments
            ?.filter { !it.inlineAttachment }
            ?.map { AttachmentListItemModel(attachment = it, isLocked = true) }
            .orEmpty()

        val allAttachments = nonInlineAttachments + extraNonInlineAttachments
        if (allAttachments.isEmpty()) return

        attachmentListBottomSheetState.update { allAttachments.toPersistentList() }
    }

    private fun onDownloadButtonClicked() {
        messageTopView.disableDownloadButton()
        messageLoaderHelper.downloadCompleteMessage()
    }

    /**
     * Called from UI thread when user select Delete
     */
    fun onDelete() {
        val message = checkNotNull(message)

        if (interactionSettings.isConfirmDelete ||
            interactionSettings.isConfirmDeleteStarred &&
            message.isSet(Flag.FLAGGED)
        ) {
            showDialog(R.id.dialog_confirm_delete)
        } else {
            delete()
        }
    }

    private fun onDisplayPlainText() {
        messageTopView.renderPlainFormat = true
        mMessageViewInfo?.let { showMessage(it) }
    }

    private fun onDisplayHTML() {
        messageTopView.renderPlainFormat = false
        mMessageViewInfo?.let { showMessage(it) }
    }

    private fun isRenderPlainFormat(): Boolean {
        return messageTopView.renderPlainFormat
    }

    private fun delete() {
        disableDeleteMenuItem()

        fragmentListener.performNavigationAfterMessageRemoval()

        messagingController.deleteMessage(messageReference)
    }

    private fun disableDeleteMenuItem() {
        isDeleteMenuItemDisabled = true
        invalidateMenu()
    }

    private fun onRefile(destinationFolderId: Long?) {
        if (destinationFolderId == null || !messagingController.isMoveCapable(account.id)) {
            return
        }

        if (!messagingController.isMoveCapable(messageReference)) {
            Toast.makeText(activity, R.string.move_copy_cannot_copy_unsynced_message, Toast.LENGTH_LONG).show()
            return
        }

        if (destinationFolderId == account.spamFolderId && interactionSettings.isConfirmSpam) {
            this.destinationFolderId = destinationFolderId
            showDialog(R.id.dialog_confirm_spam)
        } else {
            refileMessage(destinationFolderId)
        }
    }

    private fun refileMessage(destinationFolderId: Long) {
        fragmentListener.performNavigationAfterMessageRemoval()

        val sourceFolderId = messageReference.folderId
        messagingController.moveMessage(account.id, sourceFolderId, messageReference, destinationFolderId)
    }

    fun onReply(forceReplyAction: Boolean = false) {
        val message = this.message ?: return

        val additionalActions = replyAllStrategy.getReplyActions(account, message).additionalActions
        if (!forceReplyAction && ReplyAction.REPLY_ALL in additionalActions) {
            messageReaderViewModel.event(Event.OpenMessageReaderBottomSheet())
        } else {
            fragmentListener.onReply(
                messageReference = message.makeMessageReference(),
                decryptionResultForReply = messageCryptoPresenter.decryptionResultForReply,
            )
        }
    }

    fun onReplyAll() {
        val message = checkNotNull(this.message)

        fragmentListener.onReplyAll(
            messageReference = message.makeMessageReference(),
            decryptionResultForReply = messageCryptoPresenter.decryptionResultForReply,
        )
    }

    fun onForward() {
        val message = checkNotNull(this.message)

        fragmentListener.onForward(
            messageReference = message.makeMessageReference(),
            decryptionResultForReply = messageCryptoPresenter.decryptionResultForReply,
        )
    }

    private fun onForwardAsAttachment() {
        val message = checkNotNull(this.message)

        fragmentListener.onForwardAsAttachment(
            messageReference = message.makeMessageReference(),
            decryptionResultForReply = messageCryptoPresenter.decryptionResultForReply,
        )
    }

    private fun onEditAsNewMessage() {
        val message = checkNotNull(this.message)

        fragmentListener.onEditAsNewMessage(message.makeMessageReference())
    }

    fun onMove() {
        check(messagingController.isMoveCapable(account.id))
        checkNotNull(message)

        if (!messagingController.isMoveCapable(messageReference)) {
            Toast.makeText(activity, R.string.move_copy_cannot_copy_unsynced_message, Toast.LENGTH_LONG).show()
            return
        }

        chooseFolderForMoveLauncher.launch(
            input = ChooseFolderResultContract.Input(
                accountId = account.id,
                currentFolderId = messageReference.folderId,
                scrollToFolderId = lastSelectedFolderStore.get(account.id),
                messageReference = messageReference,
            ),
        )
    }

    fun onCopy() {
        check(messagingController.isCopyCapable(account.id))
        checkNotNull(message)

        if (!messagingController.isCopyCapable(messageReference)) {
            Toast.makeText(activity, R.string.move_copy_cannot_copy_unsynced_message, Toast.LENGTH_LONG).show()
            return
        }

        chooseFolderForCopyLauncher.launch(
            input = ChooseFolderResultContract.Input(
                accountId = account.id,
                currentFolderId = messageReference.folderId,
                scrollToFolderId = lastSelectedFolderStore.get(account.id),
                messageReference = messageReference,
            ),
        )
    }

    private fun onMoveToDrafts() {
        fragmentListener.performNavigationAfterMessageRemoval()

        val account = account
        val folderId = messageReference.folderId
        val messages = listOf(messageReference)
        messagingController.moveToDraftsFolder(account.id, folderId, messages)
    }

    fun onArchive() {
        if (!account.hasArchiveFolder()) return

        if (!messagingController.isMoveCapable(messageReference)) {
            Toast.makeText(activity, R.string.move_copy_cannot_copy_unsynced_message, Toast.LENGTH_LONG).show()
            return
        }

        fragmentListener.performNavigationAfterMessageRemoval()
        messagingController.archiveMessage(messageReference)
    }

    private fun onSpam() {
        onRefile(account.spamFolderId)
    }

    @Deprecated("Switch to Activity Result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode and REQUEST_MASK_LOADER_HELPER == REQUEST_MASK_LOADER_HELPER) {
            val maskedRequestCode = requestCode xor REQUEST_MASK_LOADER_HELPER
            messageLoaderHelper.onActivityResult(maskedRequestCode, resultCode, data)
        } else if (requestCode and REQUEST_MASK_CRYPTO_PRESENTER == REQUEST_MASK_CRYPTO_PRESENTER) {
            val maskedRequestCode = requestCode xor REQUEST_MASK_CRYPTO_PRESENTER
            messageCryptoPresenter.onActivityResult(maskedRequestCode, resultCode, data)
        }
    }

    private fun onMessageDetailsResult(requestKey: String, result: Bundle) {
        when (val action = result.getString(MessageDetailsFragment.RESULT_ACTION)) {
            MessageDetailsFragment.ACTION_SEARCH_KEYS -> {
                messageCryptoPresenter.onClickSearchKey()
            }

            MessageDetailsFragment.ACTION_SHOW_WARNING -> {
                messageCryptoPresenter.onClickShowCryptoWarningDetails()
            }

            else -> {
                error("Unsupported action: $action")
            }
        }
    }

    private fun onCreateDocumentResult(uri: Uri?) {
        if (uri == null) return
        require(uri.scheme == ContentResolver.SCHEME_CONTENT) { "content: URI required" }

        if (pendingEmlExport) {
            // Handle EML export via exporter and reset flag regardless of outcome
            val exportUri = uri
            pendingEmlExport = false
            viewLifecycleOwner.lifecycleScope.launch {
                val ctx = requireContext()
                val rawUri = RawMessageProvider.getRawMessageUri(messageReference)
                val result = messageExporter.export(
                    sourceUri = rawUri.toKmpUri(),
                    destinationUri = exportUri.toKmpUri(),
                )
                if (result.isFailure) {
                    Toast.makeText(ctx, R.string.message_view_status_attachment_not_saved, Toast.LENGTH_LONG).show()
                }
            }
            return
        }

        currentAttachmentViewInfo?.let {
            createAttachmentController(it).saveAttachmentTo(lifecycleScope, uri)
        }
    }

    private fun onOpenDocumentTreeResult(directoryUri: Uri?) {
        if (directoryUri == null) return

        val messageView = mMessageViewInfo ?: return
        val attachments = messageView.attachments.filter { !it.inlineAttachment }
        attachments.forEach {
            currentAttachmentViewInfo = it
            createAttachmentController(it)
                .saveAttachmentToDirectory(lifecycleScope, directoryUri)
        }
    }

    private fun onChooseFolderMoveResult(result: ChooseFolderResultContract.Result?) {
        if (result == null) return

        val destinationFolderId = result.folderId
        val messageReferenceString = result.messageReference
        val messageReference = MessageReference.parse(messageReferenceString)
        if (this.messageReference != messageReference) return

        setLastSelectedFolderId(destinationFolderId)

        fragmentListener.performNavigationAfterMessageRemoval()

        moveMessage(messageReference, destinationFolderId)
    }

    private fun onChooseFolderCopyResult(result: ChooseFolderResultContract.Result?) {
        if (result == null) return

        val destinationFolderId = result.folderId
        val messageReferenceString = result.messageReference
        val messageReference = MessageReference.parse(messageReferenceString)
        if (this.messageReference != messageReference) return

        setLastSelectedFolderId(destinationFolderId)

        copyMessage(messageReference, destinationFolderId)
    }

    private fun setLastSelectedFolderId(folderId: Long) {
        lastSelectedFolderStore.set(account.id, folderId)
    }

    @OptIn(ExperimentalTime::class)
    private fun onExportEml() {
        // Mark this flow as an EML export so the result handler doesn't touch attachment logic
        pendingEmlExport = true
        val subject = message?.subject ?: ""
        val dateMillis = (message?.sentDate ?: message?.internalDate)?.time
        val localDateTime = if (dateMillis != null) {
            Instant.fromEpochMilliseconds(dateMillis)
                .toLocalDateTime(TimeZone.UTC)
        } else {
            // Fallback to current local time if message has no dates
            Instant.fromEpochMilliseconds(System.currentTimeMillis())
                .toLocalDateTime(TimeZone.currentSystemDefault())
        }
        val suggestedName = fileNameSuggester.suggestFileName(subject, localDateTime, "eml")
        try {
            createDocumentLauncher.launch(
                input = CreateDocumentResultContract.Input(
                    title = suggestedName,
                    mimeType = "message/rfc822",
                ),
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.error_activity_not_found, Toast.LENGTH_LONG).show()
        }
    }

    private fun onSendAlternate() {
        val message = checkNotNull(message)

        val shareIntent = shareIntentBuilder.createShareIntent(message)
        val shareTitle = getString(R.string.send_alternate_chooser_title)
        val chooserIntent = Intent.createChooser(shareIntent, shareTitle)

        startActivity(chooserIntent)
    }

    fun onToggleRead() {
        val message = checkNotNull(this.message)
        val isMarkAsUnreadAction = message.isSet(Flag.SEEN)

        toggleFlag(Flag.SEEN)

        if (isMarkAsUnreadAction) {
            fragmentListener.performNavigationAfterMarkAsUnread()
        }
    }

    fun onToggleFlagged() {
        toggleFlag(Flag.FLAGGED)
    }

    private fun toggleFlag(flag: Flag) {
        check(!isOutbox)
        val message = checkNotNull(this.message)

        val newState = !message.isSet(flag)
        messagingController.setFlag(account.id, message.folder.databaseId, listOf(message), flag, newState)

        messageTopView.setHeaders(message, account, true)

        invalidateMenu()
    }

    private fun moveMessage(reference: MessageReference, folderId: Long) {
        messagingController.moveMessage(account.id, messageReference.folderId, reference, folderId)
    }

    private fun copyMessage(reference: MessageReference, folderId: Long) {
        messagingController.copyMessage(account.id, messageReference.folderId, reference, folderId)
    }

    private fun showDialog(dialogId: Int) {
        val fragment = when (dialogId) {
            R.id.dialog_confirm_delete -> {
                val title = getString(R.string.dialog_confirm_delete_title)
                val message = getString(R.string.dialog_confirm_delete_message)
                val confirmText = getString(R.string.dialog_confirm_delete_confirm_button)
                val cancelText = getString(R.string.dialog_confirm_delete_cancel_button)
                ConfirmationDialogFragment.newInstance(
                    dialogId,
                    title,
                    message,
                    confirmText,
                    cancelText,
                )
            }

            R.id.dialog_confirm_spam -> {
                val title = getString(R.string.dialog_confirm_spam_title)
                val message = resources.getQuantityString(R.plurals.dialog_confirm_spam_message, 1)
                val confirmText = getString(R.string.dialog_confirm_spam_confirm_button)
                val cancelText = getString(R.string.dialog_confirm_spam_cancel_button)
                ConfirmationDialogFragment.newInstance(
                    dialogId,
                    title,
                    message,
                    confirmText,
                    cancelText,
                )
            }

            R.id.dialog_attachment_progress -> {
                val currentAttachmentViewInfo = checkNotNull(this.currentAttachmentViewInfo)

                val message = getString(R.string.dialog_attachment_progress_title)
                val size = currentAttachmentViewInfo.size
                AttachmentDownloadDialogFragment.newInstance(size, message)
            }

            else -> {
                throw RuntimeException("Called showDialog(int) with unknown dialog id.")
            }
        }

        fragment.setTargetFragment(this, dialogId)
        fragment.show(parentFragmentManager, getDialogTag(dialogId))
    }

    private fun removeDialog(dialogId: Int) {
        if (!isAdded) return

        val fragmentManager = parentFragmentManager

        // Make sure the "show dialog" transaction has been processed when we call  findFragmentByTag() below.
        // Otherwise the fragment won't be found and the dialog will never be dismissed.
        fragmentManager.executePendingTransactions()

        val fragment = fragmentManager.findFragmentByTag(getDialogTag(dialogId)) as DialogFragment?
        fragment?.dismissAllowingStateLoss()
    }

    private fun getDialogTag(dialogId: Int): String {
        return String.format(Locale.US, "dialog-%d", dialogId)
    }

    override fun doPositiveClick(dialogId: Int) {
        if (dialogId == R.id.dialog_confirm_delete) {
            delete()
        } else if (dialogId == R.id.dialog_confirm_spam) {
            val destinationFolderId = checkNotNull(this.destinationFolderId)

            refileMessage(destinationFolderId)
            this.destinationFolderId = null
        }
    }

    override fun doNegativeClick(dialogId: Int) = Unit

    override fun dialogCancelled(dialogId: Int) = Unit

    private val isOutbox: Boolean
        get() = messageReference.folderId == outboxFolderManager.getOutboxFolderIdSync(account.id)

    private val isMessageRead: Boolean
        get() = message?.isSet(Flag.SEEN) == true

    private val isCopyCapable: Boolean
        get() = !isOutbox && messagingController.isCopyCapable(account.id)

    private val isMoveCapable: Boolean
        get() = !isOutbox && messagingController.isMoveCapable(account.id)

    private fun canMessageBeArchived(): Boolean {
        val archiveFolderId = account.archiveFolderId ?: return false
        return messageReference.folderId != archiveFolderId
    }

    private fun canMessageBeMovedToSpam(): Boolean {
        val spamFolderId = account.spamFolderId ?: return false
        return messageReference.folderId != spamFolderId
    }

    private fun canMessageBeUnsubscribed(): Boolean {
        return preferredUnsubscribeUri != null
    }

    private fun onUnsubscribe() {
        val intent = when (val unsubscribeUri = preferredUnsubscribeUri) {
            is MailtoUnsubscribeUri -> {
                Intent(requireContext(), MessageCompose::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = unsubscribeUri.uri
                    putExtra(MessageCompose.EXTRA_ACCOUNT, messageReference.accountId.toString())
                }
            }

            is HttpsUnsubscribeUri -> {
                Intent(Intent.ACTION_VIEW, unsubscribeUri.uri)
            }

            else -> error("Unknown UnsubscribeUri - $unsubscribeUri")
        }

        startActivity(intent)
    }

    fun runOnMainThread(runnable: Runnable) {
        requireActivity().runOnUiThread(runnable)
    }

    override fun showAttachmentLoadingDialog() {
        showDialog(R.id.dialog_attachment_progress)
    }

    override fun hideAttachmentLoadingDialogOnMainThread() {
        runOnMainThread {
            removeDialog(R.id.dialog_attachment_progress)
        }
    }

    override fun refreshAttachmentThumbnail(attachment: AttachmentViewInfo) {
        messageTopView.refreshAttachmentThumbnail(attachment)
    }

    private fun markMessageAsOpened() {
        val message = message ?: return

        if (!wasMessageMarkedAsOpened) {
            messagingController.markMessageAsOpened(account.id, message)
            wasMessageMarkedAsOpened = true
        }
    }

    private val messageCryptoMvpView: MessageCryptoMvpView = object : MessageCryptoMvpView {
        override fun redisplayMessage() {
            messageLoaderHelper.asyncReloadMessage()
        }

        @Throws(SendIntentException::class)
        override fun startPendingIntentForCryptoPresenter(intentSender: IntentSender, requestCode: Int) {
            val maskedRequestCode = requestCode or REQUEST_MASK_CRYPTO_PRESENTER
            OpenPgpIntentStarter.startIntentSenderForResult(this@MessageViewFragment, intentSender, maskedRequestCode)
        }

        override fun restartMessageCryptoProcessing() {
            messageTopView.setToLoadingState()
            messageLoaderHelper.asyncRestartMessageCryptoProcessing()
        }

        override fun showCryptoConfigDialog() {
            AccountSettingsActivity.startCryptoSettings(requireActivity(), account.id.toString())
        }
    }

    interface MessageViewFragmentListener {
        fun onForward(messageReference: MessageReference, decryptionResultForReply: Parcelable?)
        fun onForwardAsAttachment(messageReference: MessageReference, decryptionResultForReply: Parcelable?)
        fun onEditAsNewMessage(messageReference: MessageReference)
        fun onReplyAll(messageReference: MessageReference, decryptionResultForReply: Parcelable?)
        fun onReply(messageReference: MessageReference, decryptionResultForReply: Parcelable?)
        fun setProgress(enable: Boolean)
        fun performNavigationAfterMessageRemoval()
        fun performNavigationAfterMarkAsUnread()
    }

    private val messageLoaderCallbacks: MessageLoaderCallbacks = object : MessageLoaderCallbacks {
        override fun onMessageDataLoadFinished(message: LocalMessage) {
            this@MessageViewFragment.message = message

            displayHeaderForLoadingMessage(message)
            messageTopView.setToLoadingState()
            showProgressThreshold = null

            // Only mark the message as opened when the fragment is resumed, i.e. when this is the active message.
            if (isResumed) {
                markMessageAsOpened()
            }
        }

        override fun onMessageDataLoadFailed() {
            Toast.makeText(activity, R.string.status_loading_error, Toast.LENGTH_LONG).show()
            showProgressThreshold = null
        }

        override fun onMessageViewInfoLoadFinished(messageViewInfo: MessageViewInfo) {
            mMessageViewInfo = messageViewInfo
            showMessage(messageViewInfo)
            // Thunderbird Translate: re-bind panel (container view is recreated) and reset state for this message
            translationJob?.cancel()
            translationChosenEngineId = null
            translationInlineHtml = null
            translationInlineMessageId = null
            translationPanelState.value = TranslationPanelState()
            bindTranslationPanel()
            preferredUnsubscribeUri = messageViewInfo.preferredUnsubscribeUri
            showProgressThreshold = null
        }

        override fun onMessageViewInfoLoadFailed(messageViewInfo: MessageViewInfo) {
            showMessage(messageViewInfo)
            preferredUnsubscribeUri = null
            showProgressThreshold = null
        }

        override fun setLoadingProgress(current: Int, max: Int) {
            val oldShowProgressThreshold = showProgressThreshold

            if (oldShowProgressThreshold == null) {
                showProgressThreshold = SystemClock.elapsedRealtime() + PROGRESS_THRESHOLD_MILLIS
            } else if (oldShowProgressThreshold == 0L || SystemClock.elapsedRealtime() > oldShowProgressThreshold) {
                showProgressThreshold = 0L
                messageTopView.setLoadingProgress(current, max)
            }
        }

        override fun onDownloadErrorMessageNotFound() {
            messageTopView.enableDownloadButton()
            Toast.makeText(requireContext(), R.string.status_invalid_id_error, Toast.LENGTH_LONG).show()
        }

        override fun onDownloadErrorNetworkError() {
            messageTopView.enableDownloadButton()
            Toast.makeText(requireContext(), R.string.status_network_error, Toast.LENGTH_LONG).show()
        }

        override fun startIntentSenderForMessageLoaderHelper(intentSender: IntentSender, requestCode: Int): Boolean {
            if (!isActive) return false

            showProgressThreshold = null
            try {
                val maskedRequestCode = requestCode or REQUEST_MASK_LOADER_HELPER
                OpenPgpIntentStarter.startIntentSenderForResult(
                    this@MessageViewFragment,
                    intentSender,
                    maskedRequestCode,
                )
            } catch (e: SendIntentException) {
                logger.error(tag = TAG, throwable = e) { "Irrecoverable error calling PendingIntent!" }
            }

            return true
        }
    }

    override fun onViewAttachment(attachment: AttachmentViewInfo) {
        currentAttachmentViewInfo = attachment

        createAttachmentController(attachment).viewAttachment(lifecycleScope)
    }

    fun onSaveAllAttachments() {
        try {
            openDocumentTreeLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.error_activity_not_found, Toast.LENGTH_LONG).show()
        }
    }

    override fun onSaveAttachment(attachment: AttachmentViewInfo) {
        currentAttachmentViewInfo = attachment

        val mimeType = requireNotNull(attachment.mimeType) {
            "Invalid attachment type. The mimeType is null. Attachment = $attachment"
        }

        try {
            createDocumentLauncher.launch(
                input = CreateDocumentResultContract.Input(
                    title = attachment.displayName ?: getString(MessageReaderR.string.unnamed_attachment_title),
                    mimeType = getSaveAttachmentMimeType(attachment.displayName, mimeType),
                ),
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.error_activity_not_found, Toast.LENGTH_LONG).show()
        }
    }

    private fun createAttachmentController(attachment: AttachmentViewInfo): AttachmentController {
        return AttachmentController(
            context = requireContext(),
            controller = attachmentLoadingController,
            attachmentDisplayController = this,
            attachment = attachment,
            logger = logger,
        )
    }

    private fun invalidateMenu() {
        activity?.invalidateMenu()
    }

    companion object {
        const val REQUEST_MASK_LOADER_HELPER = 1 shl 8
        const val REQUEST_MASK_CRYPTO_PRESENTER = 1 shl 9
        const val PROGRESS_THRESHOLD_MILLIS = 500 * 1000

        private const val ARG_REFERENCE = "reference"
        private const val ARG_SHOW_ACCOUNT_INDICATOR = "showAccountIndicator"

        private const val STATE_WAS_MESSAGE_MARKED_AS_OPENED = "wasMessageMarkedAsOpened"
        private const val STATE_IS_ACTIVE = "isActive"

        fun newInstance(reference: MessageReference, showAccountIndicator: Boolean): MessageViewFragment {
            return MessageViewFragment().withArguments {
                putString(ARG_REFERENCE, reference.toIdentityString())
                putBoolean(ARG_SHOW_ACCOUNT_INDICATOR, showAccountIndicator)
            }
        }
    }
}
