package net.thunderbird.android

import android.util.TypedValue
import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEqualTo
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import net.thunderbird.feature.funding.common.R as FundingR

@RunWith(RobolectricTestRunner::class)
class FundingReminderAppearanceTest {
    @Test
    fun `given Thunderbird resources when resolving reminder appearance then use the Roc banner`() {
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
        val expectedDescriptionResource =
            resources.getIdentifier(
                resources.getResourceEntryName(FundingR.string.funding_reminder_roc_banner_content_description),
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
        assertThat(expectedDescriptionResource).isNotEqualTo(0)
        assertThat(bannerResource).isNotEqualTo(0)
        assertThat(imageValue.string.toString()).contains("funding_roc_banner.png")
        assertThat(resources.getString(descriptionResource)).isEqualTo(resources.getString(expectedDescriptionResource))
        assertThat(resources.getBoolean(bannerResource)).isEqualTo(true)
    }
}
