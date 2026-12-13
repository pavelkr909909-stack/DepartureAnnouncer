Small apk I have created using Claude for private use.
It helps not to be late for bus, train, meeting etc. 
It takes only 2 params: minute of event (for example if bus is leaving at 15:32 you have to put in 32) and how often it should announce the time left 
Then you press start and every minute (or every 5 min , 10 min etc) 
it says "Ola it is 10 (9,8,7...) min left. 
It works, I use it. 

## 3. Defect  Backlog   (TBD)

| ID | Defect | Description  | Priority |
| :--- | :--- | :--- | :--- |
| **DF-01** | **Wrong file is played** | This is in relation to BL-02. No matter what file is picked by file picker, system plays the first file on folder in date order. | High |
## 4. Product Backlog   (TBD)

The following features are scoped for upcoming iterations to improve user experience, security, and administrative efficiency:

| ID | Feature / User Story | Description & Acceptance Criteria | Priority |
| :--- | :--- | :--- | :--- |
| **BL-01** | **Frequent announcement when time is up** | If there is less then 10 min left till departure time make announcement every 1 min, no matter what frequency is set in texbox. | High |
| **BL-02** | **Add Railway Sound** | Add file picker for mp3 files that will be played before announsement . | High |


\
\


<br>

<br>

<br>

<br>

  
  
  
  


## 5 Manual tests Sunny Day/Rainy Day
# Departure announcer: manual test plan

## Common preconditions (apply to every test unless stated)

- Android 13+ device (repeat key tests on Android 12 or lower)
- App installed, media volume about 50%, Do Not Disturb off
- Two short audio files on the device: `chime.mp3` (~2 s) and `alert.mp3` (~3 s)
- A reference clock you can see (watch or second phone)
- Clean start: App info > Storage > Clear data, notification permission reset

## Common cleanup (after every test)

- Tap "Stop announcing", or tap Stop in the notification
- Confirm the notification is gone
- Clear app data if the next test needs a first-run state
- Reset media volume and re-enable anything you disabled (TTS engine, notifications, battery setting)

---

# Sunny day (happy path)

## S1. First launch defaults

**Precondition:** fresh install, app data cleared.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Open the app | Departure minute is 45, add field empty and checkbox unticked | |
| 2 | Check repeat and auto-switch | Repeat is "1 minute", auto-switch is ticked | |
| 3 | Check button and status | Button is gray and says "Start announcing", status says "Stopped." | |
| 4 | Check info row | Time, Cur Min and Left (0 to 59) are shown and refresh about every 5 s | |
| 5 | Check file boxes | Both say "No file selected" and are unticked | |
|---|------|-----------------|-----------|
| 6 | **Cleanup:** none | | |

## S2. Start with an absolute departure minute

**Precondition:** notification permission granted, battery-optimization prompt accepted, current time about :10.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure to current minute + 30, repeat 1 minute | Fields accept the values | |
| 2 | Press Start | Button turns orange and says "Stop announcing", status says "Running. It keeps going with the screen off." | |
| 3 | Check notification | "Departure announcer running" with "Departure at minute X, every 1 min" | |
| 4 | Listen | Within a few seconds: "ola! Current is N and it is 30 left" | |
| 5 | Wait 2 minutes | Same announcement every minute, left value drops by 1 each time | |
|---|------|-----------------|-----------|
| 6 | **Cleanup:** common | Service stops, notification is gone | |

## S3. Add-minutes mode

**Precondition:** as S2.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Type 20 in "Add minutes" | Checkbox ticks automatically | |
| 2 | Press Start | Departure field becomes (current minute + 20) % 60 | |
| 3 | Read the status | "Running. Now N + 20 = S, departure minute D", with "(over the full hour)" if the sum is over 59 | |
| 4 | Check Left and listen | Left is 20, first announcement says 20 left | |
|---|------|-----------------|-----------|
| 5 | **Cleanup:** common | Service stops, notification is gone | |

## S4. Repeat interval of 5 minutes

**Precondition:** as S2.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure = now + 40, repeat 5 minutes, auto-switch ticked | Fields accept the values | |
| 2 | Press Start | First announcement is immediate | |
| 3 | Wait 5 minutes | Next announcement comes 5 minutes later (±2 s) and says 5 less left | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** common | Service stops, notification is gone | |

