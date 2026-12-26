# Plan A: Customize (1.5)

## Context
Spheres should fit whatever people need, closer to a CRM, without losing its simplicity.

**Decided**
- A screen behind Settings. All of it needs **Unlimited**. Free users can look around, and changing anything opens the Unlimited sheet. Existing buyers get everything.
- Included: own lists, days on list items, important dates, own detail suggestions, page arrangement, no-rhythm radar ring, own rhythms, own interaction types.

**Principle:** someone who never opens Customize sees today's app. The one difference is that the empty Gift ideas card becomes a chip.

## What people will see

**Customize screen** (`/settings/customize`), opened from a row in Settings. Each row opens a sheet.
1. **Lists**: ready-made ones to switch on (Promises, Lent out, Shared experiences, Travel plans) and "Make your own" with name, icon and color.
2. **Person page**: reorder or hide cards; own detail suggestions (Job, Partner, Kids, Allergies, or typed).
3. **Radar and rhythms**: "Show people without a rhythm"; own rhythms (every N days, weeks or months, with name and color).
4. **Interactions**: own types (name, icon, color), such as Gaming or Letter.

**Person page**
- **Empty = chip, filled = card.** Lists, Gift ideas and dates are chips under "What else do you know?" until they hold something. At most 6 chips, then "+3".
- List cards work like Gift ideas today: tick the box, tap the text to edit, right-click or long press for Copy and Delete.
- A list item can have a day ("Drill, back by 12 March").
- Important dates share one card with the birthday.
- Hiding a card hides it for every person and never deletes anything.
- The Note sheet ("Note / Gift idea" today) also offers the active lists.

**Due and reminders**
- "Birthdays" becomes "Dates" and includes important dates. A new "From your lists" section shows open items due within 7 days or overdue.
- One reminder at 9 on the day.

**Radar**
- People without a rhythm get a calm grey outer ring, sorted by name, with no health bar and no badge. They don't count as "staying in touch".
- Own rhythms get their own ring in their color.

## Data
**Main risk:** apps up to 1.4 replace the whole person when saving (`saveDocument` in `data/FirestoreBackend.kt` sends no `updateMask`), so an older device would erase any new field on `Person`. New data therefore gets its own documents under `users/{uid}/`:

| Document | Content |
|---|---|
| `items/{id}` | personId, listId, text, done, day?, createdAt |
| `dates/{id}` | personId, label, month, day, year? |
| `settings/customize` | lists, rhythms, interaction types, detail suggestions, card order, hidden cards, no-rhythm switch |

- `gifts` stays on `Person`; only its card is shared with the new lists.
- Own interaction types are saved as `kind = other` plus a new `typeId` on `Entry`. Older apps show "Other"; if one edits the entry, the own type is lost.
- Own rhythms need no new person field: `intervalDays` already takes any number.
- From now on `saveDocument` sends an `updateMask`, so later versions don't have this problem.

## App
Paths are under `composeApp/src/commonMain/kotlin/de/koenidv/spheres`.
- `domain/Models.kt`: `ListItem`, `ImportantDate`, `Customization`, `Entry.typeId`.
- `data/SpheresStore.kt`: load, cache, refresh, export and clear the new data like the existing collections (`syncRemote`, `refreshFromRemote`, `loadCachedDataForUser`, `persistLocalData`, `exportData`, `signOut`). Deleting people also removes their items and dates, and undo restores them (`removePeople` / `putBack`). Deleting a list deletes its items, with undo.
- Unlimited: new `PaywallReason.Customize`, checked in `openSheet` like the existing limits, plus a perk row in `ui/sheets/UnlockSheet.kt`. After a refund everything stays readable, tickable and deletable; only adding stops.
- `ui/screens/PersonScreen.kt`: turn `GiftsCard` / `GiftCheck` into a shared `ListCard`; draw cards in the saved order; extend `AddMore`.
- Rhythms: `intervalInfo` and every use of `INTERVALS` in pickers and filters take built-in plus own rhythms, provided through a composition local in `App.kt`.
- `ui/components/Radar.kt`: `RadarPerson.intervalDays` becomes nullable, plus the extra ring. `Radar` already accepts its rings as a parameter.
- Interaction types: `KINDS` in `LogSheet.kt`, the maps in `EntryRow.kt`, filters in `HistoryScreen.kt`.
- `domain/Reminders.kt` (`computeSchedule`) and `ui/screens/DueScreen.kt` for dates and item days.
- New `ui/screens/CustomizeScreen.kt` with its sheets, and about 10 icons in `PixelIcon.kt`.
- Reuse `Card`, `CardLabel`, `PixelSwitch`, `Tile`, `ColorField`, `SheetForm`, `SmallAction`, `contextMenu`. Menus leave out the primary action.

