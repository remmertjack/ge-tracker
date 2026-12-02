# GET

A RuneLite plugin that appends every Grand Exchange fill to a local CSV file. Nothing is sent anywhere.

## Output

One file per RuneScape profile: `~/.runelite/plugin-data/ge-tracker/<profile>.csv`, one line per fill.

    t,placed,slot,side,item,qty,gp,tax,total,limit,offline

| Column | Meaning |
|---|---|
| `t` | when the fill was seen, unix ms |
| `placed` | when the offer was placed, unix ms; `0` if unknown |
| `slot` | GE slot, from 0 |
| `side` | `B` buy or `S` sell |
| `item` | item id |
| `qty`, `gp` | units and coins this fill added; on sales `gp` is after tax |
| `tax` | GE tax on this fill (2% per unit, rounded down, 5m cap) |
| `total`, `limit` | the offer's total quantity and price per unit |
| `offline` | `1` if it filled while logged out (or while the plugin was off), so `t` is when it was next seen |

Only what filled is recorded: cancelled units, collecting and world hops add no rows. A Modify offer on a
partly filled offer is recorded as the filled part plus a new offer for the rest. Only the main game is
tracked (not Leagues, Deadman or beta worlds).

## Running in developer mode

Needs JDK 11 or 17.

    ./gradlew run

Log in with the Jagex account button in that client's sidebar. Tests: `./gradlew test`.
