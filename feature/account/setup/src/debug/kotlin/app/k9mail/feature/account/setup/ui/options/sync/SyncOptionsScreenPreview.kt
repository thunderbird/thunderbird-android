package app.k9mail.feature.account.setup.ui.options.sync

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import app.k9mail.core.android.permissions.Permission
import app.k9mail.core.android.permissions.PermissionChecker
import app.k9mail.core.android.permissions.PermissionState
import app.k9mail.feature.account.common.ui.fake.FakeAccountStateRepository
import app.k9mail.feature.account.setup.ui.fake.FakeBrandNameProvider
import net.thunderbird.components.ui.bolt.PreviewWithTheme

private class PreviewPermissionChecker : PermissionChecker {
    override fun checkPermission(permission: Permission): PermissionState = PermissionState.Granted
}

@Composable
@Preview(showBackground = true)
internal fun SyncOptionsScreenPreview() {
    PreviewWithTheme {
        SyncOptionsScreen(
            onNext = {},
            onBack = {},
            viewModel = viewModel {
                SyncOptionsViewModel(
                    accountStateRepository = FakeAccountStateRepository(),
                    permissionChecker = PreviewPermissionChecker(),
                )
            },
            brandNameProvider = FakeBrandNameProvider,
        )
    }
}