## Server
- `firestore.rules`: take `items`, `dates` and `settings` out of the general rule. Creating items and dates and changing `settings/customize` need Unlimited. Editing and deleting existing items and dates stays free. Other `settings` documents are free, which plan B uses.
- `functions/mcp/server.js`: the assistant can read and add list items (and tick them off), dates and own interaction types.
- Account deletion already removes everything under the user.
- Rules and functions go live **before** the app update; both stay compatible with 1.4.

## Steps (one commit each)
1. Data, sync, rules, Customize screen, own lists
2. Days on items, important dates, Due, reminders
3. Detail suggestions, page arrangement
4. No-rhythm ring, own rhythms
5. Own interaction types
6. Assistant support, Unlimited sheet

Deploying and store uploads wait for your go.

## Verification
- Unit tests: reminders for dates and items, rhythm lookup, decoding data without the new fields.
- Emulator tests (`npm run test:emulator` in `functions/`): free accounts can't create items, dates or customizations and Unlimited ones can; a 1.4-style person save leaves items untouched; the new assistant tools.
- Compile Android, iOS and web: `./gradlew :composeApp:wasmJsDevelopmentExecutableCompileSync :composeApp:iosSimulatorArm64Test :androidApp:compileDebugKotlin`
- Screenshots of the web demo at phone, tablet and desktop size: Customize free and Unlimited, person page with 0, 1 and 8 lists, radar with the extra ring. Plus Android and iOS simulators.
- By hand: undo for a deleted person, list and item; two devices with one still on 1.4.

## More ideas (not included, say which to add)
- **How people know each other** (my favorite): "Mia is Tom's sister", shown on both pages. The most useful CRM feature still missing.
- **Lists for certain spheres**: "Projects" only for Work, "Lent out" only for Friends. Keeps pages calm with many lists.
- **All of one list**: everything lent out, across all people, on one screen.
- **Starter sets**: "Close friends", "Networking" or "Family" switch on fitting lists and rhythms in one tap.

## Changed while building
- Gift ideas is a list like any other, on by default. The gifts themselves stay on `Person`, so 1.4 keeps working.
- The built-in rhythms and interaction types can be renamed, restyled and deleted too. Deleted ones come back as a chip.
- Deleting a list, rhythm or interaction type asks first, because it changes something for everyone. Undo is still offered.
- **The person page is made of blocks.** They replace the separate settings for lists, card order and hidden cards.
  - A block is a list, a date (one day a year), a text, or the details (only one). Each has a name, an icon, a color and a place on the page, set right on the Customize screen.
  - With "Always show" it's on the page even while it's empty, with a friendly text. Otherwise it's a chip at the bottom until it's filled in. Only Gift ideas is always shown at first, which is how the app was before.
  - The details can ask for things to know (text) and days to remember (date). One-off details and dates stay possible.
  - Birthday, Gift ideas, About and Details can be removed, which keeps what's in them. Without Birthday or Details there are no reminders for the days in them. Other blocks are deleted with their contents, after asking, with undo.
  - Birthday, gifts, about and details stay on `Person`. Other texts are in `items` and other dates in `dates`, with the id `{blockId}_{personId}`, so two devices can't create a second one.
- An interaction is "Other" when nothing is picked. It's never offered, and can't be changed or deleted.
- **Rhythms:** without Customize there are Weekly, Monthly, Quarterly and Yearly. 2 Weekly and Half-yearly are suggestions now, but whoever already has people on them keeps those rings. Every rhythm can be renamed.
- **Details:** "Detail" under "What else do you know?" opens a menu with the details picked in Customize, plus "Something else". With "Always show", empty details are listed too.
- **Colors:** any color can be picked, next to the ready-made ones.
- **The user's own face** is in `settings/profile`, free for everyone, and opens by tapping yourself in Settings.
