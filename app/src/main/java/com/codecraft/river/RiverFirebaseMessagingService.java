package com.codecraft.river;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Map;

import co.median.median_core.GNLog;

/**
 * Firebase Cloud Messaging service for River School App.
 * Handles incoming push notifications and routes them to the webview.
 */
public class RiverFirebaseMessagingService extends FirebaseMessagingService {

    private static final String TAG = "RiverFCM";
    private static final String CHANNEL_ID = "river_default_channel";
    private static final String CHANNEL_NAME = "General Notifications";
    private static final String CHANNEL_DESC = "Default notification channel for River School App";

    // JavaScript callback names for webview communication
    public static final String JS_TOKEN_CALLBACK = "window.median_fcm_token_received";
    public static final String JS_MESSAGE_CALLBACK = "window.median_fcm_message_received";

    // SharedPreferences key for storing the FCM token
    private static final String PREFS_NAME = "RiverFCMPrefs";
    private static final String TOKEN_KEY = "fcm_token";

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        Log.d(TAG, "FCM Token refreshed: " + token);

        // Save token locally
        saveToken(token);

        // Notify the webview if MainActivity is active
        sendTokenToWebview(token);
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        Log.d(TAG, "FCM Message received from: " + remoteMessage.getFrom());

        // Extract notification data
        String title = null;
        String body = null;
        String targetUrl = null;
        String imageUrl = null;

        // Check for notification payload (shown when app is in background)
        RemoteMessage.Notification notification = remoteMessage.getNotification();
        if (notification != null) {
            title = notification.getTitle();
            body = notification.getBody();
            if (notification.getImageUrl() != null) {
                imageUrl = notification.getImageUrl().toString();
            }
        }

        // Check for data payload (always available, can override notification values)
        Map<String, String> data = remoteMessage.getData();
        if (data != null) {
            if (data.containsKey("title")) title = data.get("title");
            if (data.containsKey("body")) body = data.get("body");
            if (data.containsKey("message")) body = data.get("message");
            if (data.containsKey("url")) targetUrl = data.get("url");
            if (data.containsKey("targetUrl")) targetUrl = data.get("targetUrl");
            if (data.containsKey("image")) imageUrl = data.get("image");

            // Send data payload to webview for in-app handling
            sendDataToWebview(data);
        }

        // Show notification if app is in foreground or if no notification payload exists
        // Firebase automatically shows notifications when app is in background
        // We show local notifications when app is in foreground
        if (title != null && body != null) {
            showNotification(title, body, targetUrl, imageUrl);
        }
    }

    /**
     * Displays a local notification.
     */
    private void showNotification(String title, String body, String targetUrl, String imageUrl) {
        NotificationManager notificationManager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        createNotificationChannel(notificationManager);

        // Build intent for notification tap
        Intent intent = new Intent(this, LaunchActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (targetUrl != null && !targetUrl.isEmpty()) {
            intent.putExtra(MainActivity.INTENT_TARGET_URL, targetUrl);
        }

        int requestCode = (int) System.currentTimeMillis();
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title != null ? title : "River School")
                .setContentText(body != null ? body : "")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pendingIntent);

        // Add large icon if image URL is provided
        if (imageUrl != null && !imageUrl.isEmpty()) {
            try {
                // Note: For production, use a library like Glide to load images into notifications
                // This is a simplified version
                builder.setStyle(new NotificationCompat.BigPictureStyle()
                        .bigPicture(null) // Placeholder - implement image loading if needed
                        .setSummaryText(body));
            } catch (Exception e) {
                GNLog.getInstance().logError(TAG, "Error loading notification image", e);
            }
        } else {
            builder.setStyle(new NotificationCompat.BigTextStyle().bigText(body));
        }

        int notificationId = (int) System.currentTimeMillis();
        notificationManager.notify(notificationId, builder.build());
    }

    /**
     * Creates the notification channel for Android O and above.
     */
    private void createNotificationChannel(NotificationManager notificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = notificationManager.getNotificationChannel(CHANNEL_ID);
            if (channel == null) {
                channel = new NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription(CHANNEL_DESC);
                channel.enableLights(true);
                channel.enableVibration(true);
                channel.setShowBadge(true);

                Uri defaultSoundUri = android.provider.Settings.System.DEFAULT_NOTIFICATION_URI;
                AudioAttributes audioAttributes = new AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .build();
                channel.setSound(defaultSoundUri, audioAttributes);

                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    /**
     * Saves the FCM token to SharedPreferences.
     */
    private void saveToken(String token) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(TOKEN_KEY, token)
                .apply();
    }

    /**
     * Retrieves the saved FCM token.
     */
    public static String getSavedToken(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(TOKEN_KEY, null);
    }

    /**
     * Sends the FCM token to the webview via JavaScript.
     */
    private void sendTokenToWebview(String token) {
        // Try to find MainActivity and inject JS
        MainActivity mainActivity = findMainActivity();
        if (mainActivity != null) {
            String js = String.format(
                    "if (typeof %s === 'function') { %s('%s'); } else if (window.median && window.median.fcmTokenReceived) { window.median.fcmTokenReceived('%s'); }",
                    JS_TOKEN_CALLBACK, JS_TOKEN_CALLBACK, token, token
            );
            mainActivity.runJavascript(js);
        }
    }

    /**
     * Sends notification data to the webview via JavaScript.
     */
    private void sendDataToWebview(Map<String, String> data) {
        MainActivity mainActivity = findMainActivity();
        if (mainActivity != null) {
            try {
                JSONObject json = new JSONObject(data);
                String js = String.format(
                        "if (typeof %s === 'function') { %s(%s); } else if (window.median && window.median.fcmMessageReceived) { window.median.fcmMessageReceived(%s); }",
                        JS_MESSAGE_CALLBACK, JS_MESSAGE_CALLBACK, json.toString(), json.toString()
                );
                mainActivity.runJavascript(js);
            } catch (Exception e) {
                GNLog.getInstance().logError(TAG, "Error sending FCM data to webview", e);
            }
        }
    }

    /**
     * Helper to find the active MainActivity instance.
     * In a real implementation, you might want to use a proper activity reference manager.
     */
    private MainActivity findMainActivity() {
        // Since we can't easily get the current activity from a service,
        // we'll use a static reference pattern or broadcast an intent
        // For now, return null and rely on the webview to request the token when ready
        return null;
    }

    /**
     * Broadcasts the FCM token so MainActivity can receive it.
     */
    public static void broadcastToken(Context context) {
        String token = getSavedToken(context);
        if (token != null) {
            Intent intent = new Intent("com.codecraft.river.FCM_TOKEN");
            intent.putExtra("token", token);
            context.sendBroadcast(intent);
        }
    }
}
