/**
 * Firebase Cloud Messaging - Notification Sender (Node.js)
 * 
 * Usage:
 *   node send-notification.js --token <FCM_TOKEN> --title "Hello" --body "World"
 *   node send-notification.js --topic all-users --title "Announcement" --body "School closed"
 *   node send-notification.js --token <TOKEN> --title "Alert" --body "Message" --url "https://meta-clone-light.lovable.app/page"
 * 
 * Prerequisites:
 *   npm install firebase-admin
 * 
 * Setup:
 *   1. Download service account key from Firebase Console → Project Settings → Service Accounts
 *   2. Save as serviceAccountKey.json in same directory
 *   3. NEVER commit serviceAccountKey.json to Git!
 */

const admin = require('firebase-admin');
const path = require('path');

// Parse command line arguments
function parseArgs() {
  const args = process.argv.slice(2);
  const options = {};
  
  for (let i = 0; i < args.length; i += 2) {
    const key = args[i].replace('--', '');
    const value = args[i + 1];
    options[key] = value;
  }
  
  return options;
}

const args = parseArgs();

// Validate arguments
if (!args.token && !args.topic) {
  console.error('Error: Either --token or --topic is required');
  console.log('Usage:');
  console.log('  node send-notification.js --token <FCM_TOKEN> --title "Hello" --body "World"');
  console.log('  node send-notification.js --topic all-users --title "Announcement" --body "School closed"');
  process.exit(1);
}

if (!args.title || !args.body) {
  console.error('Error: --title and --body are required');
  process.exit(1);
}

// Initialize Firebase Admin
let serviceAccount;
try {
  serviceAccount = require('./serviceAccountKey.json');
} catch (error) {
  console.error('Error: serviceAccountKey.json not found!');
  console.log('Please download your service account key from Firebase Console:');
  console.log('  1. Go to https://console.firebase.google.com/project/river-52121/settings/serviceaccounts');
  console.log('  2. Click "Generate new private key"');
  console.log('  3. Save the file as serviceAccountKey.json in this directory');
  process.exit(1);
}

admin.initializeApp({
  credential: admin.credential.cert(serviceAccount),
  projectId: 'river-52121'
});

// Build message
const message = {
  notification: {
    title: args.title,
    body: args.body,
  },
  data: {
    title: args.title,
    body: args.body,
    ...(args.url && { url: args.url }),
    ...(args.targetUrl && { targetUrl: args.targetUrl }),
    ...(args.image && { image: args.image }),
    ...(args.type && { type: args.type }),
    ...(args.id && { id: args.id }),
    timestamp: new Date().toISOString()
  },
  android: {
    notification: {
      channelId: 'river_default_channel',
      priority: 'high',
      defaultSound: true,
      defaultVibrateTimings: true
    }
  },
  webpush: {
    notification: {
      icon: '/icon.png',
      badge: '/badge.png',
      tag: args.id || 'default',
      requireInteraction: false,
      actions: []
    },
    fcmOptions: {
      link: args.url || args.targetUrl || 'https://meta-clone-light.lovable.app'
    }
  }
};

// Set target
try {
  if (args.token) {
    message.token = args.token;
    console.log('Sending to device token:', args.token.substring(0, 20) + '...');
  } else if (args.topic) {
    message.topic = args.topic;
    console.log('Sending to topic:', args.topic);
  }

  console.log('Title:', args.title);
  console.log('Body:', args.body);
  if (args.url) console.log('URL:', args.url);
  console.log('');

  // Send message
  admin.messaging().send(message)
    .then((response) => {
      console.log('✅ Notification sent successfully!');
      console.log('Message ID:', response);
      process.exit(0);
    })
    .catch((error) => {
      console.error('❌ Error sending notification:', error.message);
      
      if (error.code === 'messaging/invalid-registration-token') {
        console.log('The FCM token is invalid or expired. Please get a new token.');
      } else if (error.code === 'messaging/registration-token-not-registered') {
        console.log('The FCM token is not registered. Device may have uninstalled the app.');
      } else if (error.code === 'messaging/topic-not-found') {
        console.log('The topic does not exist. Create it first by subscribing a device.');
      }
      
      process.exit(1);
    });

} catch (error) {
  console.error('Error building message:', error);
  process.exit(1);
}
