# Reviewed publishing and retention

Use the [reviewed example](../examples/reviewed.yml) for an **empty local test workflow**. It writes to `plugins/BookExport/reviewed-output/`, outside CustomText. Existing installations keep their configuration. Do not copy the example over an existing workflow or redirect a server away from its history.

## Recommended policy

| Decision | Recommendation |
| --- | --- |
| Who can submit | Grant `bookexport.stage` to trusted authors. Add `bookexport.export.custom-title` for book and quill submissions. Review inherited export grants. |
| Who can approve | Keep review, approval and publication with separate staff roles where practical. `strict-approval: true` requires an explicit approval of the current bytes. It does not enforce two different people. |
| Author markup | Use `restrict-markup: true` and `escape-cmi-tags: true`. Grant only the markup capability a trusted writer needs. Review the rendered text in a private editor before approval. |
| Existing names | Default to `fail`. Choose `unique` only when a second CMI key is intended. Require an explicit `replace`, independent replace access and a verified backup to update the existing key. |
| Typos and resource use | Enable strict commands and a ten-second cooldown. Start with 1 MiB per submission, 1,000 active files and 256 MiB of active content. Measure the existing workflow before considering these limits elsewhere. |
| Sensitive content | Leave JSON copies and debug logging off. Store private staging, backup, archive, journal and retained folders outside public web directories and CMI. |
| CMI | Keep automatic refresh off. A trusted operator can reload CMI and check the text as a viewer after a successful publication. |

These are local recommendations. A server policy change needs separate approval and a measured capacity check. The default configuration leaves all new restrictions, copies, refresh and age-based pruning off.

To evaluate changes, back up all five workflow roots, including hidden files. Run `/bexport admin validate`. This reads the proposed settings without installing them. On the isolated test server, run `/bexport admin reload`, verify `/bexport admin status` and `/bexport admin recovery list`, then test a restricted author, a reviewer and a publisher separately. Use the actual server UUID for any LuckPerms user grant.

## Staff review

1. Check `/bexport admin inbox unreviewed`. Inspect the current draft with `/bexport admin review rules.txt` and the related versions with `/bexport admin revisions rules.txt`. Counts are advisory. A clean scan does not prove that content is safe.
2. Inspect the exact text privately. Preview the intended filename and any backup with `/bexport admin preview rules.txt fail`. Verify case-insensitive matches before choosing an alternative.
3. Approve with `/bexport admin approve rules.txt`, or request changes with `/bexport admin changes rules.txt`. Use the suggested action promptly. If the file or decision changes, repeat the review.
4. Publish using `/bexport admin publish rules.txt fail`. Verify the resulting file and publication history before announcing it. A warning, missing reply or restart calls for inspection before any retry.
5. Find publications with `/bexport admin history 1 since=2026-12-01 until=2026-12-31 outcome=explicit`. Add `player=<server-uuid>` to match the original stager. Dates apply to publication time and include both UTC dates. Only one outcome filter may be used. Choose `published`, `published-archive-pending`, `implicit`, `explicit`, `fail`, `unique`, `replace` or `restored`. Here `fail` means a successful publication under that collision policy. Declined attempts do not create publications.

## Retention procedure

Review superseded drafts after 30 days. Keep each complete revision chain indefinitely, including both endpoints and the link files in staging. Keep unresolved transactions and incomplete creation markers until they are reconciled. The example permits manual review of unlinked finalized history at 90 days. The plugin never schedules deletion.

| Step | Unpublished draft | Finalized publication |
| --- | --- | --- |
| Permission | `bookexport.admin.discard` | `bookexport.admin.prune` |
| Preview | `/bexport admin discard rules.txt` | `/bexport admin prune <manifest-id>` |
| Eligible record | Verified native draft with no revision links | Fully archived, verified publication at least `retention-days` old with no revision links |
| Retained directory | `staging/.bookexport-retained-<id>/` | `archive/.bookexport-retained-<id>/` |
| Files | Text, manifest and optional JSON | Archived text, manifest, matching replacement backup and optional JSON |

Use the actual configured directories. Pruning defaults to disabled at `retention-days: 0`. Neither operation changes the published text. Both actions remove records from the active lists and can affect future restores. They retain the data on disk. Plan for space for both copies and a separate verified backup.

1. Pause other writers and preserve a complete, verified backup first. Check the recovery journal. Any outstanding journal blocks these operations. Check all names, the manifest UUID, file count and total bytes in the preview.
2. Use the suggested confirmation within two minutes as the same actor. Console prints the full command. A new preview replaces the previous selection. A confirmation is single-use, also on failure. Reloading the configuration or restarting invalidates it.
3. The worker rechecks the selection and checksums under the publication lock. An ambiguous identity, linked revision, symbolic link, incomplete creation, missing backup, changed bytes or a file larger than 8 MiB blocks the move.
4. Check the retained folder. `request.log` identifies the operation, actor and time. Its subsequent lines list SHA-256 values and filenames. Verify the files and require `complete.log` before accepting the move. Keep the receipt and copies together. Retained files remain sensitive.
5. If confirmation failed or `complete.log` is absent, **stop and preserve both locations**. Do not retry, delete a folder, publish a leftover draft or manufacture a completion marker. Compare every original, copy and checksum while the server is stopped. Recover the complete consistent workflow from a verified backup in an isolated root first. Validate history, revision links, replacement backups and recovery status before any separately authorized recovery.

The ordinary `admin restore` command works from active, verified archives or replacement backups. A retained directory is offline evidence. Never drop it directly into CMI or let an older plugin write to the workflow.

## Private components

With `component-sidecar: true`, each newly staged book or revision gets a separate `.bookexport-components-<draft-id>.json` in staging. This file can contain complete page text, click commands, hover text, titles and authors. Treat it as sensitive source material. It stays in staging after publication. An explicit discard or prune includes it when present. Exclude it from support reports, public repositories and analytics.

The sidecar stores a schema number, signed flag, title, author and pages. Signed pages use the Adventure components returned by `BookMeta.pages()`. Writable pages become literal text components. The file is a source snapshot and may differ from subsequently edited text. Publication and approval use the rendered text checksum. The JSON is never executed, restored as an item or copied into the published directory.

The [Paper component API](https://docs.papermc.io/paper/dev/data-component-api/) exposes experimental book data including raw and optional filtered alternatives. The supported path here uses [BookMeta](https://jd.papermc.io/paper/26.4.1/org/bukkit/inventory/meta/BookMeta.html). It does not select or archive both variants, reproduce a viewer's filtering choices or guarantee redaction. Restrict access accordingly.
