# Getting started

## Installing

Hermod for Android isn't in an app store. Signed APKs are on this
repository's releases page: stable releases, and a dev build for every
change, marked pre-release. Both are the same app, signed with the same
key, so you can move between them without uninstalling.

Hermod needs Android 12 or later.

**With [Obtainium](https://github.com/ImranR98/Obtainium)**, which keeps it
up to date: add this repository's address in Obtainium. For dev builds,
turn on **Include prereleases** in Hermod's settings in Obtainium.

**By hand:** download `hermod-android-v<version>.apk` from a release and
open it. Each release lists the APK's SHA-256, to check your download
against.

## Permissions

After your first login, Hermod's setup asks for what it needs, one step
at a time: see [Keeping Hermod running](#keeping-hermod-running).
**Camera** is asked for only to scan a QR code, and only while the
scanner is open. If you skipped the microphone, the talk button says
"Hermod needs the microphone to talk. To allow it: Settings, Connection,
Setup checklist."

## Logging in

The login screen has, from top to bottom:

- **Address**: your whole address, such as kim@example.org.
- **Password**.
- **Server**: leave it empty. Hermod finds the server from your
  address. Fill it in only if your server's Admin says to.
- **Stay logged in**: on to start with. Hermod then logs in by itself
  whenever it starts. Your password is never saved; the engine keeps a
  login for this phone instead, which you can log out from any of your
  devices.
- **Log in**.
- **Log in with your browser**: see below.
- **Open a Hermod link** takes a pasted login, invitation, channel or
  contact link. Choose **Open link** or **Scan a Hermod QR code**.
  A login QR code from another device logs you in. An invitation opens
  sign-up. Log in to review a contact or channel link before accepting.
- **Create an account**: see below.
- **About Hermod**: the version, what "very experimental" means, and the
  licenses.

If logging in fails, the reason is shown above the fields, such as a wrong
password or a server that cannot be found.

### Logging in with your browser

This logs in on your server's own web page, where passkeys, password
managers and two-step verification all work. Type your address first, then
choose **Log in with your browser**.

Hermod gets a code from the server, opens the server's login page in
your browser, and shows **Your code**, such as BCDF-GHJK. Log in on the
page, check that it shows the same code, and approve it. Hermod then logs in by itself. The code works for
a few minutes; the screen says how many.

If the browser didn't open, or you closed it, choose **Open the login page
again**. If no browser can open it, the screen shows the page's address to
open on any other device. **Cancel** stops waiting.

When Stay logged in was off, Hermod asks once the code is approved
whether to stay logged in on this phone.

### Two-step verification

If your account uses an authenticator app, Hermod asks for its code after
your password. A backup code works too. With the browser login, the server's
page asks for it instead.

### Creating an account

**Create an account** asks for the address you want, a password, an invite
code or link if the server needs one (or **Scan a QR code** for the
invite's QR code), and a note for the server's Admins, for servers where
Admins approve new accounts. **Back to log in** returns to the login form.
**About this server** shows, under the heading **About this server**,
what the server in the address you typed (or the invite's server) says
about itself, one line of text each: its name, description, who can sign
up, languages, location, contact, how to reach its staff, the number of
accounts and blocked servers if it publishes them, the web addresses of
its pages, and its version. It says "Reading what the server for ...
says about itself…" first. The server's logo is never shown.

Some names are reserved, in any letter case and in any spelling that
looks like them, such as `R00T`: admin, administrator, owner,
moderator, mod, support, staff, system, root, hermod, hermod and
server. The server says "The name Admin is reserved. Choose another
name." A name that looks too much like an account's on the server, such
as `Kirn` beside `Kim`, is refused with "That name looks too much like
the name of an account that already exists. Choose another name." It
does not say which account. A name cannot start with `-`. Hermod checks a
reserved name and a leading `-` before sending, and says "The name Admin
is reserved. Choose another name." or "A name cannot start with -. Choose
another name."

### Invite links from elsewhere

Shared invitations normally start with HTTPS. Tap **Open in Hermod** on
the page, share a message containing the link to Hermod, or paste or scan
it under **Open a Hermod link**. A server without pages uses an app link
starting with `hermod://invite`. In either case Hermod opens
**Create an account** with the invite filled in, and says which server
it is for. The **Invite code or link** box takes a pasted or scanned
link too, not only the code. If you're logged in, Hermod says to log out
first, then open the link again.

### Login links from elsewhere

Opening a `hermod://login` link from another app or a web page never
logs you in by itself. Hermod first asks **Log in with this link?** and
names the account and server. If you're already logged in, it says that
this ends that login. Only continue if you made the link yourself.

## Linking this phone to your account

Your messages are encrypted with your account's keys, which the server
never has. The first time you log in on a new phone, it doesn't have them
yet, and Hermod shows **Link this phone** with a code, as text and as a
QR code. On a device that's already logged in, choose to link a device and
type the code there, or scan the QR code. The keys then come to this phone,
encrypted, and the tabs appear.

Linking needs a device that already has the keys. If you have none, the
desktop app can restore them from the recovery key you wrote down when you
made the account, and can then link the phone. The desktop guide's
[keys and devices](https://github.com/CatsAreCool710/hermod-client/blob/dev/docs/keys-and-devices.md) page has
the details.

## Keeping Hermod running

To hear people with the screen off, Hermod stays connected in the
background, with an ongoing notification that says **Connected** and what
the talk button talks to. That notification has **Talk to** or **Stop
talking**, **Reply**, and **Exit**.

### The setup

After your first login, before the lists, **Setting up Hermod** takes you
through what Hermod needs from Android, one step at a time. Each step
starts with its heading, **Step 1 of 5** and the like, says why Hermod
wants it, and whether Hermod has it. Nothing is asked until you press its
button; Android's own prompt then comes. A step Hermod already has is not
shown. The steps are:

1. **Notifications**, for the notification that says Hermod is connected,
   and for messages and requests: **Allow notifications**.
2. **Microphone**, used only while you talk: **Allow the microphone**.
3. **Bluetooth access**, Android's **Nearby devices**, for Bluetooth
   headsets and push-to-talk buttons. On Android 17 and later, Android
   also mutes voice from Hermod started after a restart without it:
   **Allow Bluetooth access**.
4. **Running in the background**: **Let Hermod run in the background**
   opens Android's prompt to let Hermod run unrestricted, so Android does
   not stop it to save battery. Some phone makers add battery limits of
   their own; **Battery tips for this phone** opens dontkillmyapp.com's
   page for your phone's maker in your browser.
5. **Wake with push**: see below. With one push app installed, **Turn on
   Wake with push**; with several, choose one under **Push app** first.
   With none, the step says what a push app is, with **How to choose a
   push app**.

Once a step is allowed, its status says **Allowed** and its button goes;
**Next** moves on, or **Done** on the last step. **Not now** skips a step
and says what will not work and where to find it later, such as "Without
the microphone, you can listen but not talk. To allow it later: Settings,
Connection, Setup checklist." If you refuse Android's prompt, Hermod says
the same, and the button becomes **Open Hermod's app settings** (or
**Android's notification settings for Hermod**), as Android may not ask
again.

A step you skipped is not asked again at launch. **Settings** >
**Connection** > **Setup checklist** has every step at once, each with
its status, and the button for each one that is missing.

### After a restart

With **Start when the phone restarts** on (in **Settings** >
**Connection**), Hermod reconnects with your saved login after a restart
or an update. Android may keep incoming voice silent until you open
Hermod once after a restart, so a notification asks you to.

On Android 17 and later, Android also mutes voice from Hermod started
after a restart unless Hermod has **Nearby devices**. Turning **Start when
the phone restarts** on without it shows **Bluetooth access** again, with
**Continue**, which lets Android ask, and **Not now**. If you say no,
Hermod says "Without Nearby devices, Bluetooth headsets and push-to-talk
buttons do not work, and voice may be muted after the phone restarts. To
allow it later: Settings, Connection, Setup checklist."

### Wake with push

**Wake with push** lets the server wake Hermod when Android has closed its
connection anyway. It needs a push app installed: a UnifiedPush
distributor, which keeps one connection for the apps that use it. The
phone's built-in push service is never used. The push names no one, and
the push service learns only that a push was sent. While Hermod is
connected, push is not used: what comes reaches it on its own connection,
which its notification keeps open. Push matters when that connection is
gone: Android or the phone maker's battery settings stopped Hermod,
or the phone restarted and Hermod has not connected yet. Hermod stays
connected without it; it is a second way in. Turn it on in the setup or
the setup checklist; **Settings** > **Connection** has **Wake
with push**, to turn it off, and **Push app**, with more than one.

**Exit**, in **More options** or the notification, disconnects and closes
Hermod until you open it again. You stay logged in.

## Verification and recovery

When creating an account, check **I agree to the server's rules** after reading any rules. If asked for your email, enter the address even with an invite. Paste the six-digit code within 15 minutes. Five wrong tries end it. Choose **Send again** after a minute if necessary. The account expires after 24 hours without verification.

For **Forgot password**, enter your Hermod address first. Type the verified email address again and enter the code and any required authenticator or backup code. Set and confirm the new password. The wait is normally an hour. A device already logged in can cancel the reset or approve it sooner. Other sessions end when the password changes. Passkeys and two-step verification stay in place. To get keys back, use another device or recovery words. Starting over changes the keys and contacts must accept them again.
