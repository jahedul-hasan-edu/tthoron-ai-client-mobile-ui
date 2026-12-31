package ai.tthoron.app.screenshot

import ai.tthoron.app.R
import ai.tthoron.core.designsystem.brand.TthoronSplash
import ai.tthoron.core.designsystem.component.KBlockerScreen
import ai.tthoron.core.designsystem.icon.KIcons
import ai.tthoron.core.designsystem.theme.KTheme
import ai.tthoron.core.navigation.AccountRoute
import ai.tthoron.core.navigation.AgentsRoute
import ai.tthoron.core.navigation.AppearanceRoute
import ai.tthoron.core.navigation.DocsRoute
import ai.tthoron.core.navigation.ImagesRoute
import ai.tthoron.core.navigation.LensRoute
import ai.tthoron.core.navigation.LibraryRoute
import ai.tthoron.core.navigation.OnboardingRoute
import ai.tthoron.core.navigation.OtpRoute
import ai.tthoron.core.navigation.PhoneSignInRoute
import ai.tthoron.core.navigation.PlansRoute
import ai.tthoron.core.navigation.SignInRoute
import ai.tthoron.core.navigation.ThreadRoute
import ai.tthoron.core.navigation.UsageRoute
import ai.tthoron.core.navigation.WalletRoute
import ai.tthoron.core.navigation.WorkspaceRoute
import ai.tthoron.core.navigation.WorkspacesRoute
import ai.tthoron.feature.agents.agentsScreen
import ai.tthoron.feature.auth.authScreens
import ai.tthoron.feature.desk.DeskDrawerSheet
import ai.tthoron.feature.docs.docsScreen
import ai.tthoron.feature.image.imagesScreen
import ai.tthoron.feature.lens.lensScreen
import ai.tthoron.feature.library.libraryScreen
import ai.tthoron.feature.onboarding.onboardingScreen
import ai.tthoron.feature.plans.plansScreen
import ai.tthoron.feature.settings.AccountActions
import ai.tthoron.feature.settings.settingsScreens
import ai.tthoron.feature.thread.threadScreen
import ai.tthoron.feature.usage.usageScreen
import ai.tthoron.feature.wallet.walletScreen
import ai.tthoron.feature.workspace.workspaceScreens
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetworkCapabilities

/**
 * Baseline screenshots of every screen, in light and dark, with the app's fake data.
 * Record only for an intended visual change: `gradlew :app:recordRoborazziDebug`.
 * Not covered: the live camera preview, which needs a device.
 */
@OptIn(ExperimentalRoborazziApi::class)
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
class ScreenshotTest {
    @get:Rule(order = 0)
    val hilt = HiltAndroidRule(this)

    @get:Rule(order = 1)
    val activity = RegisterHiltTestActivity()

    @get:Rule(order = 2)
    val compose = createAndroidComposeRule<HiltTestActivity>()

    private var dark by mutableStateOf(false)
    private val systemZone = TimeZone.getDefault()

