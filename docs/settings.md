# Settings

Choose **Account** or **Settings** in the top bar of any list.
**Settings** is also in **More options**. Back retraces your steps.
A link to a page already open returns there without adding a second copy.

Each setting has one home, where it says whose it is. **Account** holds
your account's settings, which every device of yours shares; the other
pages hold this phone's own. A conversation's own settings are in its
**Conversation settings**. Where this phone can have its own value in place
of your account's, the two are shown together: **your account** first,
then **on this device**, which starts as **Same as your account**. A button
for a setting kept elsewhere opens it in its home, and says what it is now.

## Account

Under your address and the server's name, **About this server** shows
what your server says about itself, as before you signed up (see
[getting started](getting-started.md)).

- **Log out**: this phone forgets the login, and you need your password or
  another device to log in again.
- **Profile** holds your display name, status and status message.
- **Sign-in and security** opens with Email. To change your password,
  enter the current one and the new one twice. Changing it logs out
  your other devices and browsers. This page also links to your
  account in the browser.
- **Devices and keys** loads the list of devices automatically.
  Choose **Create new recovery key** to replace the old one. The new key
  appears only once, so write it down. Choose **Log out** for another
  device.
  To link a new device,
  type the **Code from the new device** here and choose **Link device**.
  **Log in on another device** gives a one-time login link and QR code,
  which works once, for a few minutes. Anyone who has it can log in as
  you, so give it to no one else.
