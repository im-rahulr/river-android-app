/**
 * Firebase Cloud Messaging Integration for River School App
 * 
 * This script handles FCM for:
 * 1. Web browsers (using Firebase Web SDK)
 * 2. Android WebView (using median_fcm native bridge)
 * 
 * Place this file in your website root: /firebase-messaging.js
 */

(function() {
  'use strict';

  // Check if running in Android app WebView
  const isAndroidApp = typeof window.median_fcm !== 'undefined';
  const isBrowser = !isAndroidApp;

  // Configuration
  const CONFIG = {
    // VAPID key from Firebase Console → Cloud Messaging → Web Push certificates
    vapidKey: 'BCHdwagVrGMcVNvAnEyyRvNOh_deV8ZBKYuboTVUKDPJjiyc1_PYmmy0G6nRK98LFylVo8hIFRs3zkGFdcXLNOo',
    
    // Your server endpoint to save tokens
    tokenEndpoint: '/api/fcm/token',
    
    // Default callback names
    callbacks: {
      tokenReceived: 'onFcmTokenReceived',
      messageReceived: 'onFcmMessageReceived',
      permissionChanged: 'onFcmPermissionChanged'
    }
  };

  // State
  let fcmToken = null;
  let messaging = null;

  /**
   * Initialize Firebase Messaging
   */
  function init() {
    console.log('[FCM] Initializing... Platform:', isAndroidApp ? 'Android App' : 'Browser');

    if (isAndroidApp) {
      initAndroidBridge();
    } else {
      initBrowserFcm();
    }
  }

  /**
   * Initialize Android WebView bridge
   */
  function initAndroidBridge() {
    console.log('[FCM] Using Android native bridge');

    // Define global callback handlers
    defineCallbacks();

    // Request token on init
    requestToken();

    // Check permission status
    median_fcm.getPermissionStatus(CONFIG.callbacks.permissionChanged);

    // Listen for messages via broadcast (optional enhancement)
    setupMessageListener();
  }

  /**
   * Initialize Browser FCM using Firebase SDK
   */
  function initBrowserFcm() {
    console.log('[FCM] Using Firebase Web SDK');

    if (typeof firebase === 'undefined') {
      console.error('[FCM] Firebase SDK not loaded. Include Firebase scripts first.');
      return;
    }

    try {
      messaging = firebase.messaging();

      // Request permission and get token
      requestBrowserPermission();

      // Handle foreground messages
      messaging.onMessage((payload) => {
        console.log('[FCM] Message received in foreground:', payload);
        handleMessage(payload);
      });

    } catch (error) {
      console.error('[FCM] Failed to initialize:', error);
    }
  }

  /**
   * Request browser notification permission
   */
  async function requestBrowserPermission() {
    try {
      const permission = await Notification.requestPermission();
      
      if (permission === 'granted') {
        console.log('[FCM] Notification permission granted');
        await getBrowserToken();
      } else {
        console.warn('[FCM] Notification permission denied');
        executeCallback(CONFIG.callbacks.permissionChanged, { granted: false });
      }
    } catch (error) {
      console.error('[FCM] Permission error:', error);
    }
  }

  /**
   * Get FCM token for browser
   */
  async function getBrowserToken() {
    try {
      if (!CONFIG.vapidKey || CONFIG.vapidKey === 'YOUR_VAPID_PUBLIC_KEY') {
        console.warn('[FCM] VAPID key not configured. Get it from Firebase Console → Project Settings → Cloud Messaging');
        return;
      }

      const token = await messaging.getToken({ vapidKey: CONFIG.vapidKey });
      
      if (token) {
        fcmToken = token;
        console.log('[FCM] Browser token received:', token);
        executeCallback(CONFIG.callbacks.tokenReceived, { 
          token: token, 
          platform: 'web',
          isAndroid: false 
        });
        sendTokenToServer(token);
      } else {
        console.warn('[FCM] No token available');
      }
    } catch (error) {
      console.error('[FCM] Token error:', error);
    }
  }

  /**
   * Define global callback functions for Android bridge
   */
  function defineCallbacks() {
    // Token received callback
    window[CONFIG.callbacks.tokenReceived] = function(data) {
      console.log('[FCM] Token from Android:', data);
      fcmToken = data.token;
      sendTokenToServer(data.token);
    };

    // Permission status callback
    window[CONFIG.callbacks.permissionChanged] = function(data) {
      console.log('[FCM] Permission status:', data);
    };

    // Message received callback
    window[CONFIG.callbacks.messageReceived] = function(data) {
      console.log('[FCM] Message from Android:', data);
      handleMessage({ data: data });
    };
  }

  /**
   * Setup message listener for in-app messaging
   */
  function setupMessageListener() {
    // The Android app will inject messages via JS when received
    // This is handled by the RiverFirebaseMessagingService
  }

  /**
   * Handle incoming message
   */
  function handleMessage(payload) {
    const { notification, data } = payload;

    // Show browser notification if in browser
    if (isBrowser && notification && 'Notification' in window) {
      new Notification(notification.title, {
        body: notification.body,
        icon: '/icon.png',
        data: data
      });
    }

    // Execute user callback
    if (typeof window.onRiverNotification === 'function') {
      window.onRiverNotification({
        title: notification?.title || data?.title,
        body: notification?.body || data?.body || data?.message,
        data: data,
        url: data?.url || data?.targetUrl
      });
    }
  }

  /**
   * Send token to your server for storage
   */
  async function sendTokenToServer(token) {
    try {
      const response = await fetch(CONFIG.tokenEndpoint, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          token: token,
          platform: isAndroidApp ? 'android' : 'web',
          timestamp: new Date().toISOString()
        })
      });

      if (response.ok) {
        console.log('[FCM] Token sent to server');
      } else {
        console.error('[FCM] Server error:', response.status);
      }
    } catch (error) {
      console.error('[FCM] Failed to send token:', error);
    }
  }

  /**
   * Execute a callback function
   */
  function executeCallback(callbackName, data) {
    if (typeof window[callbackName] === 'function') {
      window[callbackName](data);
    } else {
      console.log('[FCM] Callback not defined:', callbackName, 'Data:', data);
    }
  }

  /**
   * PUBLIC API
   */

  // Request FCM token
  window.requestFcmToken = function(callback) {
    const cb = callback || CONFIG.callbacks.tokenReceived;
    
    if (isAndroidApp) {
      median_fcm.getToken(cb);
    } else {
      if (messaging) {
        getBrowserToken().then(() => {
          executeCallback(cb, { token: fcmToken, platform: 'web' });
        });
      }
    }
  };

  // Delete FCM token
  window.deleteFcmToken = function(callback) {
    const cb = callback || 'console.log';
    
    if (isAndroidApp) {
      median_fcm.deleteToken(cb);
    } else {
      if (messaging) {
        messaging.deleteToken().then(() => {
          fcmToken = null;
          executeCallback(cb, { success: true });
        });
      }
    }
  };

  // Subscribe to topic
  window.subscribeToFcmTopic = function(topic, callback) {
    const cb = callback || 'console.log';
    
    if (isAndroidApp) {
      median_fcm.subscribeToTopic(topic, cb);
    } else {
      // Browser doesn't support topics directly - handle on server
      console.log('[FCM] Browser topic subscription handled server-side');
    }
  };

  // Unsubscribe from topic
  window.unsubscribeFromFcmTopic = function(topic, callback) {
    const cb = callback || 'console.log';
    
    if (isAndroidApp) {
      median_fcm.unsubscribeFromTopic(topic, cb);
    } else {
      console.log('[FCM] Browser topic unsubscription handled server-side');
    }
  };

  // Get permission status
  window.getFcmPermissionStatus = function(callback) {
    const cb = callback || CONFIG.callbacks.permissionChanged;
    
    if (isAndroidApp) {
      median_fcm.getPermissionStatus(cb);
    } else {
      if ('Notification' in window) {
        const granted = Notification.permission === 'granted';
        executeCallback(cb, { granted: granted, platform: 'web' });
      }
    }
  };

  // Check if running in Android app
  window.isRiverAndroidApp = function() {
    return isAndroidApp;
  };

  // Get current token
  window.getCurrentFcmToken = function() {
    return fcmToken;
  };

  // Initialize on load
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }

  // Also expose init for manual calling
  window.initRiverFcm = init;

  console.log('[FCM] Module loaded. Call initRiverFcm() or wait for auto-init.');

})();
