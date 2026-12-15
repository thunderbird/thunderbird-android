package com.fsck.k9.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.net.toUri
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import app.k9mail.feature.launcher.FeatureLauncherActivity
import app.k9mail.feature.launcher.FeatureLauncherTarget
import com.fsck.k9.ui.R
import com.fsck.k9.ui.settings.SettingsContract.Effect
import com.fsck.k9.ui.settings.account.AccountSettingsActivity
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import net.thunderbird.feature.account.AccountId
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class SettingsListFragment : Fragment() {
    private val viewModel: SettingsViewModel by viewModel()
    private val themeProvider: FeatureThemeProvider by inject()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
            )
            setContent {
                val (state, dispatch) = viewModel.observe { effect ->
                    handleEffect(effect)
                }

                themeProvider.WithTheme {
                    SettingsScreen(
                        state = state.value,
                        onEvent = dispatch,
                    )
                }
            }
        }
    }

    private fun handleEffect(effect: Effect) {
        when (effect) {
            is Effect.NavigateToGeneralSettings -> {
                findNavController().navigate(R.id.action_settingsListScreen_to_generalSettingsScreen)
            }

            is Effect.NavigateToAccountSettings -> {
                launchAccountSettings(effect.accountId)
            }

            is Effect.NavigateToAddAccount -> {
                findNavController().navigate(R.id.action_settingsListScreen_to_addAccountScreen)
            }

            is Effect.NavigateToExportSettings -> {
                findNavController().navigate(R.id.action_settingsListScreen_to_settingsExportScreen)
            }

            is Effect.NavigateToImportSettings -> {
                findNavController().navigate(R.id.action_settingsListScreen_to_settingsImportScreen)
            }

            is Effect.NavigateToAbout -> {
                findNavController().navigate(R.id.action_settingsListScreen_to_aboutScreen)
            }

            is Effect.OpenHelpUrl -> {
                openUrl(getString(R.string.user_forum_url))
            }

            is Effect.NavigateToFunding -> {
                val intent = FeatureLauncherActivity.getIntent(
                    context = requireActivity(),
                    target = FeatureLauncherTarget.Funding,
                )
                startActivity(intent)
            }

            is Effect.OpenFundingUrl -> {
                openUrl(getString(R.string.funding_url, requireContext().packageName))
            }

            is Effect.LaunchOnboarding -> {
                launchOnboarding()
            }
        }
    }

    private fun openUrl(url: String) {
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, url.toUri())
            startActivity(viewIntent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.error_activity_not_found, Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchAccountSettings(accountId: AccountId) {
        AccountSettingsActivity.start(requireActivity(), accountId.toString())
    }

    private fun launchOnboarding() {
        FeatureLauncherActivity.launch(requireActivity(), FeatureLauncherTarget.Onboarding)

        requireActivity().finishAffinity()
    }
}
