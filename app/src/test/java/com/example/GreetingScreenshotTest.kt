package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.data.model.LinkSummary
import com.example.ui.components.LinkCard
import com.example.ui.theme.QLinkWatcherTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val sampleSummary = LinkSummary(
      url = "https://github.com/kotlin/kotlin",
      host = "github.com",
      category = "Teknologi & Edukasi",
      visitCount = 4,
      firstVisitTimestamp = 1727000000000L,
      lastVisitTimestamp = 1727036000000L,
      totalDurationSeconds = 1550L,
      totalDataBytes = 9220000L,
      latestTitle = "GitHub - Kotlin"
    )

    composeTestRule.setContent {
      QLinkWatcherTheme {
        LinkCard(
          summary = sampleSummary,
          onClick = {}
        )
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}