- **Listening**: for your account, on every device.
  - **Play missed voice from contacts on coming back**: off by default.
    When Hermod connects again, voice messages from contacts that you
    missed play by themselves.
  - **Listening…**: how you listen to your channels; see
    [listening](using-hermod.md#listening).
- **Contacts and invites** holds contact links and the rule for who can
  reach you. **Server invites** lets people create an account on your
  server. **Create invite** sets a limit and **Revoke** ends the invite.
- **History on the server**: **Keep on the server for**; see
  [history on the server](#history-on-the-server).
- **Privacy and blocking** holds read receipts, the local account switch
  and your block list.
- **Reports** lists reports you sent and drafts on this phone.
- **Delete account** starts with a review of the channels you own.

**Review my channels before deleting my account** checks what will
happen to each channel you own. Finish any required handovers or
deletions, then review the result before confirming. **Cancel account
deletion** appears only while a deletion requested on the web is pending.
It cancels that request. Changes already made to a channel stand.

## Push to talk

- **Talk button** lets you **Hold to talk** (the default) or **Press to
  start and stop**. While holding a live turn, slide up to lock it.
- **Push-to-talk lock time** starts off. Choose up to 1,000 milliseconds
  between presses, in steps of 10. This applies to the talk button, its
  keyboard keys and a headset in hold mode. When enabled, releasing early
  after permission keeps the microphone on for the rest of the interval.
  Press the same button again in time to lock that turn. Press once more to stop.
- **Push-to-talk release delay** keeps the microphone live after you
  let go of a granted turn. Off by default. Try 150 milliseconds if
  you cut off the ends of words. The slider goes up to 1,000 in steps
  of 10. It applies to the talk button, keyboard and headset in hold
  mode. If both timers are on, they overlap. The later one stops you.
- **Headset button**: **Off** (to start with), where the button keeps controlling media;
  **Press to start and stop**, for most Bluetooth headsets; or **Hold to
  talk**, for headsets that send both press and release, as wired ones do.

## Input

- **Microphone**: **Automatic**, which uses a connected headset's
  microphone while you talk and otherwise the phone's, or a particular one.
  A Bluetooth headset's microphone uses its call link while you talk, so
  the headset sounds like a phone call then.
- **Keep Bluetooth audio at high quality**: you talk through the phone's
  microphone, or a wired one, so a Bluetooth headset never drops to call
  quality. Off to start with.
- **Microphone volume**.
- **Your voice**:
  - **Noise suppression**: **Hermod**, the same on every phone, with a
    **Strength** of Low, Medium or High (High also silences the gaps
    between words); **Phone**, the phone's own, as used for calls; or
    **Off**, to start with.
  - **Echo cancellation** and **Automatic gain**: each by the phone,
    by Hermod, or off. Both are on to start with. When Hermod handles
    echo cancellation, it uses the current session's playback. A separate
    sound preview can still be picked up by the microphone.
  - **If the phone is too slow for these effects**: turn them off until you
    stop talking and say so, keep them on and warn that your voice may lag,
    or keep them on silently.
- **Voice activity**: talks when the microphone hears you and stops when
  you go quiet, instead of a button. The microphone stays on, listening
  only on the phone; nothing is sent until you speak, and it doesn't start
  while someone else is talking. **Sensitivity**, from Lowest, for a loud
  room, to Very high, for a quiet room or a soft voice; and **Stop after
  silence of**, from half a second up. Off to start with. It's also in
  **More options**.
- **Network**: **Preferred voice quality**, from Minimal (about 6 kbit/s, robotic and
  a quarter of a second later) to UHQ (ultra high quality, about 161 kbit/s
  in 10 ms packets, 116 in 20 ms packets). UHQ needs a server and
  channel that allow it. High and UHQ need a microphone recording at
  44.1 kHz or higher. With a slower microphone the encoder uses Standard.
  **Auto**, the default, uses Standard, lowers it a step at a time on a
  poor connection down to Minimal, and raises it again once the
  connection recovers; it never chooses Medium, High or UHQ. A server or
  channel may allow less than you choose. Short turns count together
  toward a measurement. Time between turns does not count. Reconnecting
  starts a fresh measurement.
- **Preferred voice packets**: **Automatic**, the default, sends 10 ms packets while
  your connection keeps up and 20 or 40 ms ones while it does not.
  **10 ms** has the least delay; **20 ms** uses about 44 kbit/s less;
  **40 ms** about 67 kbit/s less at Standard, and High and UHQ go in 20 ms.
  Only Standard, High and UHQ use these lengths. A server may not allow the
  shortest.

Input keeps one pair of preferences for all servers. You can always choose
UHQ. Below the choices, "Sends at High here in 20 ms packets" tells you
what the selected conversation allows on the current connection. The host
sets the ceiling. A channel can raise the minimum or lower the ceiling.
With no open conversation selected, you see your home server's limits.
TalkBack announces changes while you are on this page.

## Output

- **Output device**: **Automatic**, wherever the phone plays media, or a
  particular one.
- **Output volume**.
- **Deafen**: hear no one in any conversation until you turn it off.
- **Hearing others**:
  - **Play voice through**: **Speaker**, or a headset when one is
    connected; or **Earpiece**, holding the phone to your ear like a call.
  - **Other conversations while you talk**: play as usual, quieter, or
    muted.
  - **Hear others while talking**: **Full duplex**, or **Half duplex**,
    where everything but your own talk tones is silent while you talk, like
    a radio.
  - **Missed voice messages play at** normal speed or faster, at the same
    pitch. Recordings keep quiet speech and pauses at your chosen speed.
  - **Play missed voice messages, for your account**: says whether it is on,
    and opens it in **Settings > Account > Listening**, where it lives.
  - **Hear yourself from other devices**: when off, the phone says that
    you're talking from another device instead.

If a live voice arrives unevenly, Hermod waits a little longer between
receiving and playing that voice. Other speakers and later turns keep
their own timing.

## Sounds and vibration

- **Sound volume**, which doesn't change voices, and **All sounds on** or
  **off**.
- **Sound style**: Hermod's built-in sounds. A sound pack can replace any
  of them.
- **Sound pack**: **None** to start with, where the built-in sounds play,
  or a pack you've added. Each pack is listed with its author, and says how
  many of Hermod's 29 sounds it has, such as "Has 10 of 29 sounds; the
  rest are built-in."
- **Add a sound pack**: choose a pack's zip in the file picker. Hermod
  says "Added" with the pack's name and how many sounds it has, and
  chooses it. A zip without a theme.txt naming the pack and its author, or
  without any sound Hermod knows, isn't added, and Hermod says why.
  [Making a sound pack](https://github.com/CatsAreCool710/hermod-client/blob/dev/docs/making-sound-packs.md)
  covers the file names, formats, sizes and theme.txt, for every Hermod
  app.
- **Remove this sound pack**, under the chosen pack: deletes its sounds,
  including any you set with **Change**, and the built-in sounds play
  again.
- **Vibration**: **Vibrate for each sound** (on to start with), each with its own pattern;
  **Vibration type**: the phone's **Effects**, **Pulses** of different
  strength, or a **Simple buzz** for phones that can only buzz; **Vibration
  strength**; and **Vibrate in silent mode**.
- **Each sound**: in three groups, talking sounds, connection and contact
  sounds, and message and invite sounds. Connection and contact sounds
  include logging in, the connection coming back after it was lost,
  logging out, and someone joining or leaving a channel you are in.
  Message and invite sounds include someone asking to join a channel you
  run. Each sound has **Preview**,
  **Change**, to an Android sound or an audio file, or back to the
  built-in one, and a vibration switch.

## Privacy and blocking

Open this page from **Account**.

- **Local to this server**: off by default, unless your server starts new
  accounts local. People on other servers cannot find you, add you, invite
  you or reach you. You cannot add remote contacts or use channels
  other servers can reach. Review the list first. You keep channels you
  own and leave the others in the review. When your server's staff
  set it, the switch cannot be changed, and says so.
- **Blocked people and servers**: contact requests and channel invites
  from these don't reach you, and what people on a blocked server say or
  write in channels isn't played, shown or kept. They aren't told.
  - **Block whom**: an address, such as kim@example.net, or @ and a
    server's domain, such as @example.net, for everyone on that server.
    **Block** asks first.
  - Each blocked person or server, with **Unblock**.

**Block…** in a contact's **Conversation options** blocks them, or
everyone on their server.

## Notifications

- **Notifications for messages and requests**: on to start with.
- **Voice in Do Not Disturb**: how voice plays when Do Not Disturb would
  silence it on the speaker:
  - **Call** (to start with): never silenced, on a headset if one is connected, at the call
    volume;
  - **Alarm**: at the alarm volume, silenced only where Do Not Disturb
    silences alarms;
  - **Accessibility audio**: at the screen reader's volume, never
    silenced;
  - **Follow Do Not Disturb**: silenced too, unless Android lets Hermod
    through. The page says whether it does, with a button to Android's
    notification settings for Hermod.

## Connection

- **In the background**: **Setup checklist** first, then **Start when the
  phone restarts** (on to start with). Turning it on without **Nearby
  devices** asks for it, in **Bluetooth access**.
- **Setup checklist**: the steps of the setup after your first login, all
  at once: **Notifications**, **Microphone**, **Bluetooth access**,
  **Running in the background** with **Battery tips for this phone**, and
  **Wake with push**. Each says **Allowed** or **Not allowed** (for push,
  **On** or **Off**), with its button while it is missing. See
  [the setup](getting-started.md#the-setup).
- **Wake with push**: see
  [keeping Hermod running](getting-started.md#keeping-hermod-running).
- **Away**: **Away when idle**, which shows you as Away to contacts when the
  screen is off and you haven't talked for a while, and **Minutes before
  away**. Off to start with. Busy and Invisible aren't changed.

## History on this device

On this phone only: how much it keeps of your conversations, encrypted.
Older items go first when a limit is reached. There is no time limit: what
the server keeps does not change what this phone keeps.

- **Most messages per conversation**: 10,000 to start with.
- **Most voice messages per conversation**: 1,000 to start with.
- **Most space in all, in megabytes**: 200 to start with.
- **Delete all history on this phone** deletes every conversation's
  history here. Other people keep their copies.
- **Keep on the server for, for your account**: says what it is set to,
  and opens it in **Settings > Account > History on the server**.

## History on the server

**Settings > Account > History on the server** has **Keep on the server
for**: for your account, on every device, how long your server keeps your
messages and voice messages, so that your devices can catch up on what came
while they were away, and a new device of yours can take on history. Your
devices keep their own history up to their **History on this device**
limits, whatever this is set to. A conversation's own setting may keep
less.

The choices are **Nothing**, **A day of messages, an hour of voice**, **A
week of messages, a day of voice**, **A month of messages, a day of
voice** and **As long as the server allows**, the default; only those
within what your server keeps are offered. Under them, "The most your
server keeps:" says how much that is. When you or another of your devices
change it, each device says "Keep on the server for is now:" and the new
choice. Logged out, it says "Log in to choose how long the server keeps
your history."

A conversation has its own **Keep on the server for**, in its
[Conversation settings](using-hermod.md#conversation-settings).

## Accessibility

- **Read aloud**:
  - **Read messages aloud** (on to start with) as they arrive, such as "Kim in Lobby: on my
    way". Each conversation can override it in its Conversation settings, and conversations
    with notifications muted stay quiet.
  - **Read aloud from**: **All conversations, with names** (to start
    with), or **Only the open conversation**.
  - **Speak with**: your **Screen reader** (to start with), or **Text-to-speech**, Android's
    speech engine at the accessibility volume, which works even if the
    screen reader stops reading announcements.
- **Tabs**: **Show Private channels**, **Show Public channels**, **Show
  Local channels** and **Show Requests**, all on to start with. Turn one
  off to leave its tab out on this phone. **Contacts** is always shown.
- **Vision**: **Theme**, including high contrast dark and light; **Easier-
  to-read font**, where letters like I, l and 1 look different; **Do not
  dim text**; and **Thicker focus outline**, for a keyboard or switch.
- **Hearing**: **Screen flash for messages** and **Camera flash for
  messages**, while Hermod is open.
- **Interaction**: **Larger touch targets**, and **Keep the screen on**
  while Hermod is on screen.

Everything under Vision, Hearing and Interaction is off to start with, and
**Theme** starts at **System default**.

## Email

Open **Account > Sign-in and security**. Email shows the verification
date or **No verified email address**. Enter a new address and choose
**Change email address**. Enter the six digits on the same page.
**Send again** uses the address still in that form. **Verify** finishes
the change. Canceling, leaving the page or logging out clears the form.
Hermod keeps a keyed hash. The mail relay receives the address and code.
**Remove email address** asks for confirmation.

A logged-in phone can stop a password reset or a deletion requested on the web. Closing a notice keeps the request in **Account > Sign-in and security** until stopped or applied. Only a password reset can be approved early. A web deletion checks the reviewed channel outcomes again when the wait ends. Deleting from the app still requires settling ownership first.
