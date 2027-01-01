package tech.nordicproject.loom

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import tech.nordicproject.loom.state.LoomViewModel
import tech.nordicproject.loom.ui.LoomRoot
import tech.nordicproject.loom.ui.theme.LoomTheme

class MainActivity : ComponentActivity() {

    private val viewModel: LoomViewModel by lazy {
        ViewModelProvider(
            application as LoomApp,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application),
        )[LoomViewModel::class.java]
    }

    private val photoPickerLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                runCatching {
                    contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()?.let { bytes ->
                    viewModel.uploadAvatarBytes(bytes)
                }
            }
        }

    private val notifPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )

        // Request Android 13+ notification permission so foreground media notification displays cleanly
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        handleDeepLink(intent)

        setContent {
            val uiState by viewModel.state.collectAsState()
            LoomTheme(
                darkTheme = uiState.darkMode,
                accentHex = uiState.accentHex,
            ) {
                BackHandler(enabled = true) {
                    if (!viewModel.goBack()) {
                        // Like the home button: the app reopens where it was.
                        moveTaskToBack(true)
                    }
                }
                LoomRoot(
                    viewModel = viewModel,
                    onLaunchOAuth = { provider -> viewModel.loginWithOAuth(this, provider) },
                    onPickAvatar = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.setUiVisible(true)
    }

    override fun onStop() {
        viewModel.setUiVisible(false)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        viewModel.resumePendingUpdateInstall()
        viewModel.refreshMixes()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "loom" && data.host == "auth") {
            data.getQueryParameter("token")?.let { tok ->
                viewModel.handleDeepLinkToken(tok)
            }
        }
    }
}
