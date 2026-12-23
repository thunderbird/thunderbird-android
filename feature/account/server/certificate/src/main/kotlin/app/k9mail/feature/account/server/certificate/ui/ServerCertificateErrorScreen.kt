package app.k9mail.feature.account.server.certificate.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.k9mail.feature.account.server.certificate.R
import app.k9mail.feature.account.server.certificate.ui.ServerCertificateErrorContract.Effect
import app.k9mail.feature.account.server.certificate.ui.ServerCertificateErrorContract.Event
import app.k9mail.feature.account.server.certificate.ui.ServerCertificateErrorContract.State
import app.k9mail.feature.account.server.certificate.ui.ServerCertificateErrorContract.ViewModel
import net.thunderbird.components.ui.bolt.atom.Surface
import net.thunderbird.components.ui.bolt.atom.button.ButtonFilled
import net.thunderbird.components.ui.bolt.atom.button.ButtonOutlined
import net.thunderbird.components.ui.bolt.template.ResponsiveWidthContainer
import net.thunderbird.components.ui.bolt.template.Scaffold
import net.thunderbird.components.ui.bolt.theme.BoltTheme
import net.thunderbird.core.ui.contract.mvi.observe
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ServerCertificateErrorScreen(
    onServerCertificateAcceptClick: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ViewModel = koinViewModel<ServerCertificateErrorViewModel>(),
) {
    val scrollState = rememberScrollState()

    val (state, dispatch) = viewModel.observe { effect ->
        when (effect) {
            is Effect.NavigateCertificateAccepted -> onServerCertificateAcceptClick()
            is Effect.NavigateBack -> onBack()
        }
    }

    BackHandler {
        dispatch(Event.OnBackClicked)
    }

    Scaffold(
        bottomBar = {
            ButtonBar(
                state = state.value,
                dispatch = dispatch,
                scrollState = scrollState,
                modifier = Modifier.imePadding(),
            )
        },
        modifier = modifier.windowInsetsPadding(WindowInsets.navigationBars),
    ) { innerPadding ->
        ServerCertificateErrorContent(
            innerPadding = innerPadding,
            state = state.value,
            scrollState = scrollState,
        )
    }
}

@Composable
private fun ButtonBar(
    state: State,
    dispatch: (Event) -> Unit,
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    val elevation by animateDpAsState(
        targetValue = if (scrollState.canScrollForward) 8.dp else 0.dp,
        label = "BottomBarElevation",
    )

    Surface(
        color = if (scrollState.canScrollForward) BoltTheme.colors.surface else BoltTheme.colors.background,
        tonalElevation = elevation,
        modifier = modifier,
    ) {
        ResponsiveWidthContainer(
            modifier = Modifier
                .padding(
                    start = BoltTheme.spacings.double,
                    end = BoltTheme.spacings.double,
                    top = BoltTheme.spacings.half,
                    bottom = BoltTheme.spacings.half,
                ),
        ) { contentPadding ->
            Column(modifier = Modifier.animateContentSize().padding(contentPadding)) {
                ButtonFilled(
                    text = stringResource(R.string.account_server_certificate_button_back),
                    onClick = { dispatch(Event.OnBackClicked) },
                    modifier = Modifier.fillMaxWidth(),
                )

                Crossfade(
                    targetState = state.isShowServerCertificate,
                    label = "ContinueButton",
                ) { isShowServerCertificate ->
                    if (isShowServerCertificate) {
                        ButtonOutlined(
                            text = stringResource(R.string.account_server_certificate_button_continue),
                            onClick = { dispatch(Event.OnCertificateAcceptedClicked) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(ServerCertificateTestTags.TEST_TAG_BTN_ACCEPT_RISK_AND_CONTINUE),
                        )
                    } else {
                        ButtonOutlined(
                            text = stringResource(R.string.account_server_certificate_button_advanced),
                            onClick = { dispatch(Event.OnShowAdvancedClicked) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag(ServerCertificateTestTags.TEST_TAG_BTN_ADVANCED),
                        )
                    }
                }
            }
        }
    }
}
