# Riven Watcher

## Project Goal
Warframe's trading channels have so many listings that it is hard to filter
and compare offers. The biggest problem for me is that I often miss the
rivens I want: by the time I find a good one by searching manually, someone
else has already bought it. Riven Watcher checks warframe.market for new
riven mods that match my watchlist and pushes them to Discord right away,
so I get notified in time instead of searching by hand.

## MVP Scope
- Poll warframe.market for newly listed rivens
- Filter by weapon, maximum price, and required stats from a watchlist file
- Skip rivens that were already pushed
- Send each match to a Discord channel with riven name, price, seller, and status

## Future Plans
- "Cheapness" score compared with the market average
- Price history tracking and CSV export
- Seller blacklist / whitelist
- Unit tests for the filter and deduplication logic
- Discord commands to change filters from chat
- Saved filter preset profiles

## Tech Stack
- **Language:** Java
- **Libraries:** java.net.http.HttpClient, Gson
- **Data Source:** warframe.market public API (`/v1/auctions`)
- **Notifications:** Discord webhook
- **Storage:** plain text files (watchlist, processed IDs)

## How to Run (planned)
1. Create a webhook in your Discord channel:
   *Channel Settings → Integrations → Webhooks → New Webhook → Copy Webhook URL*
2. Create a file named `config.txt` in the project root and paste the webhook URL
   into it. This file is listed in `.gitignore` and is never committed.
3. Add the rivens you want to `data/watchlist.txt`, one per line, in the format
   `weapon, max price, required stats`. For example:
   ```
   rubico, 300, critical_chance critical_damage
   soma, 150, multishot
   cedo, 500, status_chance
   ```
   - **weapon**: the weapon's name on warframe.market, in lowercase
   - **max price**: the highest buyout price in platinum you are willing to pay
   - **required stats**: stats the riven must have, separated by spaces
4. Compile and run from the project root:
   ```bash
   javac -cp lib/gson.jar -d out src/*.java
   java -cp out:lib/gson.jar RivenWatcher
   ```
5. Leave it running. Matching rivens will appear in your Discord channel.

## Project Structure
```
riven-watcher/
├── README.md
├── .gitignore          # keeps config.txt and seen_ids.txt out of the repo
├── src/                # Java source code
├── tests/              # tests
├── data/
│   └── watchlist.txt   # rivens to watch for
└── docs/
    ├── eisenhower.pdf  # Eisenhower matrix
    ├── diagram.png     # system diagram
    └── diagram.drawio  # diagram source file
```
