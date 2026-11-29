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
# "*" matches any weapon. This broad rule keeps matches coming in.
*,300,multishot
```

- Use Warframe Market weapon and attribute URL names.
- Use `*` as the weapon to match any weapon. Each check only sees the 100
  newest auctions across all weapons, so a rule for a single weapon often
  shows `Matches: 0` for a long time. The included `*,300,multishot` rule
  matched a handful of listings per check during testing; raise the price
  or remove the attribute for more matches, or delete the line to watch
  only specific weapons.
- The maximum price must be a non-negative whole number.
- Separate required attributes with spaces. Every listed attribute must be
  a positive attribute on the Riven.
- Keep the final comma if no attributes are required.
- Listings without a buyout price do not match.
- Blank lines and lines beginning with `#` are ignored.

A listing is only sent once. To see the same listings again (for example
before a demo), stop the program and delete `seen_ids.txt`:

```powershell
Remove-Item seen_ids.txt
```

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
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java src\SellerBlacklist.java src\SellerWhitelist.java src\MarketHistory.java src\FilterProfiles.java src\RivenTools.java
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
weapon, Riven name, price, seller, seller status, and attributes. With the
watchlist rule `boar,500,multishot critical_damage`, a matching listing is
posted to the channel like this:

```text
------------------------------
ID: 65f2a1c4e8b7d90012ab34cd
Weapon: boar
Riven name: crita-satitis
Price: 350
Seller: ExampleTenno
Seller status: ingame
Attributes:
  [positive] multishot: 87.3
  [positive] critical_damage: 102.5
  [positive] toxin_damage: 76.1
  [negative] zoom: -41.2
```

To post that message, the program sends an HTTP POST to the webhook URL
with the header `Content-Type: application/json` and the text in a single
`content` field. The request body for the message above is:

```json
{"content":"------------------------------\nID: 65f2a1c4e8b7d90012ab34cd\nWeapon: boar\nRiven name: crita-satitis\nPrice: 350\nSeller: ExampleTenno\nSeller status: ingame\nAttributes:\n  [positive] multishot: 87.3\n  [positive] critical_damage: 102.5\n  [positive] toxin_damage: 76.1\n  [negative] zoom: -41.2\n"}
```

Discord answers `204 No Content` when it accepts the message.

The ID, seller, and values above are illustrative. Listings and counts
change over time.

### Warframe Market request and response

Each check sends one HTTP GET request. A GET has no JSON body, so the whole
request is the URL:

```text
GET https://api.warframe.market/v1/auctions?limit=100
```

The `limit` query parameter comes from the `AUCTION_LIMIT` constant in
`src/RivenWatcher.java` (100 by default). During testing the endpoint did
not honor it: `?limit=5`, `?limit=100`, and `?limit=200` all returned the
100 most recent auctions. The program therefore also enforces the limit
itself and examines at most `AUCTION_LIMIT` auctions from each response.

The response is a JSON object with the auctions in `payload.auctions`. A
shortened sample with one auction (the real array has 100 entries, and the
IDs and seller here are illustrative):

```json
{
  "payload": {
    "auctions": [
      {
        "id": "65f2a1c4e8b7d90012ab34cd",
        "buyout_price": 350,
        "starting_price": 350,
        "top_bid": null,
        "platform": "pc",
        "closed": false,
        "visible": true,
        "is_direct_sell": true,
        "created": "2026-11-29T04:59:58.000+00:00",
        "updated": "2026-11-29T04:59:58.000+00:00",
        "owner": {
          "id": "5d1e7b3a9c4f2a0011de56ef",
          "ingame_name": "ExampleTenno",
          "status": "ingame",
          "reputation": 5,
          "platform": "pc",
          "region": "en"
        },
        "item": {
          "type": "riven",
          "weapon_url_name": "boar",
          "name": "crita-satitis",
          "mod_rank": 0,
          "mastery_level": 12,
          "re_rolls": 0,
          "polarity": "vazarin",
          "attributes": [
            { "value": 87.3, "positive": true, "url_name": "multishot" },
            { "value": 102.5, "positive": true, "url_name": "critical_damage" },
            { "value": 76.1, "positive": true, "url_name": "toxin_damage" },
            { "value": -41.2, "positive": false, "url_name": "zoom" }
          ]
        }
      }
    ]
  }
}
```

The program reads `id`, `buyout_price`, `owner.ingame_name`, `owner.status`,
`item.type`, `item.weapon_url_name`, `item.name`, and `item.attributes`.
Auctions whose `item.type` is not `riven` (for example `lich` or `sister`)
are skipped, and `buyout_price` is `null` for auctions without a buyout.

## Tests

Compile and run the filter and blacklist checks:

```powershell
javac -cp "lib\gson.jar" -d out src\RivenWatcher.java src\SellerBlacklist.java src\SellerWhitelist.java src\MarketHistory.java src\FilterProfiles.java src\RivenTools.java src\FilterTest.java src\SellerBlacklistTest.java src\RoadmapTest.java
java -cp "out;lib\gson.jar" FilterTest
java -cp "out;lib\gson.jar" SellerBlacklistTest
java -cp "out;lib\gson.jar" RoadmapTest
```

## Roadmap

- [x] Request auction data from Warframe Market
- [x] Parse Riven listings
- [x] Filter by weapon, maximum price, and required positive attributes
- [x] Send matching listings to Discord
- [x] Persist successfully notified auction IDs
- [x] Add basic error handling
- [x] Add a seller blacklist (Schedule feature)
- [x] Add a seller whitelist
- [x] Add tests for deduplication persistence
- [x] Add a price comparison against locally observed listings
- [x] Track observed price history and export it to CSV
- [ ] Add Discord slash commands to change filters
- [x] Add saved filter preset profiles

## Current Limitations

- Each check examines at most `AUCTION_LIMIT` (100) auctions. The API returned
  100 per request during testing regardless of the `limit` parameter, so
  raising the constant above 100 does not fetch more.
- The program waits 60 seconds after each check, so processing time adds to
  the interval.
- If Discord accepts a message but the program stops before its ID is saved,
  the listing may be sent again after a restart.
- Invalid watchlist rules are reported and skipped.

## Seller whitelist

Optionally create `seller-whitelist.txt`, with one seller name per line.
An absent or empty file allows all sellers. When nonempty, only those
sellers are allowed. The blacklist takes precedence. Both lists are read on
each check; matches are case-insensitive.

## Local price history and comparison

The program records each observed Riven with a buyout price once in
`price-history.csv`. The notification compares a listing against the average
of at least three **other locally observed listings** of the same weapon.
The percentage can be negative when the price is higher than the average.
This is not a complete market average: it depends on observed listings and
does not adjust for attributes, ranks, or whether an item sold. The
`RivenTools export` command copies the history to `price-history-export.csv` on
the computer running the watcher.

## Filter profiles and CSV export

From the project root, save or restore a watchlist profile, or export the
locally observed price history:

```powershell
java -cp "out;lib\gson.jar" RivenTools save my_profile
java -cp "out;lib\gson.jar" RivenTools load my_profile
java -cp "out;lib\gson.jar" RivenTools export
```

Profiles are stored under `filter-profiles/` and restore `watchlist.txt`.
Names may contain letters, numbers, underscores, and hyphens only. Export
writes `price-history-export.csv`. Stop the watcher before exporting.

## Demo

[Video walkthrough](YOUR_VIDEO_URL)