## S5. Auto-switch to 1-minute interval

**Precondition:** auto-switch ticked, repeat 5 minutes.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure = now + 12, press Start | First announcement says 12 left | |
| 2 | Wait while 10 or more remain | Announcements come every 5 minutes | |
| 3 | Wait until fewer than 10 remain | Announcements come every minute (at exactly 10 left it is still the 5-minute interval) | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** common | Service stops, notification is gone | |

## S6. File 1 plays before each announcement

**Precondition:** none beyond common.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Tap Pick on File 1 and choose `chime.mp3` | File name shows, box ticks itself, status says "Loaded: chime.mp3" | |
| 2 | Press Start with any valid departure | Chime plays fully, then the voice speaks | |
| 3 | Wait for the next announcement | Chime then voice again | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** common, then untick File 1 | Service stops, File 1 unticked | |

## S7. File 2 plays once at 10 minutes or less

**Precondition:** File 1 = `chime.mp3`, File 2 = `alert.mp3`, both ticked.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure = now + 12, repeat 1 minute, press Start | Chime, then voice (12 left) | |
| 2 | Wait until 10 left or fewer | First such announcement: alert, then chime, then voice | |
| 3 | Wait for the following announcements | Chime, then voice only; the alert does not repeat | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** common | Service stops, notification is gone | |

## S8. Screen off and locked

**Precondition:** as S2, repeat 1 minute.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Press Start | Announcing begins | |
| 2 | Lock the phone and wait 5 minutes | Announcements keep coming on time through the locked screen | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** unlock, stop the service | Service stops, notification is gone | |

## S9. Stop from the app

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Tap "Stop announcing" | Speech stops, notification disappears | |
| 2 | Check the UI | Button is gray and says "Start announcing", status says "Stopped." | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** none | | |

## S10. Stop from the notification

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Tap "Stop" in the notification | Service stops, notification is gone | |
| 2 | Reopen the app | Shows "Start announcing" in gray | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** none | | |

## S11. Settings persistence

**Precondition:** Files 1 and 2 picked and ticked.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Force-stop the app and reopen it | Both file names shown, boxes keep their state | |
| 2 | Untick File 2, force-stop, reopen | File 2 stays unticked | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** clear app data | App returns to first-run state | |

## S12. Over the full hour wording

**Precondition:** current time is about :50.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure minute = 10, press Start | Announcement says "there are 20 minutes left and we go over the full hour" | |
| 2 | Wait until the clock passes :00 | Wording switches to "it is N left" | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** common | Service stops, notification is gone | |

---

# Rainy day (negative, edge and environment)

## R1. Invalid departure minute

**Precondition:** app open, service stopped.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Enter 60, press Start | Status "Enter a minute between 0 and 59.", no service, no notification | |
| 2 | Clear the field, press Start | Same message | |
| 3 | Enter 99, press Start | Same message | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** reset the field to 45 | | |

## R2. Invalid add-minutes input

**Precondition:** app open, service stopped.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Type 60 in "Add minutes", press Start | Status "Enter minutes to add between 0 and 59.", service does not start | |
| 2 | Clear the field, tick the checkbox manually, press Start | Status "Enter minutes to add, or untick the box.", service does not start | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** untick the checkbox | | |

## R3. Notification permission denied (Android 13+)

**Precondition:** fresh install.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Press Start | Permission dialog appears, status says "Allow notifications, then press Start again." | |
| 2 | Tap "Don't allow", press Start again | Service does not run | |
| 3 | Grant permission in system settings, press Start | Service runs normally | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** reset permissions, common | | |

## R4. Battery-optimization prompt declined

**Precondition:** battery optimization not yet exempted.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Press Start, choose "Deny" in the system dialog | Service still starts | |
| 2 | Run 30 minutes with the screen off | Note whether announcements stay on time (compare with R17) | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** common | | |

## R5. Auto-switch warning dialog

**Precondition:** auto-switch ticked.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Untick auto-switch, tap "No" | Stays ticked | |
| 2 | Untick again, tap "Yes" | Becomes unticked | |
| 3 | Re-tick | No dialog appears | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** re-tick auto-switch | | |

## R6. Auto-switch off

