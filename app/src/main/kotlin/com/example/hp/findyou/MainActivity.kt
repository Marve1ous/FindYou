package com.example.hp.findyou

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.hp.findyou.data.DataStoreContactRepository
import com.example.hp.findyou.device.AndroidAttentionSignal
import com.example.hp.findyou.device.AndroidLocationSource
import com.example.hp.findyou.device.FamilyIntents
import com.example.hp.findyou.ui.FindYouTheme
import com.example.hp.findyou.ui.HomeScreen

class MainActivity : ComponentActivity() {
    private val model: HomeViewModel by viewModels {
        val app = application
        viewModelFactory {
            initializer {
                HomeViewModel(
                    DataStoreContactRepository(app),
                    AndroidLocationSource(app),
                    AndroidAttentionSignal(app),
                    MessageComposer(app.resources)::compose,
                )
            }
        }
    }

    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        model.onLocationPermission(hasLocationAccess())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) {
            setRecentsScreenshotEnabled(false)
        } else {
            // Earlier versions lack a separate recents-only control.
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            FindYouTheme { HomeScreen(state, ::onAction) }
        }
    }

    override fun onStop() {
        model.onBackground()
        super.onStop()
    }

    // System UI is opened synchronously by a tap. Recomposition cannot relaunch it.
    private fun onAction(action: HomeAction) {
        val state = model.state.value
        when (action) {
            HomeAction.EditContact -> model.editContact()
            HomeAction.CloseEditor -> model.closeEditor()
            is HomeAction.SaveContact -> model.saveContact(action.input)
            HomeAction.DeleteContact -> model.deleteContact()
            HomeAction.RetryLoad -> model.loadContact()
            HomeAction.ViewCalls -> open(FamilyIntents.calls(), R.string.calls_failed)
            HomeAction.ViewMessages -> open(FamilyIntents.messages(), R.string.sms_failed)
            HomeAction.Dial -> {
                val phone = state.phone ?: return model.editContact()
                open(FamilyIntents.dial(phone), R.string.dial_failed)
            }
            is HomeAction.Write -> model.write(action.kind)
            HomeAction.CloseDraft -> model.closeDraft()
            HomeAction.AddLocation -> {
                if (!model.beginLocationRequest()) return
                if (hasLocationAccess()) {
                    model.onLocationPermission(true)
                } else {
                    permissions.launch(arrayOf(ACCESS_COARSE_LOCATION, ACCESS_FINE_LOCATION))
                }
            }
            HomeAction.RemoveLocation -> model.removeLocation()
            HomeAction.OpenSettings -> {
                val settings = when (state.draft?.location) {
                    LocationStatus.DISABLED -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                    LocationStatus.DENIED -> Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", packageName, null),
                    )
                    else -> return
                }
                open(settings, R.string.settings_failed)
            }
            HomeAction.OpenSms -> {
                val draft = state.draft ?: return
                val phone = state.phone ?: return
                if (!draft.busy && open(FamilyIntents.sms(phone, draft.body), R.string.sms_failed)) {
                    model.closeDraft()
                }
            }
            HomeAction.StartSignal -> if (!model.startSignal()) showError(R.string.signal_failed)
            HomeAction.StopSignal -> model.stopSignal()
        }
    }

    private fun hasLocationAccess(): Boolean =
        checkSelfPermission(ACCESS_COARSE_LOCATION) == PERMISSION_GRANTED ||
            checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED

    private fun open(intent: Intent, @StringRes error: Int): Boolean {
        try {
            startActivity(intent)
            return true
        } catch (_: ActivityNotFoundException) {
            showError(error)
        } catch (_: SecurityException) {
            showError(error)
        }
        return false
    }

    private fun showError(@StringRes message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
