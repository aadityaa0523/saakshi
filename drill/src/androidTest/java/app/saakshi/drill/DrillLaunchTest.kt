package app.saakshi.drill

import android.content.pm.PackageManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DrillLaunchTest {
    @get:Rule val phone = createAndroidComposeRule<DrillActivity>()

    @Test fun realEntryHasNoRequestedPermissionsAndDoesNotForgetALostHelper() {
        val context = phone.activity
        @Suppress("DEPRECATION")
        val manifest = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(manifest.requestedPermissions.contentToString(), manifest.requestedPermissions.isNullOrEmpty())
        phone.onNodeWithText("PRACTICE  /  OFFLINE").assertExists()
        phone.onNodeWithText("Face to face").performScrollTo().performClick()
        phone.onNodeWithContentDescription("सहायक, English").performScrollTo().performClick()
        phone.onNodeWithText("I can call").performScrollTo().performClick()
        phone.onNodeWithText("I spoke to 112").performScrollTo().performClick()
        phone.onNodeWithText("Helper left").performScrollTo().performClick()
        phone.onNodeWithText("Lost touch with helper.").assertExists()
        phone.activityRule.scenario.recreate()
        phone.onNodeWithText("Lost touch with helper.").assertExists()
        phone.onNodeWithText("Confirm contact").assertDoesNotExist()
        phone.onNodeWithText("Ask another helper").performScrollTo().performClick()
        phone.onNodeWithText("Helper left × 1").performScrollTo().assertIsDisplayed()
        phone.onNodeWithText("Back to card").performClick()
        phone.onNodeWithText("Spoke to 112? Unsure", substring = true).assertExists()
        phone.onNodeWithText("Open 112 dialler").assertDoesNotExist()
    }
}
