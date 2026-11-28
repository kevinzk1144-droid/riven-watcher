# Riven Watcher

A Java application that monitors recent Warframe Market Riven auctions and sends matching listings to Discord.

## The Problem

Warframe's trading channels have so many listings that it is hard to filter
and compare offers. I often miss the Rivens I want because someone else
buys them before I find them.

Riven Watcher checks Warframe Market for Riven listings that match my
criteria and sends them to Discord, so I can find listings without searching
by hand.

## How It Works

1. Read weapon, maximum price, and required positive attributes from
   `watchlist.txt`.
2. Request recent auctions from the Warframe Market API.
3. Select Rivens that match at least one watchlist rule.
4. Send each new match to a Discord channel through a webhook.
5. Save successfully notified auction IDs in `seen_ids.txt` to avoid sending
   them again, including after a restart.
6. Wait 60 seconds and check again.

The watchlist is reread on each check, so it can be changed while the program
is running.

![Riven Watcher system diagram](docs/diagram.png)

## Tech Stack

- **Language:** Java 11 or later
- **Libraries:** Gson and Java's built-in `java.net.http.HttpClient`
- **Data source:** Warframe Market API (`/v1/auctions`)
- **Notifications:** Discord webhook
- **Storage:** Plain-text files for the watchlist and notified auction IDs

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

```powershell
git clone https://github.com/kevinzk1144-droid/riven-watcher.git
cd riven-watcher
```

Gson is included at `lib\gson.jar`.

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

### 4. Configure the watchlist

Edit `watchlist.txt` in the project root. Each rule has this format:

```text
weapon,max price,required positive attributes
```

Example:

```text
# weapon,max price,required positive attributes
boar,500,multishot critical_damage
ax_52,300,toxin_damage
dread,1000,
```

- Use the weapon and attribute URL names returned by Warframe Market.
- The maximum price must be a non-negative whole number.
- Separate required attributes with spaces. Every listed attribute must be a
  positive attribute on the Riven.
- Keep the final comma when no attributes are required.
- A listing without a buyout price does not match.
- Empty lines and lines beginning with `#` are ignored.

### 5. Compile and run

From the project root:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java
java -cp "out;lib\gson.jar" RivenWatcher
```

Leave the program running to continue checking. Press `Ctrl+C` to stop it.

## Example Output

With a configured watchlist, console output may look like this:

```text
Loaded seen IDs: 0
Watcher started. Press Ctrl+C to stop.
Loaded watch rules: 3
Auction status: 200
Number of auctions: 100
Discord notification sent: 6b0a46b287ad1a0539be4ea4
Matches: 1
New notifications: 1
Waiting 60 seconds...
```

A Discord notification includes the auction ID, weapon, Riven name, price,
seller, seller status, and attributes. Listings and counts change over time,
so a check may find no matches.

## Tests

Compile and run the filter checks:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java src\FilterTest.java
java -cp "out;lib\gson.jar" FilterTest
```

The checks cover matching rules, the maximum-price boundary, missing
attributes, a different weapon, and a missing buyout price.

## Roadmap

- [x] Request auction data from Warframe Market
- [x] Parse and display Riven listings
- [x] Filter by weapon, maximum price, and required positive attributes
- [x] Send matching listings to Discord
- [x] Check repeatedly and persist successfully notified IDs
- [x] Add basic error handling
- [ ] Add a seller blacklist and whitelist
- [ ] Add unit tests for deduplication
- [ ] Add a “cheapness” score compared with the market average
- [ ] Track price history and export it to CSV
- [ ] Add Discord commands to change filters
- [ ] Add saved filter preset profiles

## Current Limitations

- Each check examines only the auctions returned by the API; 100 were returned
  during testing.
- The program waits 60 seconds after each check, so processing time adds to
  the interval.
- If Discord accepts a message but the program stops before its ID is saved,
  that listing may be sent again after a restart.
- Invalid watchlist rules are reported and skipped.

## Demo

[Video walkthrough](YOUR_VIDEO_URL)