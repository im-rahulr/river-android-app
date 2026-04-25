# Firebase Cloud Messaging Setup for River Website

## Overview

This guide sets up Firebase notifications for the River School website (`https://meta-clone-light.lovable.app`) so it can receive push notifications through the Android app wrapper.

## Sender ID
- **Project Number**: `745073232966`
- **Project ID**: `river-52121`

---

## Step 1: Add Firebase to Your Website

### 1.1 Get Firebase Config from Console
1. Go to [Firebase Console](https://console.firebase.google.com)
2. Select project `river-52121`
3. Click the gear icon → Project settings
4. Under "Your apps", click the web icon `</>` to add a web app
5. Register app with nickname "River Web"
6. Copy the Firebase config object (you'll need it for Step 2)

### 1.2 Add Firebase SDK to Your Website

Add this to your HTML `<head>`:
```html
<!-- Firebase SDK -->
<script src="https://www.gstatic.com/firebasejs/10.12.0/firebase-app-compat.js"></script>
<script src="https://www.gstatic.com/firebasejs/10.12.0/firebase-messaging-compat.js"></script>
```

---

## Step 2: Copy the JavaScript Bridge Files

Copy these files from this Android project to your website:

1. **`firebase-messaging.js`** - Main FCM integration
2. **`firebase-service-worker.js`** - Service worker for background notifications

Place them in your website's root directory (or `/static/` folder).

---

## Step 3: Initialize Firebase on Your Website

Add this script to your website's main HTML or JS entry point:

```javascript
// Initialize Firebase with your config
const firebaseConfig = {
  apiKey: "YOUR_API_KEY",
  authDomain: "river-52121.firebaseapp.com",
  projectId: "river-52121",
  storageBucket: "river-52121.firebasestorage.app",
  messagingSenderId: "745073232966",
  appId: "YOUR_APP_ID"  // From Firebase console when you register the web app
};

// Initialize Firebase
firebase.initializeApp(firebaseConfig);

// Register service worker for background notifications
if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('/firebase-service-worker.js')
    .then((registration) => {
      console.log('Service Worker registered:', registration);
    })
    .catch((err) => {
      console.error('Service Worker registration failed:', err);
    });
}
```

---

## Step 4: Android App Integration

When running inside the Android app, the website uses the `median_fcm` JavaScript bridge automatically.

### Available JavaScript APIs:

| Function | Description | Example |
|----------|-------------|---------|
| `median_fcm.getToken(callback)` | Get FCM token | `median_fcm.getToken('handleToken')` |
| `median_fcm.deleteToken(callback)` | Delete current token | `median_fcm.deleteToken('handleResult')` |
| `median_fcm.subscribeToTopic(topic, callback)` | Subscribe to topic | `median_fcm.subscribeToTopic('news', 'handleResult')` |
| `median_fcm.unsubscribeFromTopic(topic, callback)` | Unsubscribe from topic | `median_fcm.unsubscribeFromTopic('news', 'handleResult')` |
| `median_fcm.getPermissionStatus(callback)` | Check notification permission | `median_fcm.getPermissionStatus('handleStatus')` |

### Example Usage on Your Website:

```javascript
// Check if running in Android app
const isAndroidApp = window.median_fcm !== undefined;

function initNotifications() {
  if (isAndroidApp) {
    // Running in Android WebView - use native bridge
    median_fcm.getToken('onFcmToken');
    median_fcm.getPermissionStatus('onPermissionStatus');
  } else {
    // Running in regular browser - use Firebase Web SDK
    // See firebase-messaging.js for implementation
  }
}

// Callback handlers
defineCallback('onFcmToken', function(data) {
  console.log('FCM Token:', data.token);
  // Send token to your server for storing
  sendTokenToServer(data.token);
});

defineCallback('onPermissionStatus', function(data) {
  console.log('Notification permission:', data.granted);
});

// Helper to define callbacks that work with the bridge
function defineCallback(name, fn) {
  window[name] = fn;
}
```

---

## Step 5: Send Notifications from Server

Use the provided `send-notification.js` (Node.js) or `send-notification.py` (Python) scripts to send notifications.

### Required: Service Account Key

1. Go to Firebase Console → Project Settings → Service Accounts
2. Click "Generate new private key"
3. Save the JSON file as `serviceAccountKey.json`
4. **Never commit this file to Git!**

### Send to Specific Device:
```bash
node send-notification.js --token <FCM_TOKEN> --title "Hello" --body "World"
```

### Send to Topic:
```bash
node send-notification.js --topic all-users --title "Announcement" --body "School closed today"
```

---

## Notification Payload Format

### For Android App (via WebView bridge):

```json
{
  "to": "<FCM_TOKEN>",
  "notification": {
    "title": "River School",
    "body": "New announcement posted",
    "image": "https://example.com/image.png"
  },
  "data": {
    "url": "https://meta-clone-light.lovable.app/announcements/123",
    "type": "announcement",
    "id": "123"
  }
}
```

### Data Fields Supported:
- `title` - Notification title
- `body` / `message` - Notification body
- `url` / `targetUrl` - URL to open when tapped
- `image` - Image URL for notification

---

## Testing Notifications

### Test from Firebase Console:
1. Go to Firebase Console → Cloud Messaging
2. Click "Send your first message" or "New notification"
3. Target your test device by FCM token

### Test cURL:
```bash
curl -X POST https://fcm.googleapis.com/fcm/send \
  -H "Authorization: key=YOUR_SERVER_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "to": "<FCM_TOKEN>",
    "notification": {
      "title": "Test",
      "body": "Hello from River!"
    },
    "data": {
      "url": "https://meta-clone-light.lovable.app"
    }
  }'
```

---

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Token not received | Ensure app has notification permissions in Android settings |
| Notifications not showing in foreground | This is expected - add `data` payload for foreground handling |
| Web notifications not working | Check browser permission, ensure service worker is registered |
| Android notifications delayed | Check FCM service in AndroidManifest.xml |

---

## File Structure Summary

Add to your website:
```
/
├── index.html (or main entry)
├── firebase-messaging.js         ← Copy from this repo
├── firebase-service-worker.js    ← Copy from this repo
└── (Firebase config in your JS)
```

Server-side:
```
├── send-notification.js          ← For Node.js backend
├── send-notification.py          ← For Python backend
└── serviceAccountKey.json        ← Download from Firebase Console (KEEP SECRET)
```

---

## Next Steps

1. **Register web app** in Firebase Console to get web config
2. **Copy JS files** to your website
3. **Test locally** using the provided scripts
4. **Deploy** updated website to Netlify
5. **Test on Android** by reinstalling the app
