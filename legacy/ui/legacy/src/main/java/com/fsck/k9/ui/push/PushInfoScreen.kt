package com.fsck.k9.ui.push

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fsck.k9.ui.R
import com.fsck.k9.ui.push.PushInfoContract.Event
import com.fsck.k9.ui.push.PushInfoContract.State
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonIcon
import net.thunderbird.components.ui.bolt.atom.button.ButtonText
import net.thunderbird.components.ui.bolt.atom.icon.Icons
import net.thunderbird.components.ui.bolt.atom.text.TextBodyLarge
import net.thunderbird.components.ui.bolt.organism.TopAppBar
import net.thunderbird.components.ui.bolt.template.Scaffold
import net.thunderbird.components.ui.bolt.theme.BoltTheme

@Composable
internal fun PushInfoScreen(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = stringResource(R.string.push_info_title),
                navigationIcon = {
                    ButtonIcon(
                        onClick = { onEvent(Event.OnCloseClick) },
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(androidx.appcompat.R.string.abc_action_bar_up_description),
                    )
                },
            )
        },
    ) { innerPadding ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            PushInfoContent(
                state = state,
                onEvent = onEvent,
            )
        }
    }
}

@Composable
private fun PushInfoContent(
    state: State,
    onEvent: (Event) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(BoltTheme.spacings.double),
    ) {
        val extendedExplanation = if (state.isConfigureNotificationVisible) {
            stringResource(R.string.push_info_configure_notification_text)
        } else {
            ""
        }

        TextBodyLarge(
            text = stringResource(
                R.string.push_info_notification_explanation_text,
                state.appName,
                extendedExplanation,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        ButtonText(
            text = stringResource(R.string.push_info_learn_more_text),
            onClick = { onEvent(Event.OnLearnMoreClick) },
        )

        if (state.isConfigureNotificationVisible) {
            Spacer(modifier = Modifier.height(BoltTheme.spacings.default))

            ButtonFilled(
                text = stringResource(R.string.push_info_configure_notification_action),
                onClick = { onEvent(Event.OnConfigureNotificationClick) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        Spacer(modifier = Modifier.height(BoltTheme.spacings.quadruple + BoltTheme.spacings.triple))

        TextBodyLarge(
            text = stringResource(R.string.push_info_disable_push_text),
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(BoltTheme.spacings.double))

        ButtonFilled(
            text = stringResource(R.string.push_info_disable_push_action),
            onClick = { onEvent(Event.OnDisablePushClick) },
            enabled = state.isDisablePushEnabled,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}
