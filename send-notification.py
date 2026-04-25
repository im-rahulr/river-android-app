"""
Firebase Cloud Messaging - Notification Sender (Python)

Usage:
  python send-notification.py --token <FCM_TOKEN> --title "Hello" --body "World"
  python send-notification.py --topic all-users --title "Announcement" --body "School closed"
  python send-notification.py --token <TOKEN> --title "Alert" --body "Message" --url "https://meta-clone-light.lovable.app/page"

Prerequisites:
  pip install firebase-admin

Setup:
  1. Download service account key from Firebase Console → Project Settings → Service Accounts
  2. Save as serviceAccountKey.json in same directory
  3. NEVER commit serviceAccountKey.json to Git!
"""

import argparse
import json
import os
import sys
from datetime import datetime

try:
    import firebase_admin
    from firebase_admin import credentials, messaging
except ImportError:
    print("Error: firebase-admin not installed!")
    print("Run: pip install firebase-admin")
    sys.exit(1)


def parse_arguments():
    """Parse command line arguments."""
    parser = argparse.ArgumentParser(description='Send FCM notifications')
    parser.add_argument('--token', help='FCM device token')
    parser.add_argument('--topic', help='FCM topic name')
    parser.add_argument('--title', required=True, help='Notification title')
    parser.add_argument('--body', required=True, help='Notification body')
    parser.add_argument('--url', help='URL to open when tapped')
    parser.add_argument('--target-url', dest='targetUrl', help='Alternative URL parameter')
    parser.add_argument('--image', help='Notification image URL')
    parser.add_argument('--type', help='Notification type/category')
    parser.add_argument('--id', help='Notification ID')
    
    return parser.parse_args()


def init_firebase():
    """Initialize Firebase Admin SDK."""
    service_account_path = './serviceAccountKey.json'
    
    if not os.path.exists(service_account_path):
        print("Error: serviceAccountKey.json not found!")
        print("\nPlease download your service account key from Firebase Console:")
        print("  1. Go to https://console.firebase.google.com/project/river-52121/settings/serviceaccounts")
        print("  2. Click 'Generate new private key'")
        print("  3. Save the file as serviceAccountKey.json in this directory")
        print("\nIMPORTANT: Never commit serviceAccountKey.json to Git!")
        sys.exit(1)
    
    try:
        cred = credentials.Certificate(service_account_path)
        firebase_admin.initialize_app(cred, {
            'projectId': 'river-52121'
        })
        return True
    except Exception as e:
        print(f"Error initializing Firebase: {e}")
        sys.exit(1)


def build_notification(args):
    """Build the FCM notification message."""
    
    # Build data payload
    data = {
        'title': args.title,
        'body': args.body,
        'timestamp': datetime.utcnow().isoformat()
    }
    
    if args.url:
        data['url'] = args.url
    if args.targetUrl:
        data['targetUrl'] = args.targetUrl
    if args.image:
        data['image'] = args.image
    if args.type:
        data['type'] = args.type
    if args.id:
        data['id'] = args.id
    
    # Android config
    android_config = messaging.AndroidConfig(
        priority='high',
        notification=messaging.AndroidNotification(
            channel_id='river_default_channel',
            default_sound=True,
            default_vibrate_timings=True
        )
    )
    
    # Web push config
    target_url = args.url or args.targetUrl or 'https://meta-clone-light.lovable.app'
    webpush_config = messaging.WebpushConfig(
        notification=messaging.WebpushNotification(
            icon='/icon.png',
            badge='/badge.png',
            tag=args.id or 'default',
            require_interaction=False
        ),
        fcm_options=messaging.WebpushFCMOptions(
            link=target_url
        )
    )
    
    # Build base message
    notification = messaging.Notification(
        title=args.title,
        body=args.body
    )
    
    message = messaging.Message(
        notification=notification,
        data=data,
        android=android_config,
        webpush=webpush_config
    )
    
    # Set target
    if args.token:
        message.token = args.token
        print(f"Sending to device token: {args.token[:20]}...")
    elif args.topic:
        message.topic = args.topic
        print(f"Sending to topic: {args.topic}")
    
    return message


def send_notification(message):
    """Send the FCM notification."""
    try:
        response = messaging.send(message)
        print(f"✅ Notification sent successfully!")
        print(f"Message ID: {response}")
        return True
    except messaging.ApiCallError as e:
        print(f"❌ API Error: {e}")
        
        error_code = e.code if hasattr(e, 'code') else None
        if error_code == 'invalid-registration-token':
            print("The FCM token is invalid or expired. Please get a new token.")
        elif error_code == 'registration-token-not-registered':
            print("The FCM token is not registered. Device may have uninstalled the app.")
        elif error_code == 'topic-not-found':
            print("The topic does not exist. Create it first by subscribing a device.")
        
        return False
    except Exception as e:
        print(f"❌ Error sending notification: {e}")
        return False


def main():
    args = parse_arguments()
    
    # Validate arguments
    if not args.token and not args.topic:
        print("Error: Either --token or --topic is required")
        sys.exit(1)
    
    # Initialize Firebase
    print("Initializing Firebase...")
    init_firebase()
    
    # Build and send message
    print(f"\nTitle: {args.title}")
    print(f"Body: {args.body}")
    if args.url:
        print(f"URL: {args.url}")
    print()
    
    message = build_notification(args)
    success = send_notification(message)
    
    sys.exit(0 if success else 1)


if __name__ == '__main__':
    main()
