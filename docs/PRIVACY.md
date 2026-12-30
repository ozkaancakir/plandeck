# Privacy

Which data PlanDeck uses, where it is stored and for how long. Whoever operates the app's Firebase project is
responsible for the data in it. If you publish your own build, turn this page into a privacy policy, add your name and a
contact address, and link it in the store entry.

## On the server

| Data | Purpose | Until |
| --- | --- | --- |
| The name you enter, session title, story titles, estimates, votes | Everyone in the room sees the same session | The host ends the session |
| Who is online | The round does not wait for people who have left | The host ends the session |
| Join proof derived from the passcode, not the passcode itself | Only invited people get in | The host ends the session |
| A random user id from Firebase Authentication | Votes and roles belong to one installation | The operator deletes it in Firebase |

- Only people in the room can read it. Votes are hidden from the others until the cards are open.
- If the host does not end the session, nobody can read the room after 24 hours. The host's app deletes it the next time
  it starts.
- The operator can read the database in the Firebase console. The data is encrypted in transit and at rest, but not end
  to end.
- Firebase is a service of Google. Google also processes technical data such as IP addresses, see
  [Privacy and security in Firebase](https://firebase.google.com/support/privacy).

## On your device

Past sessions, the theme, the last name you used and the codes of open rooms. They are not part of cloud backups. A
direct transfer to a new device includes them. You can delete a session in its summary, and everything by removing the
app.

## Not used

No advertising, no analytics, no crash reports, no account, no e-mail address, no location, no contacts. The app asks
for no permissions except network access.
