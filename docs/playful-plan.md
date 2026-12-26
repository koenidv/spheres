# Plan B: Little worlds & Keepsakes (1.6)

## Context
The app is already a bit playful. Two well-made features should reward time spent with people without making the app feel cheap.

**Decided**
- **Little worlds** and **Keepsakes**, free for everyone.
- **On by default**, with one switch that removes both. It's saved as on / off / not chosen, so switching to a one-time invitation later means changing one default.

**Principles:** no points, levels, streaks, leaderboards, reminders or loss. Nothing asks people to open the app more often.

## Little worlds
- Each sphere is a small pixel planet, unique to that sphere: small in the sphere card (replaces the people icon), large at the top of the sphere page.
- **What grows:** meeting up builds houses and campfires, calls add antennas, chats add flowers, events add balloons, amazing moments add something rare. A few members walk around on it.
- **Pace:** one person counts once a day, so logging a lot at once doesn't speed it up. Quick at first, slower later.
- Lights go on at night in local time. Nothing withers with time; only deleting interactions or moving people changes a world.
- After logging, the message sometimes says "Family's world got a new tree". No popup.
- Worked out from existing interactions and never stored, so long-time users start with grown worlds.

## Keepsakes
- A shelf of 20 pixel objects, opened from the Spheres tab. Found ones show the date and person. The rest are empty spots, without hints or a counter.
- A new one drops in once, after the log sheet closes, at most one a day. Those already earned are placed quietly with one message ("7 keepsakes were already waiting").
- Found ones stay, even if the interaction is deleted later.

| Object | Found through |
|---|---|
| Campfire | first interaction |
| Coffee cup | 10 meetups |
| Old telephone | 10 calls |
| Boomerang | talking again after 6 months |
| Message in a bottle | call or chat over 3,000 km (only if location is already on) |
| Globe | people in 5 countries |
| Street sign | people in 10 cities |
| Slice of cake | talking on someone's birthday |
| Candles | five different birthdays |
| Ribbon | first gift given |
| Tree ring | a year with one person |
| Old oak | five years with one person |
| Four leaves | one person in all four quarters of a year |
| Night lamp | logged between midnight and 4 |
| Sparkler | talking on 1 January |
| Party hat | an event with 5 people |
| Venn rings | someone in 3 spheres |
| Rainbow | an amazing time after a rough one |
| Gold star | three amazing times in a row with one person |
| Notebook | 25 notes |

## How it's built
- `domain/Worlds.kt`: turns a sphere, its people and entries into a list of things on the planet. Pure, with the same result on every device; seeded by sphere id like `PixelAvatar.kt` does with names. Members come from the existing `inSphere`.
- `domain/Keepsakes.kt`: one small rule per object, pure.
- `settings/play` in Firestore: the switch and found keepsakes with date and person. If plan A isn't live yet, today's rules already allow it.
- `ui/components/WorldArt.kt`: draws on a pixel grid like `PixelIcon`, cached, and still while a sheet covers it, like the radar.
- `ui/screens/KeepsakesScreen.kt` with route `/keepsakes`; `SphereCard` in `SpheresScreen.kt` and the header of `SphereScreen.kt` show the world.
- The switch sits on the Customize screen under "Playful things" and is never locked. When it's off, sphere cards look exactly like today.

## Steps (one commit each)
1. **Artwork first:** a sheet with one planet at five stages, the things that grow on it, and all 20 objects. You approve it before I build further.
2. Worlds in the sphere card and sphere page, with the switch
3. The message after logging
4. Keepsake rules, shelf, drop-in moment

## Verification
- Unit tests: worlds are deterministic, count once per person and day, and never shrink as time passes; every keepsake rule has a case that finds it and one that doesn't.
- Screenshots at phone, tablet and desktop size: empty, small and grown world, day and night, shelf empty and full.
- Performance: scroll the Spheres tab with 20 spheres and thousands of entries.
- By hand: the first start with old data shows one message only; with the switch off nothing is left; found keepsakes show up on a second device.
