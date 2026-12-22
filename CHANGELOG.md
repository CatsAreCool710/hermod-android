# Changelog

What changed in each release of Hermod for Android. Each version starts with Breaking changes, what stops working with older apps or servers, and Upgrading, what to do when moving to it, when it has any. Its changes are then grouped as Added, Changed, Removed, Fixed and Security, in the style of [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), one line each; the [user guide](docs/index.md) has the details. Dev builds also list their own commits.

## [0.1.0] Unreleased

- Input shows the quality and packet length for the selected conversation, including channel minimums and server limits. Changing conversations keeps your saved choices.

- Reuse unchanged Kotlin bindings. Build the generator separately so Android checks no longer need a desktop engine or desktop audio headers.

- Let Auto recover after short turns on the same connection. Ignore the pauses between turns.

- Add UHQ (ultra high quality) to voice settings and the server limit. Improve Medium, Standard and High. Keep Auto at Standard on good connections.

- Keep the last samples of a voice turn in Echo, conversations and recordings. An optional release delay for hold-to-talk starts off.

- Use a name to add or invite someone on your server. TalkBack and the lists omit the local domain in everyday use and keep the full address for verification, blocking and reports.

- Start with the server and use a Custom Tab for login and sign-up. Return to the approved profile, with device codes and forms for servers without web pages still available.

- Share, scan and open HTTPS links. Send a text containing a link to Hermod through Android sharing. Private channels also offer Copy app link.

- Keep Hermod's echo cancellation paired with the current session's audio when other sounds are previewed.

- Keep quiet passages in recordings and use speaker playback to count a message as heard. A delayed live voice no longer makes other speakers or later turns wait longer.

- Slide up to lock a live turn or use the TalkBack action. Hermod confirms the lock aloud. Double-tap locking starts off and has an adjustable time for the talk button, keyboard and headset in hold mode.

- Check the native bindings in release APKs on all three architectures and test an offline round trip on x86_64. Share engine compilation between CI checks.

- Use the same channel names and actions as the other apps. Connection and Setup both call the setting Wake with push.

- Select members or contacts for invitations, reports and channel actions. Filter accounts and return from a report to its row in server order. Offer Block on Requests.

- Keep drafts and list positions during navigation. Support keyboard Talk, restore focus when overlays close, offer conversation row actions and group joining and browsing under Join channel.

- Open Account and Settings from the top bar. Verify email on the Sign-in and security page and use Send again without retyping the address. Find reports, privacy, recovery and deletion under Account.

- Keep messages unread when speech is disabled, interrupted or unable to confirm that a line finished.

- End a waiting or live turn on loss of the headset microphone. A disconnected headset no longer leaves the talk key held.

- Open the microphone at the press. Send only sound from the grant to release and finish delayed microphone buffers before ending a turn.

- Review report recipients, attachments and retention before Send. The channel welcome message can be left out.

- Update the shared engine to use signed channel invitations, device time, confirmed edits and talk grants. A late release for another conversation preserves the current waiting indication. Record the protocol freeze rule for contributors.

- Use one push subscription per saved login on the home server. Removing the login clears all its room watches.

- Give the floor back as soon as the final voice packets arrive. Cancel an unanswered press without opening the microphone on a late grant. Update apps and servers together between turns.

- A new channel's talk time limit goes no higher than the server's own, which its hint says.
- The Local tab shows to start with, like the others, and each tab but Contacts can be turned off in **Settings > Accessibility > Tabs**.

### Breaking changes

- Upgrade apps and servers together for email verification, server rules, password recovery and the option to stop web account deletion.

- Update the app and servers together. Each voice turn now ends with the last packet number, an empty turn or an immediate stop.
- The app needs a Hermod server of the same release. Before version 1.0, the protocol changes between releases while its version on the wire stays 1, so an older server may refuse to connect, or work only in part.

### Upgrading

- Update the server first, then the app.
- Data from development builds is not supported. Moving from one, clear the app's data, or uninstall it and install this one, then log in again.
- Each release, and each dev build, installs over the app you have, signed with the same key, so you can move between dev builds and stable releases without uninstalling. Settings and sound packs are kept. Before version 1.0, an update may still mean logging in again, linking the phone again, or losing the history kept on it.

### Added

- See what a server says about itself before you sign up, and later on the Account page: About this server, as text.
- Owners set the server's description and the web pages' accent colors in Server settings.
- Review ownership offers, successors, account closure and unmatched old channel copies before deciding.
- Staff can hide a public channel, lock new joins and lift a specific suspension from a listing or a reviewed case.

