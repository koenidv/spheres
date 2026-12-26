# MCP server

Lets a user's own AI assistant (OpenClaw or any other MCP client) read and update their Spheres data.
It runs as the Cloud Function `mcp` and speaks Streamable HTTP:

    https://us-central1-friendly-spheres.cloudfunctions.net/mcp

## Connect OpenClaw

1. In Spheres, open Settings → MCP Server → Connect assistant, then "Copy OpenClaw setup".
2. Paste it into a terminal on the machine that runs the OpenClaw gateway. It adds the token to
   `~/.openclaw/.env` and registers the server:

       SPHERES_MCP_TOKEN=sph_...
       openclaw mcp set spheres '{"url":"https://us-central1-friendly-spheres.cloudfunctions.net/mcp","transport":"streamable-http","headers":{"Authorization":"Bearer ${SPHERES_MCP_TOKEN}"}}'

3. Restart the gateway so it reads the new variable, then check with `openclaw mcp status --verbose`.

`transport` is required: OpenClaw otherwise falls back to SSE, which this server doesn't offer.

## Connect other assistants

The menu next to the setup button switches between assistants:

- **Claude** (web, desktop, mobile): add a custom connector at https://claude.ai/customize/connectors with the server
  address, sign-in method "API key" sent as `Authorization: Bearer`, and the access token.
- **Claude Code** and **Codex**: the app copies a terminal command that replaces any earlier `spheres` server.
- **ChatGPT app**: not possible yet. It only accepts servers with OAuth or without sign-in.

## Spheres Unlimited

The server is only for users with Spheres Unlimited. `mcp` checks `users/{uid}/billing/unlimited` on every request and
answers 403 without it, and `mcpAccessToken` won't create a token. Turning access off always works.

## Tools

| Tool | Purpose |
| --- | --- |
| `search_people`, `get_person` | Look people up |
| `get_upcoming` | Due check-ins, follow-ups, birthdays, dates (also of date blocks) and list items with a due day. Birthdays are left out if the user removed the birthday block |
| `list_spheres_and_events` | Groups and events, plus the user's own lists, text blocks, date blocks and interaction types with their ids |
| `log_entry`, `update_entry`, `delete_entry` | Log interactions and notes, change or remove one. `type_id` sets an own interaction type (kind `other`) |
| `add_person`, `update_person` | Profiles, membership, facts, gift ideas, reminders, list items (`add_list_items`, `update_list_items`, `delete_list_items`), texts (`set_texts`), block dates (`set_dates`) and important dates (`add_important_dates`, `delete_important_dates`) |
| `save_sphere`, `save_event` | Create or change groups and events |

## Blocks

The person page is a list of blocks from Customize. A block is a `list`, `text`, `date` or `details` block. The app has four
built-in blocks: `birthday`, `gifts`, `about` and `details`. Their contents are the person's `birthday`, `gifts`, `note` and `facts`,
which have their own fields. Their ids are never accepted as `list_id` or `block_id`.

- **List block**: items with an optional due day. Use `add_list_items` with `list_id`. They show as `list_items`.
- **Text block**: one text per person. `set_texts` with `block_id` and `text`; an empty text clears it. It shows as `texts`
  (`block_id`, `name`, `text`) when filled. It is stored as one document in `items` with the id `{blockId}_{personId}`.
  It is not a list item and is never due.
- **Date block**: one yearly date per person. `set_dates` with `block_id` and `date` as `month`, `day` and an optional `year`;
  `null` clears it. It is stored in `dates` with the id `{blockId}_{personId}`. Its label is the block's current name.
- **Important dates** without a block (`add_important_dates`) are one-off dates, shown as a line in the person's details.
  `important_dates` lists both kinds and has a `block_id` (`null` for one-offs). `delete_important_dates` works for both.

Contents of a block that no longer exists are left out. Blocks and interaction types come from Customize in the app and can't be
created here; an unknown id gets an error that names the available ones, and nothing is changed. If the user removed the
birthday block, `get_upcoming` leaves out birthdays, and without the details block it leaves out one-off dates. `get_person` still
shows both.
Changing an entry's kind away from `other` clears its type.

People, spheres and events can't be deleted over MCP. For read-only access, limit the tools in OpenClaw:

    openclaw mcp tools spheres --include search_people,get_person,get_upcoming,list_spheres_and_events

## Access tokens

- One token per user. Creating a new one replaces the old one; it can be turned off in Settings.
- `mcp_tokens/{sha256}` stores only the hash, plus uid, time zone and last use. Clients can't read the collection.
- The device that created the token also keeps it, so the app can show it again until sign-out.
- Dates use the time zone of the device that created the token.
- Deleting the account also deletes the token.
- Photo URLs, phone number hashes and billing data are never returned.

## Development

    cd functions
    npm test                # date and due logic
    npm run test:emulator   # end to end against the Firestore emulator, needs a JDK

`functions/mcp/logic.js` mirrors `domain/Logic.kt`. Change both together.

    firebase deploy --only functions:mcp,functions:mcpAccessToken,functions:deleteAccount
