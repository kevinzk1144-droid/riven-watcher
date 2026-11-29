# Riven Watcher

A Java application that monitors recent Warframe Market Riven auctions and sends matching listings to Discord.

## The Problem

Warframe Market has many Riven listings, and it is easy to miss a listing
while searching manually. Riven Watcher checks recent auctions against a
watchlist and sends matching listings to Discord.

## How It Works

At startup, the program loads the Discord webhook URL from the
`DISCORD_WEBHOOK_URL` environment variable and the already-notified auction
IDs from `seen_ids.txt`. If the variable is not set, the program prints an
error and exits. It then repeats the following polling loop:

1. **Poller:** Send an HTTP GET request to the Warframe Market
   `/v1/auctions` endpoint and parse the Riven auctions from the JSON
   response. If the API returns an error or times out, log it and skip this
   round.
2. **Filter:** Read weapon names, maximum prices, and required positive
   attributes from `watchlist.txt` and blocked seller names from
   `seller-blacklist.txt`, then discard listings that do not match.
3. **Deduplication:** Drop auction IDs already stored in `seen_ids.txt`.
4. **Notifier:** Send each new match to the Discord channel with an HTTP
   POST to the webhook, and append successfully sent IDs to `seen_ids.txt`.
5. **Wait:** Wait 60 seconds, then poll again until the user presses
   `Ctrl+C`.

The watchlist and blacklist are reread on each check.

![Riven Watcher system diagram](docs/diagram.png)

> The editable source of the diagram is `docs/diagram.drawio`.

## Tech Stack

- **Language:** Java 11 or later
- **Libraries:** Gson and Java's built-in `java.net.http.HttpClient`
- **Data source:** Warframe Market API (`/v1/auctions`)
- **Notifications:** Discord webhook
- **Configuration:** `DISCORD_WEBHOOK_URL` environment variable for the
  webhook URL
- **Storage:** Plain-text watchlist, seller blacklist, and notified-ID files

## Setup and Run

The following commands are for Windows PowerShell.

### 1. Install Java and Git

Install a JDK version 11 or later and Git. Verify the installations:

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

The Gson library is included at `lib\gson.jar`.

### 3. Create a Discord webhook

In Discord, open the settings for the channel where you want notifications:

**Integrations → Webhooks → New Webhook → Copy Webhook URL**

Set the URL in your current PowerShell session:

```powershell
$env:DISCORD_WEBHOOK_URL = 'YOUR_WEBHOOK_URL'
```

Replace `YOUR_WEBHOOK_URL` with your actual URL. Keep it private and do not
commit it to the repository. You must set it again in a new terminal session.
If the variable is not set, the program prints
`Error: DISCORD_WEBHOOK_URL is not set.` and exits.

### 4. Configure the watchlist

Edit `watchlist.txt` in the project root. Each line uses this format:

```text
weapon,max price,required positive attributes
```

For example:

```text
# weapon,max price,required positive attributes
boar,500,multishot critical_damage
ax_52,300,toxin_damage
dread,1000,
```

- Use Warframe Market weapon and attribute URL names.
- The maximum price must be a non-negative whole number.
- Separate required attributes with spaces. Every listed attribute must be
  a positive attribute on the Riven.
- Keep the final comma if no attributes are required.
- Listings without a buyout price do not match.
- Blank lines and lines beginning with `#` are ignored.

### 5. Configure the seller blacklist

Edit `seller-blacklist.txt` in the project root. Add one seller name per
line:

```text
# One blocked seller name per line.
ExampleSeller
```

Seller names are compared without regard to capitalization. Blank lines and
lines beginning with `#` are ignored. If the file does not exist, no sellers
are blocked.

### 6. Compile and run

From the project root:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java src\SellerBlacklist.java
java -cp "out;lib\gson.jar" RivenWatcher
```

Leave the program running to continue checking. Press `Ctrl+C` to stop it.

## Example Output

Console output may look like this:

```text
Loaded seen IDs: 6
Watcher started. Press Ctrl+C to stop.
Loaded watch rules: 1
Blocked sellers: 1
Auction status: 200
Number of auctions: 100
Blocked matches: 1
Matches: 0
New notifications: 0
Waiting 60 seconds...
```

A Discord notification for an unblocked match includes the auction ID,
weapon, Riven name, price, seller, seller status, and attributes. Listings
and counts change over time.

## Tests

Compile and run the filter and blacklist checks:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java src\SellerBlacklist.java src\FilterTest.java src\SellerBlacklistTest.java
java -cp "out;lib\gson.jar" FilterTest
java -cp "out;lib\gson.jar" SellerBlacklistTest
```

## Roadmap

- [x] Request auction data from Warframe Market
- [x] Parse Riven listings
- [x] Filter by weapon, maximum price, and required positive attributes
- [x] Send matching listings to Discord
- [x] Persist successfully notified auction IDs
- [x] Add basic error handling
- [x] Add a seller blacklist (Schedule feature)
- [ ] Add a seller whitelist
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
  the listing may be sent again after a restart.
- Invalid watchlist rules are reported and skipped.

## Demo

[Video walkthrough](YOUR_VIDEO_URL)