- The app now runs on phones with 32-bit ARM Android (armeabi-v7a) as well as 64-bit ARM and x86_64.
- Read and heard on all your devices: a message read aloud or shown in the open conversation is read, and a voice message played to within its last second is heard, on every device of yours, kept encrypted on the server. On connecting, one summary says what is new and was not read or heard elsewhere, such as "Caught up: 3 missed voice messages in Kim, 2 in Lobby."; muted conversations are counted, never said. The unread counts come from the engine, and message notifications go when nothing waits any more.
- What you read or hear on another of your devices shows on the phone within about 2 seconds while both are connected, in a small encrypted note the server passes on and does not keep.
- Read receipts, off to start with and for contacts only: **Settings > Privacy > Read receipts**, kept with your account. When both of you have them on, your message ends with "read" once the contact read it, and a voice message with "heard"; nothing is announced.
- **Sort and show** has **Unread first**, which puts the conversations with anything unread or missed first, after the pinned ones, on all your devices or this phone, and **Show unread only**, with an **Unread** chip.
- Missed voice messages are downloaded as Hermod catches up, one at a time, so they play at once and your server does not learn which you play: **Settings > Output > Download missed voice messages on this phone**, with a door from **Settings > Account > Listening**, On Wi-Fi to start with, Always (up to 20 MB a day on mobile data) or When played. Conversations with voice muted are left out.
- **Mark all as read and heard** in More options, with **Undo marking** for 10 seconds; **Mark as read and heard** and **Mark as unread** in each conversation's actions, long press and options; **Mark as heard** and **Mark as unread from here** in a message's actions.
- Leaving a channel asks first, saying what leaving means. The last member of a private channel deletes it by leaving. An Owner who is the last in a public channel chooses **Leave it** or **Delete channel**. The only Owner of a channel others are in makes one of them its Owner and then leaves, or deletes it. An Owner whose device is not in the channel's encryption cannot see who is in it, so is told so and offered only **Delete channel**, never taken for its last member.
- **Create channel…** on the Private, Public and Local tabs makes a channel of that tab's kind, with no choice of kind, and is on the Public and Local tabs only for those who may create such channels.
- Sounds, with their own vibrations and switches, for someone joining or leaving a channel you are in, someone asking to join a channel you run, the connection coming back after it was lost, and logging out.
- People who join a channel are handed the keys to its recent history by a member's device, and told what they can read and hear. A channel's Admins choose how far back, in channel settings, and whether guests get it too.
- After the first login, a setup, as Heidrun's, asks for notifications, the microphone, Nearby devices (Bluetooth), running unrestricted in the background, and push wake-up, one step at a time, explaining each before Android asks. Each step has Not now, which says where to find it later; skipped steps are not asked again at launch. The battery step links to dontkillmyapp.com's page for the phone's maker. Settings > Connection > Setup checklist shows every step, allowed or missing.
- Turning Start when the phone restarts on without Nearby devices asks for it, saying why first: Android 17 mutes voice from an app started after a restart without it.

- Keep on the server for, in Settings > Account > History on the server: how long the server keeps your history, in every conversation, within what it keeps at most, with "The most your server keeps:" under it. Every device of the account says when it changes.
- Settings > History on this device: Most messages per conversation, Most voice messages per conversation and Most space in all, in megabytes, and a button that opens Keep on the server for in Account.
- Conversation settings, beside Conversation options and in it: one page of a conversation's own settings, under On the list (the pin, your account's and this phone's), Notifications (Mute notifications, Read messages aloud), Voice (Mute voice, the volume pair) and History (Keep on the server for, which a channel's Admins and Owners set and others see, and Delete this conversation's history on this phone).
- Sort and show, a button in the lists' top bar before the list, whose name says the order: Sort by, Show (All or Online only), and Use this order on this phone only. Filter chips All and Online under the top bar do the same as Show; a filter is a view, per tab, until Hermod starts again, and never hides the open conversation. The list has a heading, which says the filter.
- Message actions: Mark heard and Mark unheard for voice messages, Delete from this phone, and Delete for everyone, which asks first, for your own and, for a channel's staff, anyone's.
- A conversation's Keep on the server for is said when it changes, such as "Kim: Keep on the server for is now a week of messages, a day of voice."
- Create an account and Create channel refuse a reserved name, such as Admin, and a name starting with `-`, before sending.

- Voice packets, in Settings > Input: Automatic, the default, or 10, 20 or 40 ms. Automatic sends 10 ms packets and longer ones while the connection does not keep up.
- A seventh voice quality, Minimal, about 6 kbit/s, for the worst connections.
- Server settings: Highest voice quality and Shortest voice packets (people choose this or longer), for a server's Owners.
- Kick and change key, for a channel's Admins and Owners in an invite-only channel: the person cannot come back with the link they joined with.
- Server settings: Hours between fresh keys in conversations where something was said, and Days before a device that stayed away is removed from conversations, for a server's Owners.
- When someone is taken out of a channel, the app says why when the removal shows it: "Sam's guest pass for Den ended.", "Sam was kicked from Den by Kim.", or "Sam's account was closed by example.org." When two of a channel's staff change the same setting at once, the second hears "Someone else changed the talk time limit of Den to 60 seconds. Yours was not saved."