    @Before
    fun fixEnvironment() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        setOnline(true)
    }

    @After
    fun restoreZone() = TimeZone.setDefault(systemZone)

    // Sign-in flow
    @Test fun onboarding() = screen(OnboardingRoute)

    @Test fun signIn() = screen(SignInRoute)

    @Test fun signInPhone() = screen(PhoneSignInRoute)

    @Test fun signInOtp() = screen(OtpRoute("1712345678"))

    // Chat
    @Test fun chatEmpty() = screen(ThreadRoute())

    @Test fun chatConversation() = screen(ThreadRoute("seed-1"))

    @Test fun chatCode() = screen(ThreadRoute("seed-2"))

    @Test fun chatOffline() {
        setOnline(false)
        screen(ThreadRoute("seed-1"))
    }

    @Test fun chatModelPicker() = screen(ThreadRoute()) { compose.onNodeWithText("Tthoron Pro").click() }

    @Test fun chatAttach() = screen(ThreadRoute()) { compose.onNodeWithContentDescription("Add attachment").click() }

    @Test fun chatDelete() = screen(ThreadRoute("seed-1")) {
        compose.onNodeWithContentDescription("More options").click()
        compose.onNodeWithText("Delete chat").click()
    }

    @Test fun drawer() = showDrawer()

    @Test fun drawerChatMenu() = showDrawer { longPressChat() }

    @Test fun drawerRename() = showDrawer {
        longPressChat()
        compose.waitForIdle()
        // The dialog's text cursor never stops blinking, so step the clock by hand from here.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Rename").click()
        compose.mainClock.advanceTimeBy(1_000)
    }

    // Credits and plans
    @Test fun wallet() = screen(WalletRoute)

    @Test fun walletPayWith() = screen(WalletRoute) { openPayment() }

    @Test fun walletProcessing() = screen(WalletRoute) { payWith("bKash") }

    @Test fun walletSuccess() = screen(WalletRoute) {
        payWith("bKash")
        finishPayment()
    }

    @Test fun walletFailed() = screen(WalletRoute) {
        payWith("Debit or credit card") // the fake card payment fails the first time
        finishPayment()
    }

    @Test fun plans() = screen(PlansRoute)

    @Test fun usage() = screen(UsageRoute)

    // Explore
    @Test fun images() = screen(ImagesRoute)

    @Test fun docs() = screen(DocsRoute)

    @Test fun lensPermission() = screen(LensRoute)

    @Test fun agents() = screen(AgentsRoute)

    @Test fun agentDetail() = screen(AgentsRoute) { compose.onNodeWithText("Tutor").click() }

    @Test fun library() = screen(LibraryRoute)

    @Test fun workspaces() = screen(WorkspacesRoute)

    @Test fun workspaceDetail() = screen(WorkspaceRoute("w2"))

    // Settings and system screens
    @Test fun account() = screen(AccountRoute) {
        // The theme setting is read from disk; until then the page shows placeholder values.
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Guest").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun appearance() = screen(AppearanceRoute)

    @Test fun splash() = capture("splash", { TthoronSplash() })

    @Test fun updateRequired() = capture(
        "updateRequired",
        {
            KBlockerScreen(
                icon = KIcons.Update,
                title = stringResource(R.string.update_title),
                body = stringResource(R.string.update_body),
                actionLabel = stringResource(R.string.update_action),
                onAction = {},
            )
        },
    )

    @Test fun maintenance() = capture(
        "maintenance",
        {
            KBlockerScreen(
                icon = KIcons.Maintenance,
                title = stringResource(R.string.maintenance_title),
                body = stringResource(R.string.maintenance_body),
                actionLabel = stringResource(R.string.maintenance_action),
                onAction = {},
            )
        },
    )

    /** Clicks without a touch: a press ripple fades in real time and would make screenshots differ between runs. */
    private fun SemanticsNodeInteraction.click() {
        performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun openPayment() = compose.onNodeWithText("Top up 1,500", substring = true).click()

    private fun payWith(method: String) {
        openPayment()
        compose.onNodeWithText(method).click()
        compose.waitForIdle()
    }

    private fun finishPayment() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5))

    private fun longPressChat() = compose.onNodeWithText("Email to landlord").performSemanticsAction(SemanticsActions.OnLongClick)

    private fun showDrawer(interact: () -> Unit = {}) {
        // The drawer groups chats by the real calendar date, so its fake data has to be recent.
        setNow(LocalDate.now(ZoneOffset.UTC).atTime(12, 0).toInstant(ZoneOffset.UTC))
        capture(callerName(), { DeskDrawerSheet("seed-1", {}, {}, {}, {}, {}) }, interact)
    }

    private fun screen(route: Any, interact: () -> Unit = {}) {
        // Fixes the dates in the fake data. Far in the future because Wallet compares them with the real current month.
        setNow(Instant.parse("2035-06-15T12:00:00Z"))
        capture(callerName(), { Destination(route) }, interact)
    }

    /** Sets the clock the fake repositories read. It only moves forward, so call it once per test. */
    private fun setNow(now: Instant) = SystemClock.setCurrentTimeMillis(now.toEpochMilli())

    private fun callerName() = Thread.currentThread().stackTrace.first { frame ->
        frame.className == javaClass.name && javaClass.methods.any { it.name == frame.methodName && it.isAnnotationPresent(Test::class.java) }
    }.methodName

    private fun capture(name: String, content: @Composable () -> Unit, interact: () -> Unit = {}) {
        compose.setContent {
            KTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().background(KTheme.colors.background)) { content() }
            }
        }
        compose.waitForIdle()
        interact()
        for (theme in listOf("light", "dark")) {
            dark = theme == "dark"
            if (compose.mainClock.autoAdvance) compose.waitForIdle() else compose.mainClock.advanceTimeBy(100)
            captureScreenRoboImage("src/test/screenshots/${name}_$theme.png")
        }
    }

    private fun setOnline(online: Boolean) {
        val connectivity = ApplicationProvider.getApplicationContext<Context>().getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        if (online) shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        shadowOf(connectivity).setNetworkCapabilities(connectivity.activeNetwork, capabilities)
    }
}

/** Opens [start] through the same navigation graph entries the app uses. */
@Composable
private fun Destination(start: Any) {
    NavHost(rememberNavController(), startDestination = start) {
        onboardingScreen {}
        authScreens({}, {}, { _, _ -> }, {})
        threadScreen({}, {}, {})
        settingsScreens(AccountActions({}, {}, {}, {}, {}, {}))
        plansScreen({}, {}, {})
        walletScreen {}
        usageScreen {}
        imagesScreen({}, {}, {})
        docsScreen({}, {}, {})
        agentsScreen({}, {})
        libraryScreen {}
        lensScreen({}, {})
        workspaceScreens({}, {}, {})
    }
}
