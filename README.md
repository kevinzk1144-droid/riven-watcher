# Riven Watcher

A Java application that monitors recent Warframe Market Riven auctions and sends matching listings to Discord.

## The Problem

Warframe's trading channels have so many listings that it is hard to filter
and compare offers. The biggest problem for me is that I often miss the
Rivens I want: by the time I find a good one by searching manually, someone
else has already bought it.

Riven Watcher checks Warframe Market for Riven mods that match my watchlist
and sends them to Discord, so I can find listings without searching by hand.

## How It Works

1. Read weapon names from `watchlist.txt`.
2. Request recent auctions from the Warframe Market API.
3. Select Riven listings whose weapon names match the watchlist.
4. Send each match to a Discord channel through a webhook.
5. Remember successfully sent auction IDs while the program is running.
6. Wait 60 seconds and check again.

The watchlist is reread on each check, so it can be changed while the program
is running.

![Riven Watcher system diagram](docs/diagram.png)

## Tech Stack

- **Language:** Java 11 or later
- **Libraries:** Gson and Java's built-in `java.net.http.HttpClient`
- **Data source:** Warframe Market API (`/v1/auctions`)
- **Notifications:** Discord webhook
- **Storage:** A plain-text watchlist file; sent auction IDs are kept in memory

## Setup and Run

The commands below are for Windows PowerShell.

### 1. Install Java and Git

Install a JDK version 11 or later and Git. Check the installations:

```powershell
java -version
javac -version
git --version
```

### 2. Clone the repository

Replace `YOUR_REPOSITORY_URL` with this repository's URL:

```powershell
git clone YOUR_REPOSITORY_URL
cd riven-watcher
```

The project requires Gson at `lib\gson.jar`. Make sure that file is present
after cloning.

### 3. Create a Discord webhook

In Discord, open the settings for the channel where you want notifications:

**Integrations → Webhooks → New Webhook → Copy Webhook URL**

Set the URL as an environment variable in PowerShell:

```powershell
$env:DISCORD_WEBHOOK_URL = 'YOUR_WEBHOOK_URL'
```

Replace `YOUR_WEBHOOK_URL` with your actual URL. Keep it private and do not
commit it to the repository. The variable lasts for the current PowerShell
session.

### 4. Create the watchlist

Create or edit `watchlist.txt` in the project root. Enter one weapon's
Warframe Market URL name per line. For example:

```text
boar
ax_52
dread
```

Empty lines and lines beginning with `#` are ignored.

### 5. Compile and run

From the project root:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java
java -cp "out;lib\gson.jar" RivenWatcher
```

Leave the program running to continue checking. Press `Ctrl+C` to stop it.

## Example Output

With the example watchlist, console output may look like this:

```text
Watcher started. Press Ctrl+C to stop.
Watching: [boar, ax_52, dread]
Auction status: 200
Number of auctions: 100
Discord notification sent: 6b0a401887ad1a053218d961
Matches: 5
New notifications: 1
Waiting 60 seconds...
```

A matching Discord notification includes the auction ID, weapon, Riven name,
price, seller, seller status, and attributes. Listings and counts change over
time.

## Roadmap

- [x] Request auction data from Warframe Market
- [x] Parse and display Riven listings
- [x] Read a watchlist and filter by weapon name
- [x] Send matching listings to Discord
- [x] Check repeatedly and skip already-sent IDs during a run
- [x] Add basic error handling
- [ ] Test error cases and document the results
- [ ] Save sent IDs so they survive a program restart
- [ ] Filter by maximum price and required stats
- [ ] Add unit tests for filtering and deduplication
- [ ] Add a “cheapness” score compared with the market average
- [ ] Track price history and export it to CSV
- [ ] Add a seller blacklist and whitelist
- [ ] Add Discord commands to change filters
- [ ] Add saved filter preset profiles

## Current Limitations

- Sent IDs are stored in memory. Restarting the program may cause the same
  listings to be sent again.
- Each check examines only the auctions returned by the API; 100 were returned
  during testing.
- The program waits 60 seconds after each check, so processing time adds to
  the interval.
- Filtering currently uses weapon names only.

## Demo

[Video walkthrough](YOUR_VIDEO_URL)