- Push-to-talk in channels and with contacts, end-to-end encrypted: hold the talk button or slide up to keep talking, with talk tones that say when the channel is yours.
- Press to start and stop, in Settings > Push to talk, for the talk button and for a headset's button.
- Voice activity, off by default: talking starts when the microphone hears you and stops when you go quiet, with a choice of sensitivity and how long a silence ends it.
- Logging in with a password, a login link or its QR code, or through your server's web page with Log in with your browser, where passkeys, password managers and two-step verification work. Stay logged in is on by default.
- Linking a new phone to your account with a code from a device that's already logged in, and giving another device a one-time login link from Settings > Account > Devices.
- Opening a `hermod://invite` link opens Create an account with the invite filled in and the server it is for; the invite box also takes a pasted or scanned link, not only its code.
- Creating an account, with an invite code or link, or its QR code.
- The Channels and Contacts lists, with who's online, unread messages and missed voice, pins on every device or this phone only, and a choice of order.
- Conversations with their history of text and voice messages, replies, reactions, Play missed voice messages, and a message field.
- Each conversation's options: Nudge, Who can hear, Hear only this conversation, Verify, Share link, Invite someone, Report, and leaving a channel or removing a contact; its settings are in Conversation settings.
- Verify anyone you share a channel with, from the Verify button beside them in Who can hear. When a channel member's keys change, the app says so in the channel and warns before you next talk in an invite-only one; a verified member's audio is held until you accept their new keys.
- After Change keys and unlink other devices, this device comes back into your invite-only channels under the new keys, with no new invite link.
- New channels, joining channels by name or link, adding contacts, and Invites and requests, with Auto-join channels from contacts off by default.
- Status: Available, Away, Busy or Invisible, with a status message, and Away when idle, off by default.
- Settings > Input: the microphone, Keep Bluetooth audio at high quality, microphone volume, noise suppression, echo cancellation, automatic gain, and voice quality.
- Settings > Output: the output device, output volume, Deafen, speaker or earpiece, what other conversations do while you talk, full or half duplex, faster playback of missed voice messages, and hearing yourself from other devices.
- Sounds and vibration: a sound style, sound packs from a zip, each sound changeable to an Android sound or an audio file, and a vibration pattern for each sound.
- Voice in Do Not Disturb: as a call, the default, as an alarm, as accessibility audio, or following Do Not Disturb.
- Reading messages aloud as they arrive, on by default, from every conversation or only the open one, through your screen reader or text-to-speech.
- A high contrast dark and light theme, an easier-to-read font, Do not dim text, a thicker focus outline, larger touch targets, keeping the screen on, and screen and camera flashes for messages, all off by default.
- Staying connected in the background, starting when the phone restarts, on by default, and Push wake-up through a push app of your choice, off by default; the phone's built-in push service is never used.
- Report someone, from a contact's options or their message, or a channel, to the server's Admins.
- A channel keeps its kind when it changes key. Only server Admins and Owners create public channels.
- Server staff screens for the server's Moderators, Admins and Owners: reports, channels, sign-ups, accounts and their roles, bot requests, announcements and the message of the day, blocked channel names, server settings and restarts.
- A user guide, in docs/.
- Channels of three kinds, Private, Public and Local, each on its own tab, with Local shown only when there is one; addresses as #Name@example.org and &Name; rows that say the kind, the server and who made a private channel; and people on other servers named with their server.
- Create channel asks the kind first, starting with the tab's, says how many of that kind you have and may have, and for a private channel whether it takes people from other servers too.
- Nicknames for channels, known to your own devices only.
- Invite links with how long they last, how many they let in, guest passes of 1 hour to 30 days, listen-only links and a label; Invite links to list and revoke them, one or all.
- Public channels, your server's list or another server's, with Join and Ask to join; requests to join on the Requests tab for a channel's Admins and Owners, with Let in and Decline.
- Contact links, 7 days and 1 person to start, and Contact links to list and revoke them.
- Channel, local channel and contact links opened from other apps, pasted or scanned are asked about first, naming the channel's kind and maker.
- Disconnect and Connect again for channels, staying a member; Solo for contacts only.
- Listening: all channels, the default, one channel at a time, or scan with a scan list and a priority channel; Talk back to the last channel heard, off by default; a hold time of 4 seconds by default; Connect all and Disconnect all.
- Play missed voice from contacts on coming back, in Settings > Account > Listening, off by default, with a button in Settings > Output that opens it there. Listening… is in Account > Listening too.
- Settings > Privacy: Local to this server, off by default; whose contact requests and channel invites reach you, anyone by default; blocking people and servers; your sent reports and report drafts.
- Block for contacts, the person or everyone on their server.
- Listeners, who hear and read only, and guests, whose time ends.
- Channel staff: listeners, keeping guests, reports to the staff, who may invite, the public list and requests to join, the channel's list of servers, and opening a local channel to other servers.
- Server staff can warn, suspend or restrict accounts and set channel limits. Public channels use the listing you reviewed. An invite-only channel requires a verified report. The app clears staff forms and case details on a role or connection change.
- Removed the server staff controls for blocking and reinstating individual channel members. Channel staff still manage their own membership.
- About Hermod, in More options and on the login screen: the version, what "very experimental" means, the copyright and license, the user guide, reporting a problem and the source; and Licenses, with the full text of each license the app includes.

