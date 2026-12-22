# Using Hermod

## The tabs

Once you're logged in, Hermod opens on tabs at the bottom of the
screen:

- **Contacts**: your contacts.
- **Private**: your private channels.
- **Public**: your public channels.
- **Local**: channels on your own server only.
- **Requests**: channel invitations, contact requests, and requests to
  join channels you help run.

An account local to its server has no **Public** tab unless it's in a
public channel; see [Local to this server](settings.md#privacy).

You can turn any tab but **Contacts** off on this phone, in **Settings >
Accessibility > Tabs**: **Show Private channels**, **Show Public
channels**, **Show Local channels** and **Show Requests** are all on to
start with.

A tab with something new says how much in its name, such as "Private
channels, 2 new". On **Contacts** and the channel tabs that's how many
conversations have unread messages or missed voice messages; on
**Requests**, how many invitations and requests are waiting. Each tab
keeps its place in its list when you switch to another.

With a screen reader, the top bar comes first, then the tabs, though they
are at the bottom of the screen, then the list, so you reach the tabs
without going through every row.

On **Contacts** and the channel tabs, in order:

1. **Sort and show**, in the top bar, before **More options**. Its name
   says how the list is now, such as "Sort and show, most recent first".
   It opens a sheet with:
   - **Sort by**: **Most recent first**, **By name**, **Online first, then
     by name**, or **In the order added**. Pinned conversations always
     come first.
   - **Unread first**: off to start with. After the pinned ones, the
     conversations with anything unread or missed come first, each group
     in the order chosen. What is unread is the same on all your devices.
     It changes your account's, or this phone's own while it keeps one.
   - **Show**: **All**, **Unread only**, conversations with anything
     unread or missed, or **Online only**, conversations with someone
     online.
   - **Use this order on this device only**: off, **Sort by** changes your
     account's order, on every device; on, this phone keeps an order of
     its own, starting from your account's. Turning it off follows your
     account again. Hermod says which changed, such as "Sorted by name,
     on this phone only."
   - **Done**.
2. The filter chips, **All**, **Unread** and **Online**, which do the same as
   **Show**. A filter is a view, not a setting: each tab has its own, it
   lasts until you change it or Hermod starts again, and the open
   conversation is never hidden. Changing it says, for example, "Showing
   online only in Contacts. 3 conversations." With nobody online, or
   nothing unread, the list says so, with **Show all**.
3. A heading with the tab's name, and the filter when there is one, such
   as "Contacts, online only".
4. A line saying how many are online, such as "3 with people online" or
   "nobody online", and how many voice messages you've missed there.
5. The conversations.

**Requests** lists what waits, newest first. Use **Block** to review
blocking the sender of a contact request or channel invitation.

### Kinds of channel

- **Private**. People join with an invitation or an invite
  link. Up to 100 members on a server as it starts. A private channel
  takes people from your server only, unless its maker chose **Other
  servers too**.
- **Public**: anyone can find it and join, on your server and others. Up
  to 1,000 members on a server as it starts.
- **Local**: anyone on your server can find it and join. Other servers
  cannot reach it. Up to 1,000 members on a server as it starts.

A public channel's address is `#Name@example.org`; a local channel's is
`&Name`. A row says the channel's name, the server it's on when that's
another server, its kind, and who made a private channel, such as "test,
private, made by Kim, this server only". A nickname you gave it comes
first. Someone on another server is named with their server, such as
"Kim (example.net)".

Each row has the conversation's name, then its details:

- for a channel: "channel", pinned or not, your level on its staff ("you
  are an Owner"), "you are a listener" when you only listen, "guest
  until" and a time when your guest pass ends, how many ask to join, then
  "disconnected" or "cannot be reached" in place of the counts, or how
  many are online, how many can hear, and how many messages are unread or
  voice messages missed;
- for a contact: online, away, busy or offline, verified, "local to this
  server", "cannot be reached" when their server cannot be, whether your
  contact request is still pending, and the same counts;
- notifications muted, voice muted, or a volume other than 100%.

For people on your server, the list and TalkBack leave out the server
name. People on other servers keep theirs. Check the full address when
verifying a contact, blocking someone or sending a report.

Choose a row to open the conversation. Its actions, also on a long
press, are **Mark as read and heard** and **Mark as unread** (see [read
and heard on all your devices](#read-and-heard-on-all-your-devices)),
**Pin on every device** or **Unpin on every device**, and **Pin on this
device**, **Unpin on this device** or **Same pin as your account**. Pinned
conversations come first.

### Requests

**Channel invitations** lists each invitation with the channel, whether
it's private, who it's from (a contact, a verified contact, or
someone you don't know), and what the channel is and who made it, as the
sender says, such as "A private channel made by kim@example.org. It is
not one of example.org's own channels." Choose **Join** or **Decline**.

**Auto-join channels from contacts** joins channels your contacts invite
you to without asking. It's off by default.

**Contact requests** lists each person who asked to be your contact.
Choose **Add contact** or **Decline**.

**Requests to join your channels**, for a channel's Admins and Owners,
lists each channel people ask to join, with how many. **Answer…** lists
who asks, each with **Let in** or **Decline**. Hermod asks before
declining; they're told only that it was declined.

## More options

**More options**, at the top right, changes with the tab you're on. On
every tab, in this order:

- **Create channel…**: a name; on the Private, Public and Local tabs, a
  channel of that tab's kind, titled for it, such as **New private
  channel**; on other tabs, **Kind of channel**: **Private**, and
  **Public** and **Local** where your server lets you create them. On the
  Public and Local tabs, **Create channel…** is there only if you may
  create one. Only server Admins and Owners can. A channel always
  keeps its kind, even after a key change. For a private
  channel, **A private channel takes people from**: **This server only**,
  the default, or **Other servers too**; a talk time limit, up to your
  server's own, which the field's hint gives in seconds; a welcome
  message; and people to invite. Under the kinds, how many of that kind
  you have and may have, such as "Private channels: 2 of 25 used." A name
  that is, or looks like, a public channel's on your server's list is
  asked about first. No channel name starts with `-`, and the names
  reserved for accounts are reserved for channels too, such as Admin or
  Staff: Hermod says "Invalid channel name: name cannot start with -."
  or "The name Admin is reserved. Choose another name."
- **Join channel…** accepts a name like `General` on your server or
  `#General@example.org` on another. It also takes a link and offers
  **Join with a link…**
  for scanning and **Find public channels** for browsing.
  Choose **Join** for a public channel or **Ask to join** for a private
  one that takes requests. **Another server…** opens a directory by domain.
  If a directory has more than 500 channels, join by name.
- **Add contact…** accepts `kim` on your server or `kim@example.org` on
  another. They get a contact request and become a contact when they
  accept. A bare name also means your server when inviting people or
  choosing members, even in a channel hosted elsewhere.
- **Listening…**, on the channel tabs: see [listening](#listening).
- **Join channel… > Join with a link…** accepts a
  channel's invite link, a contact link, or an invitation to a server,
  pasted or scanned. For a channel or contact link Hermod first says
  what it is, such as "Join test? A private channel made by
  kim@example.org.", and acts only on **Yes**. Links opened from another
  app are asked about the same way, once you're logged in.
- **Share a contact link…** and **Contact links…**, on **Contacts**: see
  [contact links](#contact-links).
- **Mark all as read and heard**: everything waiting, in every
  conversation, muted or not, on all your devices. **Undo marking**
  follows it for 10 seconds.
- **Status…**: Available, Away, Busy (no notifications) or Invisible
  (shown as offline, but you still hear and can be heard), and a status
  message.
- **Deafen** or **Undeafen**: hear no one in any conversation until you
  turn it back on.
- **Turn on voice activity** or **Turn off voice activity**: see
  [voice activity](settings.md#input).
- **Message of the day**: the server's message, if it has one.
- For server staff: **Reports** (Moderators and above), **Server
  settings** (Owners) and **Server staff**, all its pages. See
  [server and channel staff](staff.md).
- **Settings**.
- **Help**: this guide, in your browser. If no browser can open it, its
  address is shown instead.
- **About Hermod**: see [About Hermod](#about-hermod).
- **Exit**: disconnects and closes Hermod. You stay logged in.

### Contact links

**Share a contact link…** asks how long it lasts (**1 hour**, **1 day**,
**7 days**, the default, or **Does not end**), how many people it works
for (**1 person**, the default, **5 people**, **25 people** or **Any
number of people**), and an optional **Label**, which your server can
read. **Make link** shows it once, as a link and a QR code, to share.
Whoever has it can send you a contact request whatever requests you take
otherwise; the request still waits for your answer.

**Contact links…** lists the open ones, each with **Revoke**, and
**Revoke all**. Hermod asks first. Your contacts stay.

You can make 20 links at once and 60 an hour after that, contact links
and invite links together. A label is at most 64 characters, on one
line.

Your server may give you a test contact, read as "test contact, plays back
what you say", for trying your microphone and sound.

On a wide screen, such as a tablet or an unfolded phone, the tabs and the
open conversation are side by side, as two panes named **Conversations**
and the conversation's name. The divider between them can be made
**Narrower** or **Wider**.

## About Hermod

**About Hermod**, in **More options** and at the bottom of the login
screen, has:

- the version and the commit it was built from;
- **Very experimental**: what that means for you;
- **License**: the copyright, Hermod's license, and **Licenses**, which
  lists the license of Hermod and of each part it includes, with what each
  covers. Choose one to read it;
- **Help and source**: **User guide**, **Report a problem** and **Source
  code**, each opened in your browser. If no browser can open it, the
  address is shown instead.

## A conversation

Long press a list row or use its accessibility actions to talk, mute
notifications, mark the conversation read or unread, or open its settings.
When you return from Settings, your place and unsent message stay in
the open session. Logging out clears drafts.

A conversation has, from top to bottom:

1. **Back** (on a narrow screen), **Conversation options** and
   **Conversation settings**.
2. **Talk** or a notice if you can only listen.
3. **History** shows the oldest item first. It follows new messages while
   you are at the end. Scroll back to read older ones without jumping.
4. **Message to** the conversation, with **Insert emoji** and **Send**.

### Talking

Tab to Talk and use Space, Enter or the directional pad center button.
A held turn stops when the button loses focus. Repeated key events
during one press do not count as a double tap.

The talk button is read as **Talk to** and the conversation's name, and
as **Talking to** while you talk. By default you hold it to talk and
release to stop. After the talk-permit tone, slide your finger up on the
button to keep talking when you lift it. TalkBack also offers **Lock talking**
during a live turn. Hermod says "Talk lock on. Press again to stop."
through the selected speech output. Press the button to stop.

**Settings** > **Push to talk** > **Push-to-talk lock time** also lets
you lock by pressing twice. This starts off. At 200 milliseconds, for
example, press again within 200 milliseconds of the first press while
the turn is live. This keeps that one turn going. Releasing before
permission always cancels. Sliding up works even with the timer off.

If Hermod is checking who joined or a
removal is waiting, the button says you are waiting. Release it to
cancel immediately, even on a headset. With one-press talking, press
again to cancel. The accessibility actions and the notification also
let you cancel. A late answer cannot start a canceled turn.

The phone can show its microphone indicator as soon as you press.
Wait for the talk-permit tone before speaking. Hermod leaves out
sound captured while you wait. A repeated start while waiting does
not create a second request. A refusal clears the waiting indication.

If the headset microphone disconnects while you wait or talk, the turn
ends even if the button never sends a release. Check which microphone
is connected before pressing again.

By default, letting go ends capture. **Push-to-talk release delay**
can keep your microphone live a little longer. Press and hold again
during that time to keep the same turn. A second press inside the
lock time still locks it. Hermod finishes sending the last recorded
samples, including sound held back by the microphone and codec. Your
server can wait up to
30 milliseconds for missing packets. Across servers the hosting server
can wait up to another 250 milliseconds. After release your phone can
play late packets for up to 60 milliseconds. Your reply ends that wait.

Your device can finish a pending removal before it talks. It holds
messages, receipts and voice notes until it has checked the new group.
If everyone in a private channel needs replacing, you may have to wait
for its Owner to come back online and approve the restart.

In
**Settings** > **Push to talk** you can make one press start and the next
stop instead. If the button has no conversation, it says **Choose a
channel or contact**.

Talk tones say when the channel is yours, when someone else starts and
stops, and when you cannot talk, such as when someone else is talking. A
channel or the server can set a talk time limit; when it's reached, your
talking stops and you're told why.

The last conversation you opened stays the one you talk to from the
notification, a headset button, or voice activity, even after you go back
to the tabs.

### The history

Each item has who, when, and what they said, and for a voice message how
long it is. Its reactions follow it, each a button that adds or removes
yours.

An item's actions are **Reply**, **Play** (for voice), and **Message
actions**. Choosing the item plays a voice message. **Message actions**
opens a sheet with:

- a row of quick reactions, and **Custom reaction** for any emoji or word;
- **Reply**, **Play**, **Copy**;
- **See who reacted**;
- **Mark heard** or **Mark unheard**, for a voice message;
- **Mark as unread from here**, for someone else's message: it, and what
  came after it, wait again on all your devices;
- **Report**, for someone else's message: see
  [reporting](#reporting-someone);
- **Delete from this phone**;
- **Delete for everyone…**, for your own messages, and anyone's for a
  channel's staff: the server deletes it, and others' devices stop
  showing it. Hermod asks first.

While replying, the field says **Replying to** and the message, with
**Cancel reply**.

By default, new messages in every conversation are read aloud as they
arrive, such as "Kim in Lobby: on my way"; see
[read aloud](settings.md#accessibility).

### Conversation options

**Conversation options** holds what you can do in the conversation. Its
settings are in **Conversation settings**.

- **Play** and the number missed, or **Stop playing**: plays the voice
  messages you missed, in order, at the speed set in **Settings** >
  **Output**.
- **Mark as read and heard** and **Mark as unread**: see [read and heard
  on all your devices](#read-and-heard-on-all-your-devices).
- **Conversation settings…**: see [below](#conversation-settings).
- **Nudge**: a short buzz and sound on their phone.
- **Who can hear**: who's in the conversation, who's online, who's
  verified, and anyone who isn't your contact. Each person has a
  **Verify** button: see [verifying](#verifying-someone).
- For a contact: **Verify…**, **Report…** and **Block…**: see
  [blocking](settings.md#privacy). **Solo** hears only this contact, and
  **End solo** hears everyone again. Solo is for contacts; a channel is
  disconnected instead.
- For a channel: **Disconnect** or **Connect again**: you stay a member,
  and hear nothing from it while it's disconnected. Its messages still
  arrive.
- For a channel: **Invite link…**, **Invite links…**, **Report…**,
  **Invite someone…**, and for its staff **Reports to the staff…** and
  **Manage channel…**.
- **Remove contact…** or **Leave channel…**. Leaving a channel asks
  first, saying what it means. The last member of a private channel
  deletes it by leaving. An Owner who is the last in a public channel
  can **Disconnect** and keep their place or **Delete channel** for
  everyone. The only Owner of a channel
  others are in can **Offer ownership** to a current member on the same
  server with a device in the channel. They must accept before you can
  leave. **Name a successor** makes the same arrangement in advance
  for when your account closes in good standing. **Clear successor**
  cancels it. If the member loses their last place in the channel you
  will need to choose again.

When a channel closes, Hermod removes the matching copy. If this phone
was offline and cannot match an older copy exactly, it keeps that copy
closed and asks once whether to erase it. A new channel with the same
name is separate.

### Conversation settings

**Conversation settings**, beside **Conversation options** and in it, is
one page of the conversation's own settings. Each change is made at once,
and Hermod says what changed.

- **On the list**:
  - **Pinned, your account**: on every device of yours. Pinned
    conversations come first.
  - **Pinned on this device**: **Same as your account**, **Pinned, on this
    device only**, or **Not pinned, on this device only**.
  - For a channel, **Nickname…**: see [nicknames](#nicknames).
- **Notifications**:
  - **Mute notifications**: no notifications or read-aloud messages from
    this conversation. Voice still plays.
  - **Read messages aloud**: **Use the default**, which says what the
    setting in **Settings > Accessibility** is now, **Always**, or
    **Never**.
- **Voice**:
  - **Mute voice**: hear nothing from this conversation; messages and
    notifications still come.
  - **Volume**: says both volumes, and opens them as a pair: **Volume,
    your account**, on all your devices, then **Volume on this device**:
    **Same as your account** or **Its own volume on this device**, with
    its own slider. Hermod says which changed, such as "Kim: volume 80% on
    this phone, whatever your account says (100%)."
- **History**:
  - **Keep on the server for**: how long the server keeps this
    conversation's messages and voice messages for members who are away,
    with the same choices as your account's, within what your server
    keeps. For a contact, the shorter of your two choices counts. A
    channel's is set by its Admins and Owners; others see it, with "set by
    the channel's Admins". Your account's **Keep on the server for** still
    applies. When it changes, Hermod says so, such as "Kim: Keep on the
    server for is now a week of messages, a day of voice."
  - **Delete this conversation's history on this phone**: Other people
    keep their copies. Hermod asks first.

The row's actions on the tabs pin and unpin it too: **Pin on every
device** or **Unpin on every device**, and **Pin on this device**, **Unpin
on this device** or **Same pin as your account**.

### Invite links

Hermod checks time limits against the phone’s clock. A clock warning at login means you should check the date and time on your device.

A private link includes a fingerprint of the signed staff list. When
joining a public channel by name, Hermod checks the Owner's signed
creation record. If a chain is missing or inconsistent, the app tells
you it is waiting. Ask for another link or try the name again later.

**Invite link…** on a private channel asks:

- **The link lasts**: **1 hour**, **1 day**, **7 days**, the default, or
  **Does not end**.
- **The link lets in**: **1 person**, **5 people**, **25 people**, the
  default, or **Any number of people**.
- **Whoever joins is**: **A member**, the default, **A guest for 1
  hour**, **A guest for 1 day**, **A guest for 1 week**, or **A guest for
  a number of days**, 1 to 30. A guest leaves the channel when the time
  ends, unless an Admin keeps them as a member.
- **Whoever joins only listens**, off by default: they hear and read, and
  cannot talk, write or react.
- **Label (optional)**: shown in the list of invite links. The server can
  read it.

**Make link** shows the link once, as a link and a QR code, with what it
does. A public channel's link is shown at once, with no questions.

With web pages on, invitations, contacts and channels have web links.
The QR code and **Share** use that form. The page sees the visitor's IP
address and browser history may retain the link. When the link goes
straight to the app, Hermod reads it without visiting the web page.

For a private channel, **Copy web link** comes first. Whoever runs your
server could change the page and use this link to join. Choose **Copy
app link** and paste it into Hermod to avoid the web page. Both forms
use one ticket. When the server has no pages you get only the app link.

You can share a text message containing a link to Hermod. It takes the
first supported invite, contact or channel link and asks before joining
or sending a request. If needed, log in to review it. A login link
is never offered through text sharing.

**Invite links…** lists the channel's open links, each with **Revoke**;
its Admins and Owners see everyone's, and have **Revoke all**. Hermod
asks first. Those who joined with a link stay.

### Nicknames

**Nickname…** gives a channel your own name for it, said and shown
before its real name. Only your own devices know it. Leave it empty for
none.

### Listeners

In a channel where you only listen, the conversation says "You are a
listener in" and the channel's name, in place of **Message to** and the
talk button.

### Verifying someone

**Verify…** on a contact, or **Verify** beside someone in **Who can
hear**, shows your words and theirs. You can verify anyone you share a
channel with, not only contacts. Compare the words with them, by voice
or in person. If they match, nobody is listening in between: choose
**Mark as verified**.

Hermod remembers everyone's keys. When someone's keys change, it says so
in each channel you share, as in "Sam's keys changed in Den, perhaps
because they set up the app again.", and warns you before you next talk
in a private channel where that happened. If they were verified,
their audio is held until you **Accept their new keys**, once you've
checked the words again.

### Reporting someone

Staff can't read or hear your conversations. If someone reports a message, staff see what that person chose to send them.

For a channel, the welcome message is selected if available. Turn off
**Include the channel's welcome message if available** to leave it out.
Review the recipients, attachments and retention periods before Send.
Other servers and channel staff control their own copies.

**Report…** on a contact, **Report** on someone's message, or reporting a
channel, opens **Report** and the name **to** your server's **admins**:

- what it sends: only what you tick, with your note. The person isn't
  told who reported. In a conversation with a contact, they may be able
  to tell it was you. What is sent is a copy in plain words and plain
  recordings, not proof of what was said;
- **What happened**: spam, harassment, hate, sexual content,
  impersonation, illegal content, or other. Spam to start for someone who isn't
  your contact, harassment otherwise;
- **What will be sent**: their latest messages here, each to tick, with
  the one you reported ticked. A voice message has **Play the
  recording**, and **Stop playing** stops it;
- **Include the recordings of voice messages you tick**, on by default;
- **Note for the admins (optional)**, at most 1,000 characters;
- for someone on another server: **Let** your server **pass this on to**
  their server's Admins, off by default, with **Include my name if it is
  passed on** and **Pass my note on too**;
- in a channel: **Also send to** the channel's **admins**, off by
  default, with **Include my name** for them;
- **Block** them **too**, off by default.

**Review…** shows the report exactly as it goes. Nothing is sent until
**Send**; **Back** returns to the form. A report that couldn't be sent is
kept as a draft. If the server changes how long it keeps reports before
you send, open **Report drafts…** and choose **Review and send…** to
check the new periods. See [your reports](settings.md#privacy).

## Listening

**Listening…**, in **More options** on the channel tabs, sets how you hear
your channels. Changes to **Listen to** and **Talk back** take effect at
once; the rest takes effect on **Save**.

- **Listen to**:
  - **All channels**, the default: every connected channel is heard.
  - **One channel at a time**: only the selected channel is heard live.
    The others stay connected, their messages arrive, and their voice is
    kept as missed voice messages.
  - **Scan**: the channels on the scan list are heard, one voice at a
    time.
- With all channels: **Talk back to the last channel heard**, off by
  default: the push-to-talk key talks to the channel you last heard, for
  the hold time. **Connect all** and **Disconnect all**, which asks
  first.
- With scan: **Scan list**, a switch for each channel, and **Priority
  channel**, whose voice cuts in on another's, **None** by default.
- With scan, or with talk back on: **Hold time in seconds, 0 to 30**, 4 by
  default: how long the push-to-talk key stays on a channel after a voice
  ends there; and **When the push-to-talk key talks somewhere else**:
  **Say the channel's name**, the default, **Play a sound**, or
  **Nothing**.

While the key is held on a channel, the notification's **Talk to** names
that channel.

## Headsets

When a headset connects or disconnects, Hermod says its name and
"connected" or "disconnected". A headset's
button can talk to the open conversation: in **Settings** > **Push to
talk**, choose **Press to start and stop**, which works with most
Bluetooth headsets, or **Hold to talk**, for headsets that send both press
and release, as wired ones do. Which microphone and output Hermod uses is
in **Settings** > **Input** and **Output**.

### Read and heard on all your devices

What you read or hear on one device is read or heard on all of them. A
message shown in the open conversation counts as read. Text-to-speech
counts only when it finishes the message. If the line is interrupted or
the screen reader cannot confirm delivery, a message in a closed
conversation stays unread.

A voice message is heard when playback finishes or you stop it after
playing into its last second. Sound waiting for the speakers does not
count. If playback never starts, the message stays unheard. Your other
devices stop counting a heard message and say nothing of it when they
connect.

When Hermod connects and something new waits that you did not read or
hear elsewhere, it says it once, such as "Caught up: 3 missed voice
messages in Kim, 2 in Lobby. 5 new messages in Testers." Conversations
with notifications muted are counted, never said.

Marking says what it did, such as "Marked as read and heard: 7 voice
messages and 12 messages in 5 conversations. You can undo this for 10
seconds." When you leave Hermod, what you read and heard goes to your
other devices at once.

The server keeps what you read and heard encrypted, so it cannot read
it. It sees when your devices save it, and how large it is.

## Notifications

Hermod has three kinds of notification, each of which you can change in
Android's settings for Hermod:

- **Connection**: the ongoing one, while Hermod runs in the background.
- **Messages and requests**: messages, reactions to yours, nudges, contact
  requests and invites, while Hermod isn't on screen. Never for
  conversations with notifications muted, or while you're Busy. They go
  when nothing waits any more, read or heard on this phone or another of
  your devices while Hermod is connected.
- **Action needed**: things you need to do, such as opening Hermod once
  after the phone restarts.

The Connection notification has **Talk to** or **Stop talking** for the
conversation you last opened, a **Reply** field for a message to it, which
asks you to unlock the phone first, and **Exit**.
