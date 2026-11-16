
package com.example.smartseatapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.smartseatapp.ui.theme.SmartSeatAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SmartSeatAppTheme {
                SmartSeatDashboard()
            }
        }
    }
}

@Composable
fun SmartSeatDashboard() {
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

            SensorCard("Vehicle Temperature", "76.8 °F")
            SensorCard("Child Occupancy", "Detected")
            SensorCard("Seatbelt Status", "Latched")
            SensorCard("Cooling Fans", "OFF")

            Text(
                text = "DEMO MODE — Simulated sensor readings",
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
