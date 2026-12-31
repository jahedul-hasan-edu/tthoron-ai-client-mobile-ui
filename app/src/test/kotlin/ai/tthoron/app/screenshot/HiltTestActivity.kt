package ai.tthoron.app.screenshot

import ai.tthoron.app.R
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.test.core.app.ApplicationProvider
import dagger.hilt.android.AndroidEntryPoint
import org.junit.rules.ExternalResource
import org.robolectric.Shadows.shadowOf

/** Empty host, so a test can show one screen with the app's real ViewModels and fake repositories. */
@AndroidEntryPoint
class HiltTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Tthoron)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
    }
}

/** Declares [HiltTestActivity] to Robolectric, which keeps it out of the app's manifest. */
class RegisterHiltTestActivity : ExternalResource() {
    override fun before() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.packageManager).addActivityIfNotPresent(ComponentName(context, HiltTestActivity::class.java))
    }
}
