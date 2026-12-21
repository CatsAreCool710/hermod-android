# Server and channel staff

A server and each channel have staff at three levels: **Moderator**,
**Admin** and **Owner**. Each level can do everything the one below it can.
Nobody can act on someone above them, but people at the same level can act
on each other. Hermod shows each person only what their level allows.

## Managing a channel

For staff actions, select a member or enter an address. You can also
pick a member when reporting someone or choose a contact to invite.

Wait for a change to be confirmed. If your connection drops before the
channel answers, Hermod checks the signed result after reconnecting.
If Hermod cannot confirm the change, review the staff and rules before
trying again.

**Manage channel…**, in a channel's **Conversation options**, is there for
its staff. It shows the channel's staff and its settings, then:

- **Moderators**: **Kick** someone. From a public channel they can
  rejoin at once. From an invite-only channel they come back only with
  an invite link made after the kick: the members' apps remember it.
- **Admins**: also **Kick and change key**, in an invite-only channel:
  it puts someone out and moves the channel to a new key, so every old
  invite link stops working too, and they come back only with a new one.
  Hermod asks first: "Kick Kim from Den and change its key? They cannot
  come back with the link they joined with, only with a new invite
  link." Someone on the channel's staff must be taken off it first. Also
  **Ban** and **Unban**; the channel's settings, such as
  its talk time limit and welcome message; and choosing Moderators. An
  Admin can only add, change or remove Moderators.
- **Owners** can also choose Admins and **Delete channel**, which
  deletes it, its history and its settings for everyone. A private
  channel has one Owner. A public channel can have several, all on its
  home server.

Type the person's **Address or name**, then choose what to do. Hermod
asks before each one. For the same person, its Admins also have:

- **Make a listener**: they hear and read, and cannot talk, write or
  react. **Make a full member** undoes it.
- **Keep as a member**: a guest whose pass would end stays a member.

Then, where your level allows:

- **Members may send reports to the staff**, on by default: members can
  report what is said in the channel to its staff, as well as to the
  server's.
- **How far back people who join can read and hear**, for Admins: a
  drop-down of **Nothing from before they join**, **The last hour**,
  **The last day**, **The last week** and **All the history the channel
  keeps**. A public channel gives the last day to start, an invite-only
  channel nothing. When someone joins, a member's device hands them the
  keys to that history, and their app says so, as in "Den: you can read
  and hear the last day of history." **Guests get it too**, off by
  default, gives guests the same; otherwise a guest gets nothing from
  before they joined.
- For an invite-only channel, **Members may invite**, the default, or
  **Only staff invite**.
- **Public list**, for an invite-only channel's Owners: whether it's on
  your server's public list. **Put on the public list…** asks for a
  **Description**, which the server and everyone who sees the list learn
  with the channel's name; **Change the description…**; and **Take off
  the public list**, which asks first. Once listed, **People may ask to
  join**, on by default: those who see it on the list can ask, and you let
  them in or decline on the **Requests** tab.
- **Servers**: with no list of servers, the channel takes people from any
  server. **Allow server** starts or adds to the list, after which only
  people on the servers on it can be in the channel. **Take off the
  list** removes that server's people, and **Allow any server** deletes
  the list; both ask first.
- **Open to other servers**, for a local channel's Owners: it moves to its
  new address, such as `#General@example.org`, and old links stop
  working. It cannot be made local again. Hermod asks first.

**Reports to the staff…**, in a channel's **Conversation options**, lists
the reports members sent to its staff, which your phone keeps, each with
**Read** and **Delete**. Your phone keeps at most 10 reports about one
person in one channel, deleting the oldest about that person past that,
and at most 100 for one channel, deleting the newest about whoever the
fewest reports are about. So many reports about one person do not push
out a report about someone else. Your other devices do not get them.

## Server staff

**Server staff**, in **More options** on every tab, is there for the
server's staff. **Reports** and **Server settings** are also in **More
options** on their own, opening straight to that page; **Back** from them
returns to the tabs. Each page is there only for the levels that can use
it:

- **Reports** keeps server order. Back from a case returns to its row.
  Each row shows the number, subject, date, category and forwarding
  consent. **Read report** asks the server for the evidence. It checks
  your role and records the read. You can dismiss it, mark it acted on,
  or pass it on with permission. A complaint about a person gives no
  control over their channel.
