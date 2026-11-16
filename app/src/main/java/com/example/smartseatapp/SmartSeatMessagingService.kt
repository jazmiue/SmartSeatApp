
package com.example.smartseatapp

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class SmartSeatMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        Log.d("SmartSeatFCM", "Push message received")

        message.notification?.let {
            Log.d("SmartSeatFCM", "Title: ${it.title}")
            Log.d("SmartSeatFCM", "Message: ${it.body}")
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)

        Log.d("SmartSeatFCM", "FCM Token: $token")
    }
}