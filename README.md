# Timer
A minimal standalone Android countdown timer, designed for cooking. No network permission or account. Multiple named timers, custom hours/minutes/seconds, pause/resume, restart and dismiss. Large grey countdown band and red analog needle. New timers start at zero.

Timers persist across app closure. Android exact alarms wake the device and the selected sound rings gradually over 15 seconds using the alarm audio stream. The app tries to select the device's **Timer Beep** tone, falling back to the default alarm sound if it is unavailable. Tap Sound to select a different device sound. Allow notifications and keep timer alerts enabled; Android force-stop and device-specific battery policies can prevent alarms. Use the device's alarm volume controls.

Install via Obtainium using https://github.com/classicfoo/timer . Builds and signed APK releases run entirely on GitHub Actions.
