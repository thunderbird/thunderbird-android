package com.fsck.k9.ui.messageview

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.AndroidRuntimeException
import android.util.AttributeSet
import android.view.ContextMenu
import android.view.ContextMenu.ContextMenuInfo
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.View.OnCreateContextMenuListener
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebView.HitTestResult
import android.widget.LinearLayout
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.ShareCompat.IntentBuilder
import androidx.core.text.HtmlCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import com.fsck.k9.helper.ClipboardManager
import com.fsck.k9.helper.Utility
import com.fsck.k9.mail.Address
import com.fsck.k9.mail.Part
import com.fsck.k9.mailstore.AttachmentResolver
import com.fsck.k9.mailstore.AttachmentViewInfo
import com.fsck.k9.mailstore.MessageViewInfo
import com.fsck.k9.message.html.DisplayHtml
import com.fsck.k9.ui.R
import com.fsck.k9.view.MessageWebView
import com.fsck.k9.view.MessageWebView.OnPageFinishedListener
import com.fsck.k9.view.WebViewConfigProvider
import com.google.android.material.textview.MaterialTextView
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.android.contact.ContactIntentHelper
import net.thunderbird.core.ui.contract.mvi.observeWithoutEffect
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.mail.message.reader.api.domain.mapper.AttachmentViewInfoMapper
import net.thunderbird.feature.mail.message.reader.api.ui.MessageReaderViewContract
import net.thunderbird.feature.mail.message.reader.api.ui.component.organism.AttachmentCard
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named

private const val TAG = "MessageContainerView"
private val HEAD_TAG_REGEX = Regex("(?is)<head>.*?</head>")
private val STYLE_TAG_REGEX = Regex("(?is)<style.*?>.*?</style>")

