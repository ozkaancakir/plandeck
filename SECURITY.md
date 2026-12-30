# Security policy

## Reporting a vulnerability

Please report security problems privately and not in a public issue:

1. Open the **Security** tab of this repository.
2. Choose **Report a vulnerability** (GitHub private vulnerability reporting).

If that option is not available, open an issue that only asks for a private contact, without any details.

Helpful details: the commit or version, the steps to reproduce, and what an attacker gains. Use the local Firebase
emulators or your own Firebase project for testing. Please do not test against projects or rooms of other people.

This is a personal project, so there is no guaranteed response time and no bug bounty.

## Supported versions

Only the latest commit on `main` is maintained.

## Scope

In scope: the app, the database rules in `firebase/database.rules.json`, and the workflows of this repository.

The person who runs a Firebase project is responsible for deploying the rules and restricting the API key.
[docs/FIREBASE_SETUP.md](docs/FIREBASE_SETUP.md) describes both. Known limits of the design are listed in
[docs/SECURITY_REVIEW.md](docs/SECURITY_REVIEW.md#accepted-risks).
