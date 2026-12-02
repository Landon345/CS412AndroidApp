package com.example.intentsapp

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.intentsapp.ui.theme.IntentsAppTheme

class MainActivity : ComponentActivity() {

    private var gradeText by mutableStateOf<String?>(null)
    private var isBound = false
    private var myService: MyService? = null

    private val broadcastReceiver = MyBroadcastReceiver()

    // One launcher for every runtime permission: Android allows only one
    // permission request at a time, so POST_NOTIFICATIONS and MSE412 go together.
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    // The SecondActivity intent waiting for the MSE412 request below to finish.
    private var pendingSecondActivityIntent: Intent? = null

    // Used when a button asks for MSE412 again after it was denied.
    private val mse412Launcher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val intent = pendingSecondActivityIntent
            pendingSecondActivityIntent = null
            when {
                granted -> intent?.let { startActivity(it) }
                // No rationale after a denial means "don't ask again": the system
                // won't show the dialog any more, so send the user to Settings.
                !shouldShowRequestPermissionRationale(PERMISSION_MSE412) -> openAppSettings()
                else -> Toast.makeText(
                    this, R.string.mse412_permission_denied, Toast.LENGTH_SHORT
                ).show()
            }
        }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MyService.MyBinder
            myService = binder.getService()
            isBound = true
            gradeText = myService?.getMyGrade()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            myService = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request the custom MSE412 permission (and notifications on API 33+)
        // before the user can start SecondActivity.
        val permissions = buildList {
            if (!hasMse412Permission()) add(PERMISSION_MSE412)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isNotEmpty()) {
            permissionLauncher.launch(permissions.toTypedArray())
        }

        setContent {
            IntentsAppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MainScreen(
                        modifier = Modifier.padding(innerPadding),
                        gradeText = gradeText,
                        onStartExplicitly = {
                            startSecondActivity(Intent(this, SecondActivity::class.java))
                        },
                        onStartImplicitly = {
                            val intent = Intent("com.example.intentsapp.ACTION_CHALLENGES").apply {
                                addCategory(Intent.CATEGORY_DEFAULT)
                            }
                            startSecondActivity(intent)
                        },
                        onStartService = {
                            val intent = Intent(this, MyService::class.java)
                            ContextCompat.startForegroundService(this, intent)
                        },
                        onBindService = {
                            val intent = Intent(this, MyService::class.java)
                            bindService(intent, connection, Context.BIND_AUTO_CREATE)
                        },
                        onSendBroadcast = {
                            val intent = Intent(ACTION_MY_BROADCAST)
                                .setPackage(packageName)
                                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                            sendBroadcast(intent)
                        },
                        onViewImage = {
                            val intent = Intent(this, ThirdActivity::class.java)
                            startActivity(intent)
                        }
                    )
                }
            }
        }
    }

    private fun hasMse412Permission(): Boolean =
        ContextCompat.checkSelfPermission(this, PERMISSION_MSE412) ==
            PackageManager.PERMISSION_GRANTED

    /**
     * Starts SecondActivity if MSE412 is granted. Otherwise asks for it again and
     * opens SecondActivity once granted, or opens Settings if it is permanently denied.
     */
    private fun startSecondActivity(intent: Intent) {
        if (hasMse412Permission()) {
            startActivity(intent)
        } else {
            pendingSecondActivityIntent = intent
            mse412Launcher.launch(PERMISSION_MSE412)
        }
    }

    /** Opens this app's page in system Settings, where the user can grant MSE412. */
    private fun openAppSettings() {
        Toast.makeText(this, R.string.mse412_open_settings, Toast.LENGTH_LONG).show()
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        startActivity(intent)
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(ACTION_MY_BROADCAST)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(broadcastReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(broadcastReceiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(broadcastReceiver)
        if (isBound) {
            unbindService(connection)
            isBound = false
        }
    }

    companion object {
        const val ACTION_MY_BROADCAST = "com.example.MY_ACTION"
        const val PERMISSION_MSE412 = "com.example.intentsapp.MSE412"
    }
}

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    gradeText: String?,
    onStartExplicitly: () -> Unit,
    onStartImplicitly: () -> Unit,
    onStartService: () -> Unit,
    onBindService: () -> Unit,
    onSendBroadcast: () -> Unit,
    onViewImage: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Landon Schlangen",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = "Student ID: 1209690",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Button(
            onClick = onStartExplicitly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(text = "Start Activity Explicitly")
        }

        Button(
            onClick = onStartImplicitly,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(text = "Start Activity Implicitly")
        }

        Button(
            onClick = onStartService,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(text = "Start Service")
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(onClick = onBindService) {
                Text(text = "Bind Service")
            }
            Text(text = gradeText ?: "")
        }

        Button(
            onClick = onSendBroadcast,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(text = "Send Broadcast")
        }

        Button(
            onClick = onViewImage,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(text = stringResource(R.string.view_image_activity))
        }
    }
}
