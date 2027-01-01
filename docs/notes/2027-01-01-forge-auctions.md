# Forge advice names auction items (#1771)

- Our price data holds offers, never sales. A feature that recommends making something for the Auction House needs proof that it
  sells: count it in `https://api.hypixel.net/v2/skyblock/auctions_ended` (the last minute, ask every 40 s), as in
  [mining.md](../mining.md#what-a-free-forge-slot-could-earn). Keep ids, prices and times only, never the names of sellers.
- Value it at the lowest of `lowestBin` and both `averageBin`, and not at all without a past.
