package com.fsck.k9.ui.compose;


import android.text.TextWatcher;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.inputmethod.EditorInfo;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.graphics.Typeface;
import android.os.Build;
import androidx.annotation.Nullable;

import app.k9mail.legacy.di.DI;
import com.fsck.k9.FontSizes;
import com.fsck.k9.activity.MessageCompose;
import com.fsck.k9.helper.CrLfConverter;
import com.fsck.k9.mailstore.AttachmentResolver;
import com.fsck.k9.message.QuotedTextMode;
import com.fsck.k9.message.SimpleMessageFormat;
import com.fsck.k9.message.html.DisplayHtml;
import com.fsck.k9.message.html.HtmlConverter;
import com.fsck.k9.ui.R;
import com.fsck.k9.ui.helper.DisplayHtmlUiFactory;
import com.fsck.k9.view.MessageWebView;
import com.fsck.k9.view.WebViewConfigProvider;
import com.google.android.material.button.MaterialButton;
import net.thunderbird.core.preference.GeneralSettingsManager;
import net.thunderbird.feature.mail.message.composer.editor.MessageBodyEditorController;


public class QuotedMessageMvpView {
    private final DisplayHtml displayHtml = DI.get(DisplayHtmlUiFactory.class).createForMessageCompose();
    private final WebViewConfigProvider webViewConfigProvider = DI.get(WebViewConfigProvider.class);
    private final GeneralSettingsManager generalSettingsManager = DI.get(GeneralSettingsManager.class);

    private final MaterialButton mQuotedTextShow;
    private final View mQuotedTextBar;
    private final View mQuotedTextEdit;
    private final EditText mQuotedText;
    private final MessageWebView mQuotedHTML;
    private final EditText mMessageContentView;
    private final View mQuotedTextDelete;
    @Nullable
    private MessageBodyEditorController messageBodyEditorController;


    public QuotedMessageMvpView(MessageCompose messageCompose) {
        mQuotedTextShow = messageCompose.findViewById(R.id.quoted_text_show);
        mQuotedTextBar = messageCompose.findViewById(R.id.quoted_text_bar);
        mQuotedTextEdit = messageCompose.findViewById(R.id.quoted_text_edit);
        mQuotedTextDelete = messageCompose.findViewById(R.id.quoted_text_delete);
        mQuotedText = messageCompose.findViewById(R.id.quoted_text);
        if(generalSettingsManager.getConfig().getDisplay().getVisualSettings().isUseMessageViewFixedWidthFont())
            mQuotedText.setTypeface(Typeface.MONOSPACE);
        mQuotedText.getInputExtras(true).putBoolean("allowEmoji", true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && generalSettingsManager.getConfig().getPrivacy().isIncognitoKeyboardEnabled()) {
            mQuotedText.setImeOptions(mQuotedText.getImeOptions() | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        }

        mQuotedHTML = messageCompose.findViewById(R.id.quoted_html);
        mQuotedHTML.configure(webViewConfigProvider.createForMessageCompose());
        // Disable the ability to click links in the quoted HTML page. I think this is a nice feature, but if someone
        // feels this should be a preference (or should go away all together), I'm ok with that too. -achen 20101130
        mQuotedHTML.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return true;
            }
        });

        mMessageContentView = messageCompose.findViewById(R.id.message_content);
    }

    public void setOnClickPresenter(final QuotedMessagePresenter presenter) {
        OnClickListener onClickListener = new OnClickListener() {
            @Override
            public void onClick(View view) {
                int id = view.getId();
                if (id == R.id.quoted_text_show) {
                    presenter.onClickShowQuotedText();
                } else if (id == R.id.quoted_text_delete) {
                    presenter.onClickDeleteQuotedText();
                } else if (id == R.id.quoted_text_edit) {
                    presenter.onClickEditQuotedText();
                }
            }
        };

        mQuotedTextShow.setOnClickListener(onClickListener);
        mQuotedTextEdit.setOnClickListener(onClickListener);
        mQuotedTextDelete.setOnClickListener(onClickListener);
    }

    public void addTextChangedListener(TextWatcher draftNeedsChangingTextWatcher) {
        mQuotedText.addTextChangedListener(draftNeedsChangingTextWatcher);
    }

    public void showOrHideQuotedText(QuotedTextMode mode, SimpleMessageFormat quotedTextFormat) {
        switch (mode) {
            case NONE: {
                mQuotedTextShow.setVisibility(View.GONE);
                mQuotedTextBar.setVisibility(View.GONE);
                mQuotedText.setVisibility(View.GONE);
                mQuotedHTML.setVisibility(View.GONE);
                mQuotedTextEdit.setVisibility(View.GONE);
                break;
            }
            case HIDE: {
                mQuotedTextShow.setVisibility(View.VISIBLE);
                mQuotedTextBar.setVisibility(View.GONE);
                mQuotedText.setVisibility(View.GONE);
                mQuotedHTML.setVisibility(View.GONE);
                mQuotedTextEdit.setVisibility(View.GONE);
                break;
            }
            case SHOW: {
                mQuotedTextShow.setVisibility(View.GONE);
                mQuotedTextBar.setVisibility(View.VISIBLE);

                if (quotedTextFormat == SimpleMessageFormat.HTML) {
                    mQuotedText.setVisibility(View.GONE);
                    mQuotedHTML.setVisibility(View.VISIBLE);
                    mQuotedTextEdit.setVisibility(View.VISIBLE);
                } else {
                    mQuotedText.setVisibility(View.VISIBLE);
                    mQuotedHTML.setVisibility(View.GONE);
                    mQuotedTextEdit.setVisibility(View.GONE);
                }
                break;
            }
        }
    }

    public void setFontSizes(FontSizes mFontSizes, int fontSize) {
        mFontSizes.setViewTextSize(mQuotedText, fontSize);
    }

    public void setQuotedHtml(String quotedContent, AttachmentResolver attachmentResolver) {
        mQuotedHTML.displayHtmlContentWithInlineAttachments(
                displayHtml.wrapMessageContent(quotedContent),
                attachmentResolver, null);
    }

    public void setQuotedText(String quotedText) {
        mQuotedText.setText(CrLfConverter.toLf(quotedText));
    }

    // TODO we shouldn't have to retrieve the state from the view here
    public String getQuotedText() {
        return CrLfConverter.toCrLf(mQuotedText.getText());
    }

    public void setMessageBodyEditorController(@Nullable MessageBodyEditorController controller) {
        this.messageBodyEditorController = controller;
    }

    public boolean isHtmlEditorActive() {
        return messageBodyEditorController != null;
    }

    public void setMessageContentCharacters(String text) {
        String normalizedText = CrLfConverter.toLf(text);
        if (messageBodyEditorController != null) {
            messageBodyEditorController.setPlainText(normalizedText != null ? normalizedText : "");
        } else {
            mMessageContentView.setText(normalizedText);
        }
    }

    public void setMessageContentHtml(String html) {
        String safeHtml = html != null ? html : "";
        if (messageBodyEditorController != null) {
            messageBodyEditorController.setHtmlContent(safeHtml);
        } else {
            mMessageContentView.setText(CrLfConverter.toLf(HtmlConverter.htmlToText(safeHtml)));
        }
    }

    public void setMessageContentCursorPosition(int messageContentCursorPosition) {
        if (messageBodyEditorController != null) {
            messageBodyEditorController.setCursorPosition(messageContentCursorPosition);
        } else {
            mMessageContentView.setSelection(messageContentCursorPosition);
        }
    }
}
