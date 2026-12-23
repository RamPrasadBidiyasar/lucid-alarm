<p align="center">
  <img src="docs/icon.png" width="112" alt="WakeUp icon">
</p>

<h1 align="center">WakeUp</h1>

<p align="center">
  A personal alarm for Android that keeps ringing until you prove you are out of bed.<br>
  Quiet and minimal all day. Impossible to ignore at 6:00.
</p>

## Screens

<table>
  <tr>
    <td align="center"><img src="docs/screens/home.png" width="230" alt="Home"><br><sub><b>Home</b><br>The next alarm is the hero</sub></td>
    <td align="center"><img src="docs/screens/ringing.png" width="230" alt="Ringing"><br><sub><b>Ringing</b><br>Two clearly scoped actions</sub></td>
    <td align="center"><img src="docs/screens/math.png" width="230" alt="Math mission"><br><sub><b>Math mission</b><br>Quiet while you solve</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screens/dismissed.png" width="230" alt="Ring stopped"><br><sub><b>Ring stopped</b><br>Not awake until you confirm</sub></td>
    <td align="center"><img src="docs/screens/cleared.png" width="230" alt="Day completed"><br><sub><b>Day completed</b><br>Rest of today cancelled, tomorrow armed</sub></td>
    <td align="center"><img src="docs/screens/missions.png" width="230" alt="Missions"><br><sub><b>Missions</b><br>Pick how to stop and confirm</sub></td>
  </tr>
</table>

<sub>These are the design mockups the app was built from. The app follows them closely, but uses
your phone's system font instead of Sora and Inter.</sub>

## How a morning works

```
Ring 1 starts quiet and gets louder ──► Solve a mission ─► That ring stops
        │                                                       │
        │                              the next ring still comes in 5 minutes
        ▼                                                       ▼
   Get up and walk 40 steps ───────────────────► every remaining ring is cancelled
                                                         tomorrow's routine arms itself
                                                         two short walking checks, 5 and 15 min later
```

- A **routine** rings from a start time at a fixed interval until a hard stop, on the days you choose.
  Example: 6:00 AM, every 5 minutes, until 9:00 AM, Monday to Friday.
- The siren **starts quiet and rises to full volume in about 2 minutes**, and keeps ringing until you
  stop it. Pick a siren, beacon or chime.
- **Solving a mission** (math, typing or shake, mixed on every ring) stops only the current ring. The siren is quiet for
  60 seconds while you solve, and each correct step restarts those 60 seconds.
- **Confirming you are awake** cancels every remaining ring for the day and arms tomorrow's routine.
  By default you walk 40 steps with the phone. A ringing siren goes quiet while you walk and returns
  if you stop. You can choose a QR code, any barcode or an NFC tag instead. Typing and holding are
  still there, but they are easy to do in bed.
- Two **stay-awake checks** come about 5 and 15 minutes after you confirm. Walk 15 steps within
  2 minutes or the rings resume. They can be switched off in Settings.
- **Nothing is asked twice.** After one solved mission, later rings that day open the walk directly.
  A ring that comes while you are walking or solving never closes that screen or resets your steps.
- The **emergency stop** silences the current ring only. The next one still comes.
- **Skip** tomorrow's alarm from Home, or **pause** all alarms until a date in Settings.
- A quiet **battery nudge** appears in the 8 hours before the alarm, only if the phone is low and
  not charging.
- The last 7 mornings are shown as dots when you tap the "Awake at…" line on Home.
- Settings shows which Android permissions are missing, and never claims the alarm is guaranteed
  when they are.

Plain Android framework code in Java, built with Maven. No AndroidX, no Gradle.

## Build the APK

```bash
./build-apk.sh                 # builds dist/WakeUp.apk
./build-apk.sh --install       # also installs it on a connected phone (USB debugging on)
./build-apk.sh --skip-tests    # skip the unit tests
```

Needs a JDK (11 or newer) and Maven. If the Android SDK is missing the script offers to install it
with `scripts/setup-sdk.sh` (command-line tools, platform 30, build-tools 30.0.3, about 300 MB).

On an Apple Silicon Mac the SDK's `aapt` is an Intel binary, so Rosetta must be installed once:
`softwareupdate --install-rosetta --agree-to-license`. The script checks for this and says so.

The APK is a release build (not debuggable), signed with a key the script creates the first time in
`~/.config/wakeup`. Back that folder up: an updated app can only replace an installed one if it is
signed with the same key.

To install by hand: copy `dist/WakeUp.apk` to the phone and open it, allowing installs from
that source.

## After installing

1. Open the app and answer the pop-ups. It asks for physical activity (to count steps),
   notifications and battery use, and opens the right page for anything Android has no pop-up for.
2. Open a routine and tap **Preview this routine** in the daytime, to check your steps are counted.
3. Lock the phone and run **Test a real alarm in 1 minute**. That is the only real proof it works.
   A test never cancels the real day.

## Project layout

```
src/main/java/com/wakeup
  model/        Plan, the routine data class
  data/         PlanStore (saved routines), MorningState (what happened today, settings)
  alarm/        Scheduler, AlarmReceiver, ReminderReceiver, BootReceiver, RingService, SirenPlayer,
                Awake, StayAwake, BedtimeCheck, Reliability
  steps/        StepCounter, StepRhythm (steps from the motion sensor when needed)
  util/         Fmt, time formatting
  ui/           UI design tokens and factories, BaseActivity, PermissionFlow, Rows, Segmented, Paste
  ui/widget/    Custom views: IconView, SwitchView, PulseView, CheckView, VolumeBars, ScanFrameView
  ui/sheet/     Bottom sheets: Sheet, TimeSheet, FixSheet, HistorySheet
  ui/screen/    One Activity per screen
src/main/res    Theme, transitions, launcher icon
src/test/java   Unit tests for ring times, step counting, mixed missions and formatting
docs/           Icon and screen images used by this README
scripts/        setup-sdk.sh
build-apk.sh    One command to an APK
```

## How a ring is delivered

Only the next ring is scheduled, with `AlarmManager.setAlarmClock()`. When it fires,
`AlarmReceiver` schedules the following ring first, then starts `RingService`, which plays the
siren on the alarm audio stream and shows `RingActivity` over the lock screen. A crash can never
break the chain, and `BootReceiver` re-arms after a reboot or a clock change.

## Known limits

- Android cannot be forced past the phone's hardware maximum volume, and the app cannot stop you
  from powering off or force-stopping it. Use the reliability screen and test the alarm.
- Moving the phone in a steady walking rhythm by hand can still fool the step counter.
- Built against platform 30 so the old Maven Android plugin works. Newer permission checks
  (exact alarms, full-screen intent) are called by reflection.
- Not yet proven over a long run of real mornings. Keep a backup alarm for the first few nights.
