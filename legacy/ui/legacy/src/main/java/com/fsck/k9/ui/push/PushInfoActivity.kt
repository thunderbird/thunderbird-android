package com.fsck.k9.ui.push

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import com.fsck.k9.ui.R
import com.fsck.k9.ui.base.BaseActivity
import com.fsck.k9.ui.push.PushInfoContract.Effect
import net.thunderbird.core.ui.contract.mvi.observe
import net.thunderbird.core.ui.theme.api.FeatureThemeProvider
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class PushInfoActivity : BaseActivity() {
    private val themeProvider: FeatureThemeProvider by inject()
    private val viewModel: PushInfoViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            val (state, dispatch) = viewModel.observe { effect ->
                when (effect) {
                    Effect.Close -> finish()
                    is Effect.OpenLearnMore -> launchLearnMoreAction(effect.url)
                    is Effect.OpenNotificationSettings -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            launchNotificationSettings(effect.channelId)
                        }
                    }
                }
            }

            themeProvider.WithTheme {
                PushInfoScreen(
                    state = state.value,
                    onEvent = dispatch,
                )
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun launchNotificationSettings(channelId: String) {
        val intent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        }
        startActivity(intent)
    }

    private fun launchLearnMoreAction(url: String) {
        try {
            val viewIntent = Intent(Intent.ACTION_VIEW, url.toUri())
            startActivity(viewIntent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_activity_not_found, Toast.LENGTH_SHORT).show()
        }
    }
}
