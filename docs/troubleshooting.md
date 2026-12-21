# Troubleshooting

## I don't hear anyone with the screen off

- Check that the **Connection** notification is there and says
  **Connected**. If it isn't, open Hermod.
- Let Hermod run in the background: **Settings** > **Connection** >
  **Setup checklist** says whether Android may stop it, under **Running in
  the background**. Some phone makers add battery limits of their own;
  **Battery tips for this phone** there opens dontkillmyapp.com's page for
  your phone's maker.
- On a Samsung phone, also open **Settings** > **Battery** > **Background
  usage limits**: add Hermod to **Never sleeping apps**, check that it is
  not under **Sleeping apps** or **Deep sleeping apps**, and turn **Put
  unused apps to sleep** off. Samsung may change these after a system
  update, so check them again after one.
- Wake with push does not keep Hermod connected; the Connection notification
  does. Push only wakes Hermod when its connection is gone, as after
  Android stopped it, so with the notification there and **Connected**,
  push makes no difference. See **Wake with push** in Getting started.
- After the phone restarts, Android may keep incoming voice silent until
  you open Hermod once. A notification asks you to.
- Check that you aren't deafened (**More options**), that the
  conversation's voice isn't muted and its volume isn't 0%, that you
  haven't chosen **Solo** for a contact, that a channel isn't
  disconnected, and, in **Listening…**, that you aren't listening to one
  channel at a time or scanning without it.
- With Do Not Disturb on, see **Voice in Do Not Disturb** in **Settings** >
  **Notifications**.

## Hermod keeps saying "Connection lost. Reconnecting."

Once in a while is normal: a change of network, or the server
restarting. If it happens every few minutes:

- Update Hermod. Builds before this fix lost the connection over QUIC
  each time the phone slept with the screen off.
- Check the battery settings, as under the heading above. A connection
  that Android stops is started again, so it sounds like this too.
- If your server is behind nginx, its WebSocket location should have
  `proxy_read_timeout` and `proxy_send_timeout` of at least 60 seconds;
  the server's documentation uses 120. QUIC does not go through nginx: if
  UDP port 7373 is closed, Hermod uses the WebSocket instead.
- Report it with what the server's log says when the connection ends.

## Others cannot hear me

- Hermod needs microphone access. If the talk button says so, allow it
  in Android's settings for Hermod.
- Android doesn't let apps start using the microphone from the
  background. If Hermod says it couldn't, open it and try again.
- Check **Microphone** and **Microphone volume** in **Settings** >
  **Input**. Talking to the test contact, if your server has one, plays
  back what you said.
- If your voice lags, turn noise suppression to Phone or Off, or lower
  **Voice quality**.

## A Bluetooth headset sounds like a phone call

While you talk through a Bluetooth headset's microphone, the headset uses
its call link, which sounds like a phone call. Turn on **Keep Bluetooth
audio at high quality** in **Settings** > **Input** to talk through the
phone's microphone instead.

## Logging in fails

- The reason is shown on the login screen and read out.
- If the server cannot be found from your address, ask its Admin what to
  type in **Server**.
- If your account uses a passkey or a password manager, use **Log in with
  your browser**.
- After logging in on a new phone, it needs linking to your account
  before the tabs appear: see
  [linking this phone](getting-started.md#linking-this-phone-to-your-account).

## "This device's history does not open with its key"

The history on the phone was made by a development build of Hermod, or
its key was lost. Data from development builds is not supported: clear
Hermod's data in the phone's app settings, or uninstall it and install
it again, then log in again.

## Reporting a problem

Report problems on this repository's issues page. Say which version you
have (it's in the release you installed, or in Obtainium) and what
happened. Never include passwords, login links, invite codes, recovery
keys or what people said.
