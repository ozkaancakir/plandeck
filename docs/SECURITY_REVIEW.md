# Security review

Scope: the source code, the build, the database rules and the workflow. No live Firebase project was contacted.

## Threat model

| Who | Wants | Stopped by |
| --- | --- | --- |
| A stranger with the app | to read or join a room | Room code, passcode, database rules |
| A curious teammate | to see votes before the reveal | Database rules, not only the interface |
| A teammate with a modified app | to control the session or vote for others | Database rules bound to the user id |
| Someone with the phone's backup | story titles, names | Cloud backup is off |
| A contributor or a compromised dependency | to run code in the build | Checksums, pinned actions, read-only token |

The client is never trusted. Everything it could do wrong on purpose has to be refused by the server.

## Protection

**Access.** Users sign in anonymously, which gives each installation an id without collecting an account. A room is
found by a random six-character code (31 characters, about 887 million combinations). Rooms cannot be listed.

**Passcode.** The app derives a proof with PBKDF2-HMAC-SHA256 (120,000 iterations, the room code as salt). The rules
compare it with the stored one. The stored proof cannot be read by anyone, not even by the host.

**Votes.** Before the reveal each user can read only their own vote. Others only see *that* someone voted. After the
reveal members can read the votes, but nobody can change them. The host cannot reopen a round without deleting its
votes.

**Roles.** Only the host can change stories, rounds and results or close the room. Another member can become host only
while the current host is offline.

**Presence.** Whoever can read a room is listed as a participant, so nobody can listen unnoticed.

**Data.** Names, titles, estimates, cards and times are validated in type and length. Unknown fields are refused, and a
room has at most 50 stories. Rooms can be read for 24 hours. Closing a room deletes it with its votes, members and proof.

**App.** HTTPS only. Debug builds may also use HTTP, but only to reach the Firebase emulators on the same computer. One
exported activity, the launcher. Two exported activities of Firebase Auth are removed. Nothing about rooms or people is
logged.

**Build.** The Gradle wrapper and its distribution are pinned by checksum. Actions are pinned by commit, the workflow
token is read-only, and no job needs a secret.

## Verification

| Check | Result |
| --- | --- |
| Rule tests in the Firebase emulator | 28 of 28 passed |
| Mutation check of the rules: each condition removed once, 96 variants | 82 detected. In the other 14, another condition already refuses the same input |
| Integration test: two users, real SDK, real rules, local emulators | 10 of 10 passed |
| gitleaks 8.30.1 on the whole history and all files, without exceptions | No finding |
| actionlint 1.7.12 and zizmor 1.34.0 (pedantic) on the workflow | No finding |
| `npm audit` for the emulator tools | 7 moderate, 5 high, see below |

The `npm audit` findings are in tools that only run on a developer's machine and in CI: the gRPC client of Firestore,
which is not used here, and file globbing inside `firebase-tools`. Nothing from npm becomes part of the app. No fixed
versions of the parent packages were available at the time of the review.

## Costs

This repository is not connected to any Firebase project, so nobody can cause costs by cloning, building or testing it.
The tests use a project id that starts with `demo-`, which the emulators never send to a real project. Whoever runs their
own project can stay on the free Spark plan. It has no payment method, so a product that reaches its monthly limit is
[switched off until the next month](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans) instead of
creating a bill. The app uses only the Realtime Database and anonymous sign-in.

## Accepted risks

- **Passcode guessing is not rate limited.** Database rules cannot count attempts. Each guess needs the room code and a
  request to the server. Teams with confidential titles should use a long passcode. Firebase App Check would make
  automated attempts harder and can be added without changing the data model.
- **A member can keep the join proof and share the room.** This is the same as sharing the passcode.
- **Room codes can be blocked.** Someone could leave an empty membership behind for a code. The rules then refuse a new
  room with this code, and the app tries another one.
- **The number of participants is not limited by the rules**, because rules cannot count children.
- **Abandoned rooms can stay in the database**, although nobody can read them after 24 hours. The host's app deletes them
  the next time it starts. If it is never opened again, they have to be deleted in the Firebase console. Doing this on
  the server needs Cloud Functions, which require a paid plan.
- **The operator of the Firebase project can read everything** in the database, including votes. Data is encrypted in
  transit and at rest, but not end to end.
- **History on the phone is not encrypted by the app.** It relies on the storage encryption and sandbox of Android.
