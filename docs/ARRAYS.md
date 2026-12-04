# 3.1 Use of Arrays (No Collections)

MyWords keeps its main persistent domain records in **plain Java arrays with integer counters** in `FileManager` (`src/mywords/storage/FileManager.java`). This supports the project requirement to use arrays for object storage. The browser also keeps a bounded in-memory session array in `BrowserApp`; not every array in the program is a persistent data store. The application source uses arrays rather than Java Collections Framework classes such as `ArrayList` or `HashMap` for these records.

```java
public static final int MAX_USERS = 100;
public static final int MAX_PROFILES = 20;
public static final int MAX_PARTNERS = 200;
public static final int MAX_PHRASES = 1000;
public static final int MAX_FEEDBACK = 2000;

private User[] users = new User[MAX_USERS];
private int userCount = 0;
private CommunicationProfile[] profiles = new CommunicationProfile[MAX_PROFILES];
private int profileCount = 0;
private ConversationPartner[] partners = new ConversationPartner[MAX_PARTNERS];
private int partnerCount = 0;
private Phrase[] phrases = new Phrase[MAX_PHRASES];
private int phraseCount = 0;
private Feedback[] feedbacks = new Feedback[MAX_FEEDBACK];
private int feedbackCount = 0;
```

For each `FileManager` record array, the used records occupy indexes `[0, count)`. A new record is added at the count index and the counter is increased. An update with an existing ID replaces that record without increasing the count. If the relevant array is full, the save method throws `StorageFullException`.

**Adding or updating a user** (`FileManager.saveUser`, excerpt):

```java
        int index = findUserIndex(user.getUserId());
        if (index != -1)
        {
            users[index] = user;
        }
        else
        {
            if (userCount >= MAX_USERS)
            {
                throw new StorageFullException("User storage is full (" + MAX_USERS + ").");
            }
            users[userCount] = user;
            userCount++;
        }
```

## Removing an element

Deletion methods validate the requested record before removing it. For a partner, `FileManager.deletePartner(profileId, partnerId)` first confirms the partner belongs to the supplied profile, removes its phrases and feedback, and then shifts the remaining partner records left. The following excerpt is the actual phrase-array shift helper; the feedback helper follows the same pattern.

```java
    private void removePhraseAt(int index)
    {
        for (int i = index; i < phraseCount - 1; i++)
        {
            phrases[i] = phrases[i + 1];
        }
        phrases[phraseCount - 1] = null;
        phraseCount--;
    }
```

## Loading, saving, and synchronization

- `FileManager.loadAll()` reads the five core files (`users.txt`, `profiles.txt`, `partners.txt`, `phrases.txt`, and `feedback.txt`) into new arrays, temporarily installs those arrays to run cross-record validation, and restores the previous arrays if validation fails. Each input buffer is bounded by its configured record maximum, rather than sized from the file length. Browser records in `browser.txt` use separate load/save methods; `ai_log.txt` is appended to rather than loaded into the model arrays.
- `FileManager` uses backups of its arrays and counters to restore the in-memory state if a `commit()` file write fails. This does not make `saveAll()` an all-files transaction: it writes the five core files in sequence, so a failure can occur after some files were already replaced.
- Public `FileManager` operations are synchronized, which serializes access through that object. Array getters return copies of the arrays so callers cannot change the array slots directly.

The project source uses `java.util.Arrays` for array operations; that utility is not a Collections Framework object-storage class. The program's persistent user, profile, partner, phrase, and feedback records use arrays and counters.