class MessageContainerView(context: Context, attrs: AttributeSet?) :
    LinearLayout(context, attrs),
    OnCreateContextMenuListener,
    KoinComponent {

    private val displayHtml: DisplayHtml by inject(named("MessageView"))
    private val webViewConfigProvider: WebViewConfigProvider by inject()
    private val clipboardManager: ClipboardManager by inject()
    private val linkTextHandler: LinkTextHandler by inject()
    private val featureThemeProvider: FeatureThemeProvider by inject()
    private val attachmentViewInfoMapper: AttachmentViewInfoMapper<Part> by inject()
    private val logger: Logger by inject()

    private lateinit var layoutInflater: LayoutInflater

    private var messageContentView: MessageWebView? = null
    private var fallbackTextView: MaterialTextView? = null
    private lateinit var attachmentsContainer: ViewGroup
    private lateinit var unsignedTextContainer: View
    private lateinit var unsignedTextDivider: View
    private lateinit var unsignedText: MaterialTextView

    private var isShowingPictures = false
    private var currentHtmlText: String? = null
    private val attachmentViewMap = mutableMapOf<AttachmentViewInfo, AttachmentView>()
    private val attachments = mutableMapOf<Uri, AttachmentViewInfo>()
    private var attachmentCallback: AttachmentViewCallback? = null
    private var currentAttachmentResolver: AttachmentResolver? = null

    @get:JvmName("hasHiddenExternalImages")
    var hasHiddenExternalImages = false
        private set

    public override fun onFinishInflate() {
        super.onFinishInflate()

        layoutInflater = LayoutInflater.from(context)

        val wrapper = findViewById<ViewGroup>(R.id.message_content_wrapper)
        fallbackTextView = findViewById(R.id.message_content_fallback)
        try {
            messageContentView = MessageWebView(context).apply {
                id = R.id.message_content
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                )
                if (!isInEditMode) {
                    configure(webViewConfigProvider.createForMessageView())
                }

                setOnCreateContextMenuListener(this@MessageContainerView)
                visibility = VISIBLE
            }
            wrapper.addView(messageContentView)
        } catch (e: AndroidRuntimeException) {
            logger.warn(tag = TAG, throwable = e) { "WebView unavailable, falling back to plain text view" }
            fallbackTextView?.visibility = VISIBLE
        }

        attachmentsContainer = findViewById(R.id.attachments_container)
        unsignedTextContainer = findViewById(R.id.message_unsigned_container)
        unsignedTextDivider = findViewById(R.id.message_unsigned_divider)
        unsignedText = findViewById(R.id.message_unsigned_text)
    }

    override fun onCreateContextMenu(menu: ContextMenu, view: View, menuInfo: ContextMenuInfo?) {
        super.onCreateContextMenu(menu)

        val webView = view as WebView
        val hitTestResult = webView.hitTestResult

        when (hitTestResult.type) {
            HitTestResult.SRC_ANCHOR_TYPE -> {
                createLinkMenu(menu, webView, linkUrl = hitTestResult.extra)
            }

            HitTestResult.IMAGE_TYPE -> {
                createImageMenu(menu, imageUrl = hitTestResult.extra)
            }

            HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                createImageLinkMenu(menu, webView, imageUrl = hitTestResult.extra)
            }

            HitTestResult.PHONE_TYPE -> {
                createPhoneNumberMenu(menu, phoneNumber = hitTestResult.extra)
            }

            HitTestResult.EMAIL_TYPE -> {
                createEmailMenu(menu, email = hitTestResult.extra)
            }
        }
    }

    private fun createLinkMenu(
        menu: ContextMenu,
        webView: WebView,
        linkUrl: String?,
        showCopyLinkTextItem: Boolean = true,
    ) {
        if (linkUrl == null || !supportsContextMenu(linkUrl)) return

        val listener = MenuItem.OnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_ITEM_LINK_VIEW -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(linkUrl))
                    startActivityIfAvailable(context, intent)
                }

                MENU_ITEM_LINK_SHARE -> {
                    IntentBuilder(context)
                        .setType("text/plain")
                        .setText(linkUrl)
                        .startChooser()
                }

                MENU_ITEM_LINK_COPY -> {
                    val label = context.getString(R.string.webview_contextmenu_link_clipboard_label)
                    clipboardManager.setText(label, linkUrl)
                }

                MENU_ITEM_LINK_TEXT_COPY -> {
                    val message = linkTextHandler.obtainMessage()
                    webView.requestFocusNodeHref(message)
                }
            }
            true
        }

        menu.setHeaderTitle(contextMenuTitle(linkUrl))

        if (!linkUrl.startsWith("file:")) {
            menu.add(
                Menu.NONE,
                MENU_ITEM_LINK_VIEW,
                MENU_ITEM_LINK_VIEW,
                context.getString(R.string.webview_contextmenu_link_view_action),
            ).setOnMenuItemClickListener(listener)
        }

        menu.add(
            Menu.NONE,
            MENU_ITEM_LINK_SHARE,
            MENU_ITEM_LINK_SHARE,
            context.getString(R.string.webview_contextmenu_link_share_action),
        ).setOnMenuItemClickListener(listener)

        menu.add(
            Menu.NONE,
            MENU_ITEM_LINK_COPY,
            MENU_ITEM_LINK_COPY,
            context.getString(R.string.webview_contextmenu_link_copy_action),
        ).setOnMenuItemClickListener(listener)

        if (showCopyLinkTextItem) {
            menu.add(
                Menu.NONE,
                MENU_ITEM_LINK_TEXT_COPY,
                MENU_ITEM_LINK_TEXT_COPY,
                context.getString(R.string.webview_contextmenu_link_text_copy_action),
            ).setOnMenuItemClickListener(listener)
        }
    }

    private fun createImageMenu(menu: ContextMenu, imageUrl: String?) {
        if (imageUrl == null || !supportsContextMenu(imageUrl)) return

        val imageUri = Uri.parse(imageUrl)
        val attachmentViewInfo = getAttachmentViewInfoIfCidUri(imageUri)
        val inlineImage = attachmentViewInfo != null

        val listener = MenuItem.OnMenuItemClickListener { item ->
            val attachmentCallback = checkNotNull(attachmentCallback)

            when (item.itemId) {
                MENU_ITEM_IMAGE_VIEW -> {
                    if (inlineImage) {
                        attachmentCallback.onViewAttachment(attachmentViewInfo)
                    } else {
                        val intent = Intent(Intent.ACTION_VIEW, imageUri)
                        startActivityIfAvailable(context, intent)
                    }
                }

                MENU_ITEM_IMAGE_SAVE -> {
                    if (inlineImage) {
                        attachmentCallback.onSaveAttachment(attachmentViewInfo)
                    } else {
                        downloadImage(imageUri)
                    }
                }

                MENU_ITEM_IMAGE_COPY -> {
                    val label = context.getString(R.string.webview_contextmenu_image_clipboard_label)
                    clipboardManager.setText(label, imageUri.toString())
                }
            }
            true
        }

        if (inlineImage) {
            menu.setHeaderTitle(R.string.webview_contextmenu_image_title)
        } else {
            menu.setHeaderTitle(contextMenuTitle(imageUrl))
        }

        menu.add(
            Menu.NONE,
            MENU_ITEM_IMAGE_VIEW,
            MENU_ITEM_IMAGE_VIEW,
            context.getString(R.string.webview_contextmenu_image_view_action),
        ).setOnMenuItemClickListener(listener)

        if (inlineImage || imageUri.scheme?.lowercase() in supportedDownloadUriSchemes) {
            menu.add(
                Menu.NONE,
                MENU_ITEM_IMAGE_SAVE,
                MENU_ITEM_IMAGE_SAVE,
                if (inlineImage) {
                    context.getString(R.string.webview_contextmenu_image_save_action)
                } else {
                    context.getString(R.string.webview_contextmenu_image_download_action)
                },
            ).setOnMenuItemClickListener(listener)
        }

        if (!inlineImage) {
            menu.add(
                Menu.NONE,
                MENU_ITEM_IMAGE_COPY,
                MENU_ITEM_IMAGE_COPY,
                context.getString(R.string.webview_contextmenu_image_copy_action),
            ).setOnMenuItemClickListener(listener)
        }
    }

    private fun createImageLinkMenu(menu: ContextMenu, webView: WebView, imageUrl: String?) {
        val linkUrl = webView.getLinkUrl()

        createImageMenu(menu, imageUrl)
        createLinkMenu(menu, webView, linkUrl, showCopyLinkTextItem = false)
    }

    private fun createPhoneNumberMenu(menu: ContextMenu, phoneNumber: String?) {
        if (phoneNumber == null || !supportsContextMenu(phoneNumber)) return

        val listener = MenuItem.OnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_ITEM_PHONE_CALL -> {
                    val uri = Uri.parse(WebView.SCHEME_TEL + phoneNumber)
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    startActivityIfAvailable(context, intent)
                }

                MENU_ITEM_PHONE_SAVE -> {
                    val intent = ContactIntentHelper.getAddPhoneContactIntent(phoneNumber)
                    startActivityIfAvailable(context, intent)
                }

                MENU_ITEM_PHONE_COPY -> {
                    val label = context.getString(R.string.webview_contextmenu_phone_clipboard_label)
                    clipboardManager.setText(label, phoneNumber)
                }
            }
            true
        }

        menu.setHeaderTitle(contextMenuTitle(phoneNumber))

        menu.add(
            Menu.NONE,
            MENU_ITEM_PHONE_CALL,
            0,
            context.getString(R.string.webview_contextmenu_phone_call_action),
        ).setOnMenuItemClickListener(listener)

        menu.add(
            Menu.NONE,
            MENU_ITEM_PHONE_SAVE,
            1,
            context.getString(R.string.webview_contextmenu_phone_save_action),
        ).setOnMenuItemClickListener(listener)

        menu.add(
            Menu.NONE,
            MENU_ITEM_PHONE_COPY,
            2,
            context.getString(R.string.webview_contextmenu_phone_copy_action),
        ).setOnMenuItemClickListener(listener)
    }

    private fun createEmailMenu(menu: ContextMenu, email: String?) {
        if (email == null || !supportsContextMenu(email)) return

        val listener = MenuItem.OnMenuItemClickListener { item ->
            when (item.itemId) {
                MENU_ITEM_EMAIL_SEND -> {
                    val uri = Uri.parse(WebView.SCHEME_MAILTO + email)
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    startActivityIfAvailable(context, intent)
                }

                MENU_ITEM_EMAIL_SAVE -> {
                    val intent = ContactIntentHelper.getAddEmailContactIntent(
                        Address(email),
                    )
                    startActivityIfAvailable(context, intent)
                }

                MENU_ITEM_EMAIL_COPY -> {
                    val label = context.getString(R.string.webview_contextmenu_email_clipboard_label)
                    clipboardManager.setText(label, email)
                }
            }
            true
        }

        menu.setHeaderTitle(contextMenuTitle(email))

        menu.add(
            Menu.NONE,
            MENU_ITEM_EMAIL_SEND,
            0,
            context.getString(R.string.webview_contextmenu_email_send_action),
        ).setOnMenuItemClickListener(listener)

        menu.add(
            Menu.NONE,
            MENU_ITEM_EMAIL_SAVE,
            1,
            context.getString(R.string.webview_contextmenu_email_save_action),
        ).setOnMenuItemClickListener(listener)

        menu.add(
            Menu.NONE,
            MENU_ITEM_EMAIL_COPY,
            2,
            context.getString(R.string.webview_contextmenu_email_copy_action),
        ).setOnMenuItemClickListener(listener)
    }

    private fun downloadImage(uri: Uri) {
        val request = DownloadManager.Request(uri).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val filename = uri.lastPathSegment
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
            }

            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
        }

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        downloadManager.enqueue(request)
    }

    private fun getAttachmentViewInfoIfCidUri(uri: Uri): AttachmentViewInfo? {
        if (uri.scheme != "cid") return null

        val attachmentResolver = checkNotNull(currentAttachmentResolver)

        val cid = uri.schemeSpecificPart
        val internalUri = attachmentResolver.getAttachmentUriForContentId(cid)

        return attachments[internalUri]
    }

    private fun startActivityIfAvailable(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, R.string.error_activity_not_found, Toast.LENGTH_LONG).show()
        }
    }

    private fun setLoadPictures(enable: Boolean) {
        messageContentView?.blockNetworkData(!enable)
        isShowingPictures = enable
    }

    fun showPictures() {
        setLoadPictures(true)
        refreshDisplayedContent()
    }

    fun displayMessageViewContainer(
        messageViewInfo: MessageViewInfo,
        renderPlainFormat: Boolean,
        onRenderingFinishedListener: OnRenderingFinishedListener,
        loadPictures: Boolean,
        hideUnsignedTextDivider: Boolean,
        attachmentCallback: AttachmentViewCallback?,
        messageReaderViewModel: MessageReaderViewContract.ViewModel<Part>,
    ) {
        this.attachmentCallback = attachmentCallback

        resetView()

        val messageText = if (!renderPlainFormat) {
            messageViewInfo.text
        } else {
            displayHtml.wrapMessageContent(messageViewInfo.textPlainFormatted)
        }

        // Register attachments so inline images (CIDs) can be resolved
        messageViewInfo.attachments?.forEach { attachments[it.internalUri] = it }
        messageViewInfo.extraAttachments?.forEach { attachments[it.internalUri] = it }
        renderAttachments(messageReaderViewModel, messageViewInfo)

        if (messageText != null && !isShowingPictures && !renderPlainFormat) {
            if (Utility.hasExternalImages(messageText, logger)) {
                if (loadPictures) {
                    setLoadPictures(true)
                } else {
                    hasHiddenExternalImages = true
                }
            }
        }

        val textToDisplay = messageText
            ?: displayHtml.wrapStatusMessage(context.getString(R.string.webview_empty_message))

        displayHtmlContentWithInlineAttachments(
            htmlText = textToDisplay,
            attachmentResolver = messageViewInfo.attachmentResolver,
            onPageFinishedListener = onRenderingFinishedListener::onLoadFinished,
        )

        if (!messageViewInfo.extraText.isNullOrEmpty()) {
            unsignedTextContainer.isVisible = true
            unsignedTextDivider.isGone = hideUnsignedTextDivider
            unsignedText.text = messageViewInfo.extraText
        }
    }

    private fun displayHtmlContentWithInlineAttachments(
        htmlText: String,
        attachmentResolver: AttachmentResolver?,
        onPageFinishedListener: OnPageFinishedListener?,
    ) {
        currentHtmlText = htmlText
        currentAttachmentResolver = attachmentResolver
        messageContentView?.displayHtmlContentWithInlineAttachments(
            htmlText = htmlText,
            attachmentResolver = attachmentResolver,
            onPageFinishedListener = onPageFinishedListener,
        )
        if (messageContentView == null) {
            val cleanHtml = htmlText
                .replace(HEAD_TAG_REGEX, "")
                .replace(STYLE_TAG_REGEX, "")
            fallbackTextView?.text = HtmlCompat.fromHtml(cleanHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
            onPageFinishedListener?.onPageFinished()
        }
    }

    private fun refreshDisplayedContent() {
        val htmlText = checkNotNull(currentHtmlText)

        messageContentView?.displayHtmlContentWithInlineAttachments(
            htmlText = htmlText,
            attachmentResolver = currentAttachmentResolver,
            onPageFinishedListener = null,
        )
        if (messageContentView == null) {
            val cleanHtml = htmlText
                .replace(HEAD_TAG_REGEX, "")
                .replace(STYLE_TAG_REGEX, "")
            fallbackTextView?.text = HtmlCompat.fromHtml(cleanHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
        }
    }

    private fun renderAttachments(
        viewModel: MessageReaderViewContract.ViewModel<Part>,
        messageViewInfo: MessageViewInfo,
    ) {
        attachmentsContainer.addView(
            ComposeView(context).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
                setContent {
                    featureThemeProvider.WithTheme {
                        val (stateHolder, dispatch) = viewModel.observeWithoutEffect()
                        val state by stateHolder

                        LaunchedEffect(messageViewInfo) {
                            dispatch(
                                MessageReaderViewContract.Event.UpdateAttachments(
                                    nonInlineAttachments = messageViewInfo.attachments,
                                    extraNonInlineAttachments = messageViewInfo.extraAttachments,
                                ),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(BoltTheme.spacings.double),
                            verticalArrangement = Arrangement.spacedBy(BoltTheme.spacings.default),
                        ) {
                            state.attachments
                                .forEach { attachment ->
                                    key(attachment.id) {
                                        val info = remember(attachment, attachmentViewInfoMapper) {
                                            with(attachmentViewInfoMapper) {
                                                attachment.toDomainItem() as AttachmentViewInfo
                                            }
                                        }
                                        AttachmentCard(
                                            attachment = attachment,
                                            onClick = { attachmentCallback?.onViewAttachment(info) },
                                            onDownloadClick = {
                                                if (attachment.encrypted) {
                                                    attachmentCallback?.onViewAttachment(info)
                                                } else {
                                                    attachmentCallback?.onSaveAttachment(info)
                                                }
                                            },
                                        )
                                    }
                                }
                        }
                    }
                }
            },
        )
    }

    private fun clearDisplayedContent() {
        messageContentView?.displayHtmlContentWithInlineAttachments(
            htmlText = "",
            attachmentResolver = null,
            onPageFinishedListener = null,
        )
        fallbackTextView?.text = null

        unsignedTextContainer.isVisible = false
        unsignedText.text = ""
    }

    private fun resetView() {
        setLoadPictures(false)
        attachmentsContainer.removeAllViews()

        currentHtmlText = null
        currentAttachmentResolver = null

        /*
         * Clear the WebView content
         *
         * For some reason WebView.clearView() doesn't clear the contents when the WebView changes
         * its size because the button to download the complete message was previously shown and
         * is now hidden.
         */
        clearDisplayedContent()
    }

    fun refreshAttachmentThumbnail(attachment: AttachmentViewInfo) {
        getAttachmentView(attachment)?.refreshThumbnail()
    }

    private fun getAttachmentView(attachment: AttachmentViewInfo): AttachmentView? {
        return attachmentViewMap[attachment]
    }

    private fun WebView.getLinkUrl(): String? {
        val looper = requireNotNull(Looper.myLooper())
        val handler = Handler(looper)
        val message = handler.obtainMessage()
        requestFocusNodeHref(message)

        return message.data.getString("url")
    }

    interface OnRenderingFinishedListener {
        fun onLoadFinished()
    }

    companion object {
        private const val MENU_ITEM_LINK_VIEW = Menu.FIRST
        private const val MENU_ITEM_LINK_SHARE = Menu.FIRST + 1
        private const val MENU_ITEM_LINK_COPY = Menu.FIRST + 2
        private const val MENU_ITEM_LINK_TEXT_COPY = Menu.FIRST + 3
        private const val MENU_ITEM_IMAGE_VIEW = Menu.FIRST + 4
        private const val MENU_ITEM_IMAGE_SAVE = Menu.FIRST + 5
        private const val MENU_ITEM_IMAGE_COPY = Menu.FIRST + 6
        private const val MENU_ITEM_PHONE_CALL = Menu.FIRST
        private const val MENU_ITEM_PHONE_SAVE = Menu.FIRST + 1
        private const val MENU_ITEM_PHONE_COPY = Menu.FIRST + 2
        private const val MENU_ITEM_EMAIL_SEND = Menu.FIRST
        private const val MENU_ITEM_EMAIL_SAVE = Menu.FIRST + 1
        private const val MENU_ITEM_EMAIL_COPY = Menu.FIRST + 2

        // DownloadManager only supports http and https URIs
        private val supportedDownloadUriSchemes = setOf("http", "https")
    }
}

private const val MAX_CONTEXT_MENU_TITLE_LENGTH = 500
private const val MAX_CONTEXT_MENU_URL_LENGTH = 100_000

// We want to avoid showing actions when the system can't meaningfully handle them.
// This includes `data:` URLs and URLs so long they crash or fail when copied to clipboard, etc.
internal fun supportsContextMenu(url: String) =
    url.length <= MAX_CONTEXT_MENU_URL_LENGTH &&
        !url.startsWith("data:", ignoreCase = true)

// Aside from being a UX issue, long titles can crash dialogs, and so we truncate them.
internal fun contextMenuTitle(text: String): String {
    return if (text.length > MAX_CONTEXT_MENU_TITLE_LENGTH) {
        text.take(MAX_CONTEXT_MENU_TITLE_LENGTH) + "…"
    } else {
        text
    }
}