- For an invite-only channel, open a report. Only a case the server can
  verify lets you suspend or permanently delete the reported channel.
  Suspending resolves the report. Reopen the case on this page or in
  the staff web pages to lift that suspension. Closing the details
  clears them from the screen.
- **Public channels** shows hosted public channels, their Owners, member
  and online counts, limits and suspensions. An invite-only channel
  stays off this list even if it appears in the public directory.
  You can hide it from the directory, stop new joins, suspend it or
  confirm permanent deletion. Lift each suspension separately. Any
  others stay in force. Admins and Owners can set a **Member limit…**.
  Leave the field empty for the default or enter 0 for no limit.

  Only a channel Owner can offer ownership to a member on its home
  server. That member must have a device in the channel and accept.
  Being on the server staff gives no right to read or hear a channel.
- **Sign-ups** (Admins): the people waiting for approval, each with their
  note. **Approve** or **Reject**.
- **Accounts** (Admins) lets you filter by name. It shows every account, with whether it's suspended, kept
  out of public channels, or local to this server. **Disable** logs
  someone out everywhere until an Admin enables the account again.
  **Review permanent closure** shows the consequences before asking
  for confirmation. Suspending an account also suspends its private
  channels. Closing it while suspended deletes those channels even if
  someone accepted succession. The successor keeps their own account
  and channels. **Act on…** offers these choices.
  - **Warn**: their apps show it once, as from the server's Admins;
  - **Suspend**, for **1 hour**, **1 day**, the default, **3 days**, **7
    days** or **30 days**, with a reason they're told: they're logged out
    everywhere and cannot log in until it ends; **End the suspension**
    undoes it;
  - **Keep out of public channels**, with a reason for the server's
    record, which they aren't told; **Let back into public channels**
    undoes it.

  **Make local** makes an account local to this server, which they cannot
  change back themselves, and asks first; **Let reach other servers**
  undoes it. **Invite-only channels…** gives one account its own number
  of invite-only channels, 0 for no limit, or empty for the server's
  number. Owners also set
  each account's role: Moderator, Admin or None. Owners themselves are
  made on the server, not in the app, and an Owner's role cannot be changed
  here.
- **Bot requests** (Admins): accounts asking to be bots, to approve or
  reject, and the approved bots, with **Remove bot label**.
- **Announcements** (Admins): **Send to everyone**, and the **Message of
  the day**.
- **Blocked channel names** (Admins): names no one can give a new channel.
- **Server settings** (Owners): the server's name, its **Description**
  (shown on the web pages and before people sign up), the web pages'
  accent colors for the light and dark themes, such as `#1d4ed8` (the
  server refuses one too faint to read against that theme's background,
  and says which), **Who can sign up**
  (anyone, anyone with Admin approval, or Admins only, though invites
  still work), the talk time limit, **Highest voice quality** (from
  Minimal to High; no one talks higher on the server), **Shortest voice
  packets (people choose this or longer)** (10, 20 or 40 ms), how
  long the server keeps history for members who are offline, invites,
  **Hours between fresh keys in conversations where something was said**
  (4 to 168, 24 to start with), **Days before a device that stayed away
  is removed from conversations** (30 to 365, 90 to start with), and
  channels, including **Who can list private channels in the public
  directory** (**Server staff only**, the
  default, **Everyone**, **The server's Admins and Owners** or **Nobody**)
  and **Who can create invite-only channels** (**Everyone**, the
  default, or the same choices), **Invite-only channels per account**
  (25 by default), the
  most **Members of an invite-only channel** (100) and **Members of a
  public channel** (1,000), 0 each for no limit, and channels everyone
  joins. The server's staff aren't limited. Keeping less history deletes what is older from the server, for
  everyone, so Hermod asks first.
- **Server** (Owners): **Pairing ticket**: **Lasts, in minutes**, 30 by
  default, 1 to 1,440, and **Make a pairing ticket**, shown once to give
  to another server's operator in a way you trust. It pairs that server
  with yours, once. Then **Schedule restart**, in some minutes and with a
  reason shown to everyone, and **Cancel restart**.

Whether new accounts start local to the server is set in the server's own
settings, not in the app.

**Open admin page in browser** opens the server's own admin page.

## Email and rules

Under **Server settings**, Owners can require email verification, enable password reset, set the account limit per address and test delivery. Mail delivery is configured on the server. The shared wait before a reset or web deletion takes effect ranges from zero to seven days, in seconds. It starts at 3600. Server rules are separate from the message of the day. Leave them empty for no agreement step. Updated rules appear once at the next login.
