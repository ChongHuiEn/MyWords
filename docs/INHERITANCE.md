# 2.3 Inheritance and Polymorphism

Our project uses one inheritance hierarchy, rooted in the abstract class `User` (`src/mywords/model/User.java`).

## The hierarchy

```
User (abstract)
├── Communicator
└── Supporter
```

`User` holds the fields and behaviour shared by every account in the system: `userId`, `displayName`, and the linked `profileId`, plus their getters. It also declares two **abstract methods**, which every subclass is forced to implement:

- `getTypeCode()` — returns the code written into `users.txt` when the account is saved
- `canEditProfile()` — decides whether this user is allowed to edit a communication profile

## How each subclass behaves differently (polymorphism)

| Method | `Communicator` | `Supporter` |
|---|---|---|
| `getTypeCode()` | returns `"COMMUNICATOR"` | returns `"SUPPORTER"` |
| `canEditProfile()` | always returns `true` — a communicator can always edit their own profile | returns the `supporterAuthorized` flag — only `true` if the communicator has granted permission |

This is runtime polymorphism: when the app handles a `User` reference, the version of `canEditProfile()` that runs depends on the real object behind it. A concrete example is `AppController.canEdit(User actingUser, String profileId)`: it first checks that the requested profile matches the user's profile, then calls `actingUser.canEditProfile()`. Although `actingUser` is typed as `User`, Java dispatches to the override on the actual `Communicator` or `Supporter` object. This same-profile check is important: `Communicator.canEditProfile()` returns `true`, while the controller still prevents that communicator from editing a different profile. `FileManager` calls `getTypeCode()` when saving users, and `ConsoleMenu` also uses it when displaying users.

Both subclasses call `super(...)` in their constructors to let `User` initialise the shared fields, and both overrides are annotated with `@Override`. `Supporter` additionally owns the `supporterAuthorized` flag (with getter and setter), which only exists at its level of the hierarchy. `AppController` uses that flag through `canEditProfile()` for profile edits; separate controller checks restrict adding supporters and changing their authorization to the Communicator. The hierarchy itself does not establish browsing permissions, so avoid claiming that an unauthorized supporter can browse unless the UI flow demonstrates it.
