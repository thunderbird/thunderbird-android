package app.k9mail

import android.util.TypedValue
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import com.fsck.k9.R
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import net.thunderbird.feature.funding.common.R as FundingR

@RunWith(RobolectricTestRunner::class)
class FundingReminderAppearanceTest {
    @Test
    fun `given K-9 resources when resolving reminder appearance then use the heart icon`() {
        // Arrange
        val application = RuntimeEnvironment.getApplication()
        val resources = application.resources
        val imageResource =
            resources.getIdentifier(
                resources.getResourceEntryName(FundingR.drawable.funding_reminder_dialog_image),
                "drawable",
                application.packageName,
            )
        val descriptionResource =
            resources.getIdentifier(
                resources.getResourceEntryName(FundingR.string.funding_reminder_dialog_image_description),
                "string",
                application.packageName,
            )
        val bannerResource =
            resources.getIdentifier(
                resources.getResourceEntryName(FundingR.bool.funding_reminder_dialog_is_banner),
                "bool",
                application.packageName,
            )
        val imageValue = TypedValue()

        // Act
        resources.getValue(imageResource, imageValue, true)

        // Assert
        assertThat(imageResource).isNotEqualTo(0)
        assertThat(descriptionResource).isNotEqualTo(0)
        assertThat(bannerResource).isNotEqualTo(0)
        assertThat(imageValue.string.toString()).contains("funding_k9_contribution_reminder_icon.xml")
        assertThat(resources.getString(descriptionResource))
            .isEqualTo(resources.getString(R.string.funding_k9_dialog_icon_content_description))
        assertThat(resources.getBoolean(bannerResource)).isEqualTo(false)
    }
}
