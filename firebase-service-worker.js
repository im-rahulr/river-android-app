/**
 * Firebase Cloud Messaging Service Worker
 * 
 * This service worker handles background notifications for the River School website.
 * Place this file in your website root: /firebase-service-worker.js
 */

// Firebase SDK imports for service worker
importScripts('https://www.gstatic.com/firebasejs/10.12.0/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/10.12.0/firebase-messaging-compat.js');

// Initialize Firebase (same config as your main app)
// This will be replaced with your actual config from Firebase Console
const firebaseConfig = {
  apiKey: "YOUR_API_KEY",
  authDomain: "river-52121.firebaseapp.com",
  projectId: "river-52121",
  storageBucket: "river-52121.firebasestorage.app",
  messagingSenderId: "745073232966",
  appId: "YOUR_APP_ID"
};

firebase.initializeApp(firebaseConfig);

const messaging = firebase.messaging();

/**
 * Handle background messages
 */
messaging.onBackgroundMessage((payload) => {
  console.log('[SW] Background message received:', payload);

  const notificationTitle = payload.notification?.title || 'River School';
  const notificationOptions = {
    body: payload.notification?.body || payload.data?.message || 'New notification',
    icon: payload.notification?.icon || '/icon.png',
    badge: '/badge.png',
    tag: payload.data?.id || 'default',
    data: payload.data || {},
    requireInteraction: false,
    actions: []
  };

  // Add image if provided
  if (payload.notification?.image) {
    notificationOptions.image = payload.notification.image;
  }

  // Show notification
  return self.registration.showNotification(notificationTitle, notificationOptions);
});

/**
 * Handle notification click
 */
self.addEventListener('notificationclick', (event) => {
  console.log('[SW] Notification clicked:', event);

  const notification = event.notification;
  const data = notification.data || {};
  const url = data.url || data.targetUrl || '/';

  notification.close();

  event.waitUntil(
    clients.matchAll({ type: 'window', includeUncontrolled: true })
      .then((clientList) => {
        // Check if there's already a window open
        for (const client of clientList) {
          if (client.url === url && 'focus' in client) {
            return client.focus();
          }
        }
        // Open new window
        if (clients.openWindow) {
          return clients.openWindow(url);
        }
      })
  );
});

/**
 * Handle push event (for data-only messages)
 */
self.addEventListener('push', (event) => {
  console.log('[SW] Push event:', event);

  if (event.data) {
    const data = event.data.json();
    
    const title = data.notification?.title || data.data?.title || 'River School';
    const options = {
      body: data.notification?.body || data.data?.body || data.data?.message || 'New message',
      icon: '/icon.png',
      data: data.data || {}
    };

    event.waitUntil(
      self.registration.showNotification(title, options)
    );
  }
});

/**
 * Service Worker lifecycle
 */
self.addEventListener('install', (event) => {
  console.log('[SW] Installing...');
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  console.log('[SW] Activating...');
  event.waitUntil(clients.claim());
});

console.log('[SW] Firebase messaging service worker loaded');
