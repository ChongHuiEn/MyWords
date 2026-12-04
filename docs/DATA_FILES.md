# 2.4 Data Files

MyWords stores its main records in five text files under `data/`. `FileManager` reads and writes these files, while `RecordCodec` converts fields to and from pipe-separated text lines. The browser adds `browser.txt`, which is also read and written through `FileManager`. When AI replies are displayed, `FileManager` can also append them to `ai_log.txt`. Thus, six files are present in the current sample data folder; `ai_log.txt` may be created at runtime, making seven possible files.

Each file begins with a header in the form `#MyWords|1|TYPE`, followed by one record per line. Records use `|` between fields. Fields are escaped by `RecordCodec`: backslash as `\\`, pipe as `\|`, newline as `\n`, carriage return as `\r`, and tab as `\t`. Empty fields are preserved.

| File | Header type | Field order (after header) | Example record |
|---|---|---|---|
| `users.txt` | `USERS` | `userId\|type\|displayName\|profileId\|supporterAuthorized` | `U001\|COMMUNICATOR\|Mei (demo)\|P001\|false` |
| `profiles.txt` | `PROFILES` | `profileId\|ownerUserId\|displayName\|languageStyle\|preferredTone\|aiSharingEnabled` | `P001\|U001\|Mei (demo)\|Manglish, short sentences\|casual\|false` |
| `partners.txt` | `PARTNERS` | `partnerId\|profileId\|contextCode\|label\|preferredTone` | `CP001\|P001\|FAMILY\|Ah Ma\|warm` |
| `phrases.txt` | `PHRASES` | `phraseId\|profileId\|partnerId\|contextCode\|keywords\|confirmedText\|allowAIReuse\|createdAt` | `PH001\|P001\|CP001\|FAMILY\|kopi tomorrow\|Tomorrow kopi with Ah Ma lah.\|true\|1796007911510` |
| `feedback.txt` | `FEEDBACK` | `feedbackId\|profileId\|partnerId\|contextCode\|keywords\|candidateText\|decisionCode\|reasonCode\|confirmedText\|allowAIReuse\|createdAt` | *(the current sample contains only the header)* |
| `browser.txt` | `BROWSER` | Exactly 10 fields per row; see browser record types below | `STATS\|P001\|P001\|19\|0\|19\|9\|7\|0\|0` |
| `ai_log.txt` | `AI_LOG` | `createdAt\|requestId\|profileId\|partnerId\|contextCode\|displayedReply` | Created when eligible AI replies are logged; no sample record is included here. |

For `users.txt`, `type` is `COMMUNICATOR` or `SUPPORTER`, matching `User.getTypeCode()`. `supporterAuthorized` is meaningful for supporters. The IDs in records refer to related records; they are stored as strings.

`createdAt` in `phrases.txt` and `feedback.txt` is Unix epoch time in milliseconds. `allowAIReuse` is a separate consent flag for using that saved phrase or feedback as an AI example.

## Browser records

Every `browser.txt` row has ten fields. Its first three fields are `type`, `profileId`, and `recordId`; the remaining fields depend on the type and are blank when unused. The application currently uses these types:

- `ACCOUNT`: email, password digest, voice preference, UI language, theme, and font size.
- `PARTNER`: relationship, call phrase, and phone information associated with a browser partner.
- `NEED`: quick-need topic and label.
- `CALL`: selected call-target partner ID.
- `WORD`: personal dictionary term and meaning.
- `STATS`: profile-level usage counters.
- `STATR`: profile-level reason counters.
- `REASON`: optional local explanation associated with feedback.

The browser store is limited to 620 records. Quick needs are limited to 20 per profile. Password digests are stored; passwords themselves are not stored in these records.

## Write behavior

`FileManager` writes an individual data file to a temporary file and then replaces that target after the write completes. This is a per-file replacement process, not a transaction across the full data set. `saveAll()` writes the five main data files in sequence, so an error during that sequence can leave some files updated and others unchanged. The implementation does not guarantee that a crash can never affect existing data.