**Precondition:** auto-switch unticked (confirmed), repeat 5 minutes.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure = now + 8, press Start | First announcement says 8 left | |
| 2 | Wait through the next announcements | They stay at 5-minute intervals even under 10 minutes left | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** re-tick auto-switch, common | | |

## R7. File picker cancelled

**Precondition:** app open.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Tap Pick | File chooser opens | |
| 2 | Press Back without choosing | No change to file name, checkbox or status, no crash | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** none | | |

## R8. Unplayable or wrong file type

**Precondition:** a `.txt` file and a corrupt `.mp3` on the device.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Pick the `.txt` or corrupt `.mp3` as File 1 | File is accepted by the picker | |
| 2 | Press Start | No crash; file fails silently and the voice announcement still plays | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** untick the file, common | | |

## R9. Source file deleted after picking

**Precondition:** `chime.mp3` picked as File 1.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Delete the original `chime.mp3` from the phone | | |
| 2 | Press Start | Chime still plays, because the app keeps its own copy | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** clear app data | | |

## R10. Replacing a picked file

**Precondition:** `chime.mp3` picked as File 1.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Pick `alert.mp3` for File 1 | Name updates to `alert.mp3` | |
| 2 | Press Start | Only the new audio plays | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** clear app data | | |

## R11. Other audio playing

**Precondition:** music playing in another app.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Start with a 1-minute interval | Music ducks while the announcement plays | |
| 2 | Wait for the announcement to finish | Music returns to normal volume | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** stop the music, common | | |

## R12. Phone call or other focus-taking app

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Receive a call (or start a navigation app) | No crash | |
| 2 | End the call / close the app | Announcements continue or pause without breaking afterward (note behavior) | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** end the call, common | | |

## R13. Silent or zero volume

**Precondition:** media volume set to 0.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Press Start | Nothing is heard, but notification and running state appear normally | |
| 2 | Raise the volume | Sound returns at the next interval | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** restore volume | | |

## R14. No text-to-speech engine

**Precondition:** TTS engine disabled in system settings (or none installed).

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Press Start | Service stops itself shortly after starting, no hang or crash | |
| 2 | Return to the app | Notification is gone, app shows "Start announcing" | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** re-enable the TTS engine | | |

## R15. Boundary minutes

**Precondition:** app open, service stopped.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Set departure = current minute, press Start | Left 0, "it is 0 left" | |
| 2 | Stop, set departure = current minute - 1, press Start | Left 59, with "we go over the full hour" wording | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** common | | |

## R16. Pressing Start twice or changing values while running

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Change the departure and repeat interval | | |
| 2 | Press Stop, then Start | Only one notification and one set of announcements, new values take effect, no double speech | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** common | | |

## R17. Long run with screen off

**Precondition:** battery optimization allowed.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Start with a 5-minute interval, lock the phone for 60+ minutes | Announcements stay on time (±5 s), service keeps running | |
| 2 | Repeat with battery optimization denied | Compare timing with step 1 | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** stop the service | | |

## R18. Screen rotation and leaving the app

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Run app | Announcer is running, button says "Stop announcing" | |
| 2 | Rotate screen | Button still says "Stop announcing", Left is still correct, announcements continue | |
| 3 | Press Home | Announcements continue | |
| 4 | Reopen from recent | App shows running state, announcements continue | |
| 5 | Swipe app out of recents | Announcements and the notification continue, and Stop in the notification still works | |
|---|------|-----------------|-----------|
| 6 | **Cleanup:** stop the service | Service stops, notification is gone | |

## R19. Device reboot

**Precondition:** service running.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Reboot the device | | |
| 2 | Open the app | Service did not restart on its own (expected, no boot receiver); app shows "Stopped." | |
|---|------|-----------------|-----------|
| 3 | **Cleanup:** none | | |

## R20. Rapid toggling

**Precondition:** valid departure minute set.

| # | Step | Expected result | Pass/Fail |
|---|------|-----------------|-----------|
| 1 | Tap Start and Stop quickly 10 times | No crash | |
| 2 | End in the Stopped state | No notification, no audio | |
| 3 | Check Settings > Battery for the app | No wake lock held | |
|---|------|-----------------|-----------|
| 4 | **Cleanup:** common | | |
