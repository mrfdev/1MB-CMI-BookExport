# BookExport Player Guide

## Introduction

BookExport lets trusted 1MoreBlock authors use Minecraft's book editor to prepare
guides, rules, news, event information, and other server text. A book can be staged
for staff review before an administrator publishes it for CMI CustomText.

Most players do not need author or administration access. Everyone can use
`/bookexport info` and `/bookexport help` by default to learn what the installed
plugin provides and see the commands available to them.

## How Players Use It

1. Hold a signed book or book and quill in your **main hand**.
2. Try `/bexport preview` for a signed book or `/bexport preview Server Rules`
   for a book and quill. Check the proposed name, pages, size and any markup warnings.
3. Click **Stage** and press Enter with the right book still in hand. You can also
   type `/bexport stage` or `/bexport stage Server Rules` directly.
4. Click **Copy filename** and send that exact name to the reviewer. An existing
   name can add a suffix such as `_1`. Hover over **Details** for the draft ID and
   checksum, or click it to copy the ID.
5. Click **My drafts** or run `/bexport mine` to check the review status. Staff
   publish approved work and refresh CMI separately.

BookExport leaves the book in your inventory. Staging never changes live text.

## Available Features

- Convert written books and books and quills into UTF-8 text.
- Keep Minecraft page order, explicit line breaks, blank lines, Unicode text,
  colors, and decorations supported by the configured output profile.
- Stage a draft for review without immediately changing the live CMI text.
- Preview a draft and follow its status without staff diagnostic access.
- Protect existing published names with safe collision choices controlled by
  administrators.
- Preserve placeholder-looking text for CMI to resolve for the eventual viewer.
- Keep review records free of the book's actual page content.

## Quick Start

For a signed book, use `/bexport preview`, then **Stage**. If your book has
no signed title, ask staff for custom-title access and add a name after
`preview`. Brackets in command help mark arguments. Leave the brackets out.

### When staff request changes

Hold the updated book and open `/bexport mine`. Click **Revise** beside the
latest draft and confirm the suggested command. You can also type
`/bexport revise server_rules.txt` using your own filename. BookExport reuses the
original name, creates a separate draft and reports how the size changed.
Send the new filename to staff. The previous draft keeps its review record and
becomes **Superseded**. Staff review the new draft separately.

Your list follows your server account UUID across name changes. It includes
your own staged books, including older revisions. Published drafts leave this
list. If a button has gone stale, reopen the list before trying again.

## Commands

| Command | What it does |
| --- | --- |
| `/bookexport info` | Shows the introduction, version/build, compatibility, starting commands, and canonical documentation link. |
| `/bookexport version` | Exact alias for `/bookexport info`. |
| `/bookexport help [command]` | Shows commands available to you or help for one topic. |
| `/bookexport preview [--offhand] [title]` | Checks what staging the held book would produce without saving a file. |
| `/bookexport stage [--offhand] [title]` | Always stages the held book for review. A book and quill requires a title. |
| `/bookexport mine [page]` | Shows your staged drafts and their review status. |
| `/bookexport revise <staged-file>` | Stages a new version of one of your drafts using the book in your main hand. |
| `/bookexport export [--offhand] [title]` | Follows the configured workflow. In direct mode it writes to the published folder immediately. |
| `/bookexport` | Uses a signed book's title and follows the configured workflow. |
| `/bookexport list staged [page]` | Lists staged drafts when you have staff listing access. |
| `/bookexport debug preview [title]` | Shows the proposed filename and size with diagnostic access. Using a title also requires custom-title access. |

`/bexport` is an alias for `/bookexport`. Review, approval, publication, history,
configuration, and other diagnostic commands are staff tools. See the
[complete command reference](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/commands.md) for their exact syntax.

## Permissions or Rank Requirements

`/bookexport info` and `/bookexport help` are available to everyone by default.
Book authoring, custom titles, draft listing, review, and publication default to
server operators and may be granted only to selected staff or trusted-author
ranks.

- `bookexport.stage` allows preview, staging, personal drafts and revisions.
- `bookexport.export` also allows those actions, plus normal exports that can go
  straight to the published directory in direct mode.
- `bookexport.export.custom-title` lets an author supply a title when previewing,
  staging or exporting. A revision already has a filename.

Review and publication of staged drafts require separate staff permissions.
See the [permission reference](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/permissions.md) for the complete staff permission
model.

## Rewards, Costs, Limits, and Cooldowns

BookExport itself provides no item, currency, experience, rank, or kit rewards.
It does not charge money, experience, or items, and it does not consume the held
book.

Staff can set a cooldown between saves, a file size limit and shared storage
limits. These are off by default. Previewing a book uses no cooldown. Wait for
the time shown in chat or contact staff if storage is full.

Minecraft and Paper still enforce book limits:

- Up to 100 editable pages.
- Up to 1,024 Java UTF-16 code units per editable page.
- Up to 32 characters for a signed book title.

Visible text capacity is not a fixed character count. Glyph width, formatting,
wrapping, and line breaks determine what fits on a visible page.

## Placeholders

BookExport does not register a PlaceholderAPI expansion for scoreboards or chat.
Placeholder-looking text inside a book, such as `%cmi_user_display_name%`, is kept
unchanged so CMI can resolve it for the player who later views the published text.

Administrators can also use internal filename and page-marker placeholders in the
plugin configuration. Those values are documented in the
[placeholder reference](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/placeholders.md).

## Important Notes

- The main hand is the default. Use `/bexport preview --offhand` followed by `/bexport stage --offhand` to submit the other book. Add a title for a book and quill. `revise` always reads your main hand.
- If a title starts with a flag, type `/bexport stage -- --offhand` to name the draft literally `--offhand`.
- Use `stage` for review even if the server allows direct exports.
- Staff may restrict markup or turn literal angle brackets into fullwidth characters. Tags and placeholders that survive can become active in CMI. Ask a reviewer before using them.
- Private component copies, if enabled by staff, include the original book text, click and hover data. Never include secrets in a book.
- Generated text preserves visible text formatting, but a plain text file cannot
  retain book click events, hover events, insertion events, selectors, or other
  interactive component behavior.
- A markup warning lists counts only. Ask staff to check any unexpected tags
  before publication.
- If staff report that a named draft has an interrupted publication under recovery
  review, do not restage or retry it. BookExport preserves the uncertain transaction
  for administrators to reconcile without exposing the book text.

## Related Features

CMI CustomText is the optional display system used by the default BookExport
profile. CMI is responsible for loading the published file, handling its page
navigation, and resolving supported CMI or PlaceholderAPI tokens for the viewer.
Staff normally reload CMI manually. The server may request a full refresh after completed publication.

The generated format follows the official
[CMI CustomText documentation](https://www.zrips.net/cmi/custom-text/).

## Technical Documentation

Administrators and developers can use the
[BookExport technical overview](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/README.md), plus the detailed
[commands](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/commands.md), [permissions](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/permissions.md), and
[placeholders](https://github.com/mrfdev/1MB-CMI-BookExport/blob/master/docs/placeholders.md) references.

The canonical public page is
[docs.1moreblock.com/custom-server-plugins/bookexport/](https://docs.1moreblock.com/custom-server-plugins/bookexport/).