### Changed

- The last Owner alone in a public channel can disconnect and keep their place. Making the account local keeps owned channels out of reach and asks before leaving the others.

- The phone checks new arrivals and signed removals before sending. Release a waiting talk request on screen or on a headset to cancel it immediately.

- Heimdall is now Hermod: the app's name, its links (`hermod://`) and the server it looks for (`/.well-known/hermod`). It has a new app ID, so it installs beside a Heimdall build instead of over it; uninstall that one.
- After a password change, the app says "Password changed. Your other devices are logged out."
- Names: no account or channel name starts with `-`, and some names are reserved, such as Admin, Staff or Root, in any spelling that looks like them. A new account's name may not look like an existing account's.
- Reports to a channel's staff: the phone keeps at most 10 about one person in one channel and 100 for one channel.
- Hermod for Android is now under the GNU General Public License, version 3 or any later version, in place of the GNU Affero General Public License, version 3 only. It comes with no warranty. The engine it links, hermod-core, is under the same license, and the protocol crates under MIT or Apache 2.0.
- New channels are private by default: Create channel starts on Private.
- The main screen has bottom tabs: Contacts, Private, Public, Local and Requests, each with a count of what's new read with its name, and each keeping its place in its list.
- Reporting is a fuller form: what happened, the messages to send with the one reported ticked, recordings, a note, passing it on to the person's server, the channel's Admins and blocking, all off by default but recordings, and Review before Send.
- Server settings now distinguish who may list private channels from who may create them. Only private creation has an account limit.
- Share link is now Invite link, and Hear only this conversation is now Solo, for contacts.
- More options changes with the tab. Every tab has Create channel, Find a channel, Add contact, Settings and Help; the channel tabs add Public channels and Listening; the channel tabs and Requests add Join with a link; Contacts adds Share a contact link and Contact links. Server staff also get Reports and Server settings, opening straight to those pages.
- Moved: channel invitations, contact requests and Auto-join channels from contacts, from the Invites and requests dialog to the Requests tab; how many are online, from under each tab's name to the first line of Contacts and Channels.
- Renamed: New channel is now Create channel, and Join channel is now Find a channel.
- Renamed: Keep my history for is now Keep on the server for, with the engine's new help and choices (Nothing; A day of messages, an hour of voice; A week of messages, a day of voice; A month of messages, a day of voice; As long as the server allows), and Settings > History is now History on this device.
- With a screen reader, the bottom tabs come right after the top bar, before the list, so they are reached without going through every row.
- A conversation's volume is now a pair, Volume, your account, then Volume on this phone: Same as your account, or Its own volume on this phone, with its own slider. The rows say the volume that plays here.

### Removed

- Sync volumes across your devices, in Settings > Connection: a conversation's volume follows your account unless this phone has its own.
- More options > Sort conversations…: Sort and show replaces it.
- Mute notifications, Volume, the pins, Mute voice, Read messages aloud…, Nickname… and Delete history… in Conversation options: they are in Conversation settings.

### Fixed

- Keep on the server for showed "Log in to choose" while logged in when it was set to As long as the server allows: that number did not fit the app.
- On connecting, the phone no longer counts your own messages, written on another of your devices, as new: it said "1 new message in Kim." for a message you wrote to Kim on the laptop.
- On connecting, the phone no longer says a conversation has missed voice messages when they were heard on another of your devices, or new messages read there: it said "1 missed voice message in Kim." for a turn heard live on the laptop.
- Hermod no longer loses its connection and reconnects each time the phone sleeps with the screen off. Over QUIC the engine asked for a 20-second idle timeout, shorter than the server's 25-second keep-alive, so a sleeping phone, which sends nothing, was dropped every time. It now asks for 60 seconds and answers the server's keep-alives, and sends its own every 10 seconds instead of 5 while awake. A server that goes silent is still noticed within 20 seconds of the phone being awake.
- A connection lost with the screen off is tried again at once: Hermod keeps the phone awake for up to a minute while it reconnects, instead of waiting for something else to wake it.
