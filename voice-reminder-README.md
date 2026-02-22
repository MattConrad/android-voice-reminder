# Voice Reminder

A single-purpose Android app that converts voice input into native device alarms/timers with minimal friction.

**Say** "remind me in 30 minutes to wash the cat" → **Get** a native Clock timer set for 30 minutes labeled "Wash the cat", with TTS confirmation "Reminder set: Wash the cat. Timer for 30 minutes." → App auto-closes.

## Architecture

```
┌─────────────────────────────────────────────┐
│              TRIGGER LAYER                   │
│  ┌─────────┐ ┌──────────┐ ┌──────────────┐  │
│  │ App Icon│ │QS Tile   │ │VolUp×2       │  │
│  │ (tap)   │ │(swipe+tap│ │(Accessibility│  │
│  │         │ │ from lock)│ │ Service)     │  │
│  └────┬────┘ └────┬─────┘ └──────┬───────┘  │
│       └───────────┼──────────────┘           │
│                   ▼                          │
│   Intent: com.voicereminder.START_LISTENING  │
├─────────────────────────────────────────────┤
│              CORE APP                        │
│  ┌──────────────┐    ┌──────────────────┐    │
│  │SpeechRecognizer│──▶│ ReminderParser  │    │
│  │(voice → text)│    │ (NLP: text →    │    │
│  └──────────────┘    │  time + label)  │    │
│                      └───────┬──────────┘    │
│                              ▼               │
│                ┌──────────────────────┐       │
│                │ AlarmClock Intent    │       │
│                │ ACTION_SET_TIMER or  │       │
│                │ ACTION_SET_ALARM     │       │
│                └──────────┬───────────┘       │
│                           ▼                  │
│                ┌──────────────────────┐       │
│                │ TextToSpeech confirm │       │
│                │ + auto-close         │       │
│                └──────────────────────┘       │
├─────────────────────────────────────────────┤
│              NATIVE OS                       │
│  Clock app receives the alarm/timer intent   │
│  and handles the actual notification.        │
└─────────────────────────────────────────────┘
```

## Setup

1. **Open in Android Studio** — File → Open → select the `voice-reminder` directory.

2. **Sync Gradle** — Android Studio should prompt you automatically.

3. **Run on device** — Select your phone and hit Run. (Emulator won't have a real mic or Clock app, so use a physical device.)

4. **Grant permissions** — The app will ask for microphone permission on first launch.

## Trigger Options

### Option A: Just open the app
Tap the app icon. Tap the mic button. Speak.

### Option B: Quick Settings Tile (recommended starting point)
1. Swipe down from the top of your screen to open Quick Settings.
2. Tap the pencil/edit icon to customize tiles.
3. Find "Voice Reminder" and drag it to your active tiles.
4. Now you can swipe down and tap the tile — even from the lock screen — to jump straight into listening mode.

### Option C: Volume Button Double-Press
1. Go to Settings → Accessibility.
2. Find "Voice Reminder" and enable it.
3. Android will warn you about accessibility permissions — this is normal. The service *only* listens for the volume-up key; it doesn't read screen content.
4. Now double-press Volume Up from anywhere (even lock screen) to launch directly into listening mode.

### Option D: Tasker / External Automation
Send this intent from Tasker, MacroDroid, or any automation tool:
- **Action:** `com.voicereminder.START_LISTENING`
- **Package:** `com.voicereminder`
- **Class:** `com.voicereminder.MainActivity`

This lets you bind it to NFC tags, Bluetooth buttons, shake gestures, etc.

## Supported Voice Patterns

**Relative time (sets a countdown timer):**
- "Remind me in 30 minutes to wash the cat"
- "In an hour to call mom"
- "In 2 hours and 30 minutes to check the oven"
- "In an hour and a half to take a break"

**Absolute time (sets an alarm):**
- "Remind me at 4:30 PM to wash the cat"
- "At 3 PM to pick up groceries"
- "At 16:30 check the mail"

**Bare duration:**
- "30 minutes wash the cat"
- "1 hour take out the trash"

## How It Works Under the Hood

The app does **not** manage its own reminders or notifications. Instead, it delegates to Android's built-in Clock app via `ACTION_SET_TIMER` (for relative durations) or `ACTION_SET_ALARM` (for absolute times) with `EXTRA_SKIP_UI = true`. This means:

- Reminders survive app uninstall, reboot, etc.
- They show up in your Clock app's timer/alarm list
- They use the system's notification and sound infrastructure
- Zero background services running

## Customization Ideas

- **Change the double-press key:** Edit `ButtonAccessibilityService.kt` — swap `KEYCODE_VOLUME_UP` for `KEYCODE_VOLUME_DOWN` or another key.
- **Change the double-press speed:** Adjust `doublePressThreshold` (currently 400ms).
- **Add more NLP patterns:** Extend `ReminderParser.kt` — the parser is pure regex, easy to add new patterns.
- **Skip TTS confirmation:** Remove the `speak()` call in `setAlarm()` and go straight to `finishAndRemoveTask()`.
- **Keep the app open:** Remove the `finishAndRemoveTask()` call to stay open for multiple reminders.

## File Overview

| File | Purpose |
|------|---------|
| `MainActivity.kt` | Single-activity app: mic button, speech recognition, alarm setting, TTS |
| `ReminderParser.kt` | NLP: converts natural language to time + label |
| `ReminderTileService.kt` | Quick Settings tile that launches listening mode |
| `ButtonAccessibilityService.kt` | Volume-up double-press trigger |
| `activity_main.xml` | Layout: one big mic button, status text |
| `accessibility_config.xml` | Tells Android the accessibility service only wants key events |
