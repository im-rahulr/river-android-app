package com.codecraft.river;

import android.content.Context;
import android.webkit.JavascriptInterface;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONException;
import org.json.JSONObject;

import co.median.median_core.GNLog;

/**
 * JavaScript Bridge for Firebase Cloud Messaging.
 * Provides webview access to FCM token and notification functionality.
 */
public class FcmJavascriptBridge {

    private static final String TAG = "FcmJSBridge";
    private final Context context;
    private final MainActivity mainActivity;

    public FcmJavascriptBridge(MainActivity activity) {
        this.mainActivity = activity;
        this.context = activity.getApplicationContext();
    }

    /**
     * Requests the current FCM token and returns it to the webview via callback.
     * Called from JavaScript as: median_fcm.getToken(callbackName)
     */
    @JavascriptInterface
    public void getToken(String callback) {
        if (callback == null || callback.isEmpty()) {
            callback = "window.median_fcm_token_received";
        }

        final String jsCallback = callback;

        // First try to get cached token
        String cachedToken = RiverFirebaseMessagingService.getSavedToken(context);
        if (cachedToken != null) {
            sendTokenToWebview(jsCallback, cachedToken);
            return;
        }

        // Otherwise request from Firebase
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(new OnCompleteListener<String>() {
                    @Override
                    public void onComplete(Task<String> task) {
                        if (!task.isSuccessful()) {
                            GNLog.getInstance().logError(TAG, "Failed to get FCM token", task.getException());
                            sendErrorToWebview(jsCallback, "Failed to get FCM token: " + task.getException().getMessage());
                            return;
                        }

                        String token = task.getResult();
                        if (token != null) {
                            RiverFirebaseMessagingService.getSavedToken(context);
                            sendTokenToWebview(jsCallback, token);
                        }
                    }
                });
    }

    /**
     * Deletes the current FCM token.
     * Called from JavaScript as: median_fcm.deleteToken(callbackName)
     */
    @JavascriptInterface
    public void deleteToken(String callback) {
        final String jsCallback = (callback != null && !callback.isEmpty()) ? callback : "console.log";

        FirebaseMessaging.getInstance().deleteToken()
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(Task<Void> task) {
                        if (task.isSuccessful()) {
                            sendToWebview(jsCallback, "{\"success\":true,\"message\":\"Token deleted\"}");
                        } else {
                            sendToWebview(jsCallback, "{\"success\":false,\"error\":\"" + task.getException().getMessage() + "\"}");
                        }
                    }
                });
    }

    /**
     * Subscribes to a Firebase topic.
     * Called from JavaScript as: median_fcm.subscribeToTopic(topic, callbackName)
     */
    @JavascriptInterface
    public void subscribeToTopic(String topic, String callback) {
        final String jsCallback = (callback != null && !callback.isEmpty()) ? callback : "console.log";

        FirebaseMessaging.getInstance().subscribeToTopic(topic)
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(Task<Void> task) {
                        if (task.isSuccessful()) {
                            sendToWebview(jsCallback, "{\"success\":true,\"topic\":\"" + topic + "\",\"message\":\"Subscribed\"}");
                        } else {
                            sendToWebview(jsCallback, "{\"success\":false,\"topic\":\"" + topic + "\",\"error\":\"" + task.getException().getMessage() + "\"}");
                        }
                    }
                });
    }

    /**
     * Unsubscribes from a Firebase topic.
     * Called from JavaScript as: median_fcm.unsubscribeFromTopic(topic, callbackName)
     */
    @JavascriptInterface
    public void unsubscribeFromTopic(String topic, String callback) {
        final String jsCallback = (callback != null && !callback.isEmpty()) ? callback : "console.log";

        FirebaseMessaging.getInstance().unsubscribeFromTopic(topic)
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(Task<Void> task) {
                        if (task.isSuccessful()) {
                            sendToWebview(jsCallback, "{\"success\":true,\"topic\":\"" + topic + "\",\"message\":\"Unsubscribed\"}");
                        } else {
                            sendToWebview(jsCallback, "{\"success\":false,\"topic\":\"" + topic + "\",\"error\":\"" + task.getException().getMessage() + "\"}");
                        }
                    }
                });
    }

    /**
     * Returns notification permission status.
     * Called from JavaScript as: median_fcm.getPermissionStatus(callbackName)
     */
    @JavascriptInterface
    public void getPermissionStatus(String callback) {
        final String jsCallback = (callback != null && !callback.isEmpty()) ? callback : "console.log";

        // On Android, notification permission is granted by default for targetSdk < 33
        // For targetSdk 33+, we would need to check POST_NOTIFICATIONS permission
        boolean granted = true;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            granted = context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }

        String result = "{\"granted\":" + granted + ",\"platform\":\"android\"}";
        sendToWebview(jsCallback, result);
    }

    private void sendTokenToWebview(String callback, String token) {
        try {
            JSONObject json = new JSONObject();
            json.put("token", token);
            json.put("platform", "android");

            String js = String.format(
                    "if (typeof %s === 'function') { %s(%s); } else if (window.median && window.median.fcmTokenReceived) { window.median.fcmTokenReceived(%s); } else { console.log('FCM Token:', %s); }",
                    callback, callback, json.toString(), json.toString(), json.toString()
            );

            mainActivity.runJavascript(js);
        } catch (JSONException e) {
            GNLog.getInstance().logError(TAG, "Error creating token JSON", e);
        }
    }

    private void sendErrorToWebview(String callback, String error) {
        try {
            JSONObject json = new JSONObject();
            json.put("error", error);
            json.put("platform", "android");

            String js = String.format(
                    "if (typeof %s === 'function') { %s(%s); } else { console.error('FCM Error:', %s); }",
                    callback, callback, json.toString(), json.toString()
            );

            mainActivity.runJavascript(js);
        } catch (JSONException e) {
            GNLog.getInstance().logError(TAG, "Error creating error JSON", e);
        }
    }

    private void sendToWebview(String callback, String jsonData) {
        String js = String.format(
                "if (typeof %s === 'function') { %s(%s); } else { console.log('FCM Result:', %s); }",
                callback, callback, jsonData, jsonData
        );

        mainActivity.runJavascript(js);
    }
}
