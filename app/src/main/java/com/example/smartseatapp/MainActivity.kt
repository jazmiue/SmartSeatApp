
package com.example.smartseatapp

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import android.app.Notification
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smartseatapp.ui.theme.SmartSeatAppTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            // Android handles the user's permission choice
        }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("SmartSeatFCM", "Fetching FCM token failed", task.exception)
                return@addOnCompleteListener
            }

            val token = task.result
            Log.d("SmartSeatFCM", "FCM Token: $token")
        }
        val channel = NotificationChannel(
            "smartseat_emergency",
            "SmartSeat Emergency Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "High temperature and emergency escalation alerts"
        }

        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        notificationManager.createNotificationChannel(channel)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }

        FirebaseAuth.getInstance().signInAnonymously()
            .addOnFailureListener { exception ->
                android.util.Log.e("SmartSeat", "Firebase sign-in failed", exception)
            }
        setContent {
            SmartSeatAppTheme {
                SmartSeatDashboard()
            }
        }
    }
}

@Composable
fun SmartSeatDashboard() {
    val context = LocalContext.current
    var temperature by remember { mutableStateOf<Double?>(null) }
    var occupancy by remember { mutableStateOf<Boolean?>(null) }
    var seatbelt by remember { mutableStateOf<Boolean?>(null) }
    var fans by remember { mutableStateOf<Boolean?>(null) }
    var connectionStatus by remember { mutableStateOf("Connecting...") }
    var countdownSeconds by remember { mutableIntStateOf(300) }
    var countdownActive by remember { mutableStateOf(false) }
    var countdownEndTime by remember { mutableLongStateOf(0L) }
    var savedEmergencyActive by remember { mutableStateOf(false) }
    var firebaseLoaded by remember { mutableStateOf(false) }
    var keychainLatchConfirmed by remember { mutableStateOf(false)}
        var emergencyEscalated by remember { mutableStateOf(false) }
    var emergencyAcknowledged by remember { mutableStateOf(false) }

    LaunchedEffect(
        temperature, keychainLatchConfirmed, firebaseLoaded) {
        if (firebaseLoaded && keychainLatchConfirmed) {

            if (savedEmergencyActive || countdownEndTime > 0L || emergencyEscalated) {
                FirebaseDatabase.getInstance()
                    .getReference("carSeats/seat001")
                    .updateChildren(
                        mapOf(
                            "emergencyActive" to false,
                            "emergencyEscalated" to false,
                            "countdownEndTime" to 0L,
                            "fansActive" to false
                        )
                    )
            }
            // Reset local emergency state
            emergencyAcknowledged = true
            emergencyEscalated = false
            countdownActive = false
            countdownSeconds = 300
            countdownEndTime = 0L
            savedEmergencyActive = false

        } else if (
            firebaseLoaded &&
            !keychainLatchConfirmed &&
            temperature != null &&
            temperature!! >= 99.6 &&
            !emergencyAcknowledged
        ) {

            if (firebaseLoaded && !countdownActive && !emergencyEscalated && !savedEmergencyActive) {
                sendHighTemperatureNotification(context, temperature!!)
                val endTime = System.currentTimeMillis() + 300_000L

                countdownActive = true
                countdownSeconds = 300
                countdownEndTime = endTime
                savedEmergencyActive = true

                FirebaseDatabase.getInstance()
                    .getReference("carSeats/seat001")
                    .updateChildren(
                        mapOf(
                            "emergencyActive" to true,
                            "emergencyEscalated" to false,
                            "countdownEndTime" to endTime
                        )
                    )
            }

            FirebaseDatabase.getInstance()
                .getReference("carSeats/seat001/fansActive")
                .setValue(true)

        }else if (temperature != null && temperature!! < 99.6) {
                if (emergencyAcknowledged) {
                    emergencyAcknowledged = false
                }

        }
    }

    LaunchedEffect(
        countdownActive,
        countdownEndTime
    ) {
        while (countdownActive && countdownEndTime > 0L) {
            val remainingMillis =
                countdownEndTime - System.currentTimeMillis()

            countdownSeconds =
                ((remainingMillis.coerceAtLeast(0L) + 999L) / 1000L)
                    .toInt()

            if (countdownSeconds == 0) {
                countdownActive = false
                emergencyEscalated = true

                FirebaseDatabase.getInstance()
                    .getReference("carSeats/seat001")
                    .updateChildren(
                        mapOf(
                            "emergencyActive" to true,
                            "emergencyEscalated" to true
                        )
                    )
                break
            }

            delay(1000L)
        }
    }

    DisposableEffect(Unit) {
        val database = FirebaseDatabase.getInstance()
        val seatRef = database.getReference("carSeats/seat001")

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                keychainLatchConfirmed = snapshot.child("keychainLatchConfirmed").getValue(Boolean::class.java) ?: false
                temperature = snapshot.child("temperatureF").getValue(Double::class.java)
                occupancy = snapshot.child("weightDetected").getValue(Boolean::class.java)
                seatbelt = snapshot.child("seatbeltLatched").getValue(Boolean::class.java)
                fans = snapshot.child("fansActive").getValue(Boolean::class.java)
                countdownEndTime = snapshot.child("countdownEndTime")
                    .getValue(Long::class.java) ?: 0L

                emergencyEscalated = snapshot.child("emergencyEscalated")
                    .getValue(Boolean::class.java) ?: false

                savedEmergencyActive = snapshot.child("emergencyActive")
                    .getValue(Boolean::class.java) ?: false
                if (savedEmergencyActive && !keychainLatchConfirmed) {
                    if (!emergencyEscalated && countdownEndTime > 0L) {
                        val remainingMillis =
                            countdownEndTime - System.currentTimeMillis()

                        countdownSeconds =
                            ((remainingMillis.coerceAtLeast(0L) + 999L) / 1000L)
                                .toInt()

                        countdownActive = true
                    } else {
                        countdownActive = false
                    }
                }
                connectionStatus = "Firebase connected"
                firebaseLoaded = true
            }

            override fun onCancelled(error: DatabaseError) {
                connectionStatus = "Database error: ${error.message}"
            }
        }
        val auth = FirebaseAuth.getInstance()
        var listenerAttached = false
        var disposed = false

        fun attachListener() {
            if (!disposed && !listenerAttached) {
                seatRef.addValueEventListener(listener)
                listenerAttached = true
            }
        }

        if (auth.currentUser != null) {
            attachListener()
        } else {
            auth.signInAnonymously()
                .addOnSuccessListener {
                    attachListener()
                }
                .addOnFailureListener { error ->
                    if (!disposed) {
                        connectionStatus = "Authentication error: ${error.message}"
                    }
                }
        }

        onDispose {
            disposed = true
            if (listenerAttached) {
                seatRef.removeEventListener(listener)
            }
        }
    }
    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SmartSeat",
                style = MaterialTheme.typography.headlineLarge
            )

            Text(
                text = "Child Safety Monitoring System",
                style = MaterialTheme.typography.bodyMedium
            )

            HorizontalDivider()

            SensorCard(
                "Child's Temperature",
                temperature?.let { "%.1f °F".format(it) } ?: "--"
            )
            if (temperature != null && temperature!! >= 99.6) {
                Text(
                    text = "⚠ WARNING: Dangerously high temperature!",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (countdownActive) {
                Text(
                    text = "Emergency countdown: %02d:%02d".format(
                        countdownSeconds / 60,
                        countdownSeconds % 60
                    ),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            if (emergencyEscalated) {
                Text(
                    text = "EMERGENCY ESCALATED",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.headlineMedium
                )

                Text(
                    text = "Countdown expired. Emergency response required.",
                    color = MaterialTheme.colorScheme.error
                )

            }
            if (countdownActive || emergencyEscalated) {
                Text(
                    text = "Connect Keychain To Buckle\nTo Disarm",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            SensorCard(
                "Child Occupancy",
                when (occupancy) {
                    true -> "Detected"
                    false -> "Not Detected"
                    null -> "Unknown"
                }
            )

            SensorCard(
                "Seatbelt Status",
                when (seatbelt) {
                    true -> "Latched"
                    false -> "Unlatched"
                    null -> "Unknown"
                }
            )

            SensorCard(
                "Cooling Fans",
                when (fans) {
                    true -> "ON"
                    false -> "OFF"
                    null -> "Unknown"
                }
            )

            Text(
                text = connectionStatus,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun SensorCard(title: String, value: String) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}

fun sendHighTemperatureNotification(context: Context, temperature: Double) {
    val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED
    ) {
        return
    }

    val notification = Notification.Builder(
        context,
        "smartseat_emergency"
    )
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("SmartSeat - High Temperature Alert")
        .setContentText(
            "Dangerous temperature detected: %.1f°F. Check the child safety system immediately."
                .format(temperature)
        )
        .setStyle(
            Notification.BigTextStyle().bigText(
                "Dangerous temperature detected: %.1f°F. Check the child safety system immediately."
                    .format(temperature)
            )
        )
        .setAutoCancel(true)
        .build()

    notificationManager.notify(1001, notification)
}