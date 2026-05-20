# 🚨 Accident Detector App

An Android application that automatically detects road accidents 
and alerts emergency contacts with live GPS location.

## Features
- Automatic crash detection using Accelerometer + Gyroscope
- 20-second "Are you OK?" confirmation
- SMS + WhatsApp alerts to all emergency contacts
- Live GPS location sharing
- Manual Panic Button
- Background monitoring

## Tech Stack
- Kotlin
- Android Studio
- Google Play Services
- Material Design 3

## How it works
1. App monitors sensors in background
2. Crash detected → Siren plays + Alert screen opens
3. No response in 20 seconds → SMS + WhatsApp sent automatically

## Setup
1. Clone the repository
2. Open in Android Studio
3. Add emergency contacts in the app
4. Click Start Monitoring
