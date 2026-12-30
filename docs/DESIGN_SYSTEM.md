# Design system

## Idea

A team sits around a **table**, everybody puts a card down, and the cards turn over together. The app shows exactly that.
The room screen is the table, with a place for every teammate. The middle of the table always says what matters now:

| Moment | Middle of the table |
| --- | --- |
| The host is alone | Room code and invitation |
| Voting | How many have voted, and the countdown if it is running |
| Cards are open | The number with the most votes |

The table is dark blue in both themes, and so are the start screen and the summary, where a session begins and ends. The
backs of the cards are yellow, so a glance shows who has voted.

The second idea: an estimate is a size, so **colour means size**. The deck runs from light yellow for 0 to dark violet
for 144. The same number has the same colour on a card, in the result, in the story list and in the summary.

The scene of use is a phone in the hand during a meeting: glance, tap, look up again. That leads to large targets, few
words, and the deck at the bottom where the thumb is.

**Icon:** a hand of three cards, and the one in front has a check mark. The same mark is on the back of the cards. On
Android 13 and newer there is a one-colour version for themed icons.

**Start screen:** a team at a table, seen from above. The cards turn once when the screen opens for the first time. The
picture is drawn in code from the colours of the deck.

## Colour

Defined in [`Color.kt`](../app/src/main/kotlin/com/ozkancakir/plandeck/ui/theme/Color.kt) and
[`CardColors.kt`](../app/src/main/kotlin/com/ozkancakir/plandeck/ui/theme/CardColors.kt).

| Role | Light | Dark | Use |
| --- | --- | --- | --- |
| Primary | `#2F3FB0` | `#B8C1FF` | The one main action, points, finished stories |
| Tertiary (yellow) | `#FFE5A3` | `#523B00` | "Talk about this": hints, `?` `∞` `☕` |
| Error | `#B3261E` | `#F2B8B5` | Invalid input and failed requests only |
| Surface | `#F7F8FD` | `#0F1122` | Background |

| Table | Colour | Use |
| --- | --- | --- |
| Felt | `#1D2257` | Start screen, launcher icon |
| Top, rim | `#2B3279`, `#454DA0` | Room, summary |
| Accent | `#FFC83D` | Backs of the cards, countdown, invitation, own name, current story |

| Card | 0 | 1 | 2 | 3 | 5 | 8 | 13 | 21 | 34 | 55 | 89 | 144 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Colour | `FFF3B0` | `FBE36A` | `D5DF5C` | `A2D568` | `62C382` | `2FB09B` | `2499B4` | `2476B2` | `305DB6` | `3B48AC` | `3A3493` | `2E2270` |

Card and table colours are identical in both themes. The lightness of the cards falls with every step, so the order also
works without colour vision. Colour never carries information alone: the number is always there. Dynamic colour from the
wallpaper is not used, because it would remove the meaning.

## Type

| Style | Font | Use |
| --- | --- | --- |
| Display | Archivo Bold, tabular figures | Numbers on cards, room code |
| Headline, title, buttons | Archivo SemiBold | Stories, results, sections, actions |
| Body, small labels | System font | Everything else |

Archivo is included as a subset of two weights (SIL Open Font License, see
[`third_party/archivo`](../third_party/archivo)). Numbers shrink instead of being cut off when the font size is large.

## Shape, space, motion

- Corners: 8 dp for cards on the table, 12 dp for cards in the deck, fields and notices, 20 dp for groups in a list,
  28 dp for the table. Buttons are pills.
- Space: 4, 8, 16, 24, 32 dp. Text and forms are at most 600 dp wide.
- Motion: the one choreographed moment is the reveal. The cards turn one after the other, and the result appears after
  the last one. The chosen card lifts by 8 dp. Everything follows the system setting for removed animations.

## Components

| Component | Rules |
| --- | --- |
| `Table` | One row for up to four people, otherwise one half above and one below the middle |
| `Seat` | Dashed place with initials: thinking. Card back: voted. Card face: revealed. Faded: offline. Star: host |
| `CardFace`, `CardBack` | The only places that draw a card. Size comes from the caller |
| `CardGrid` | Single choice, 5 columns for the deck and 6 for the estimate |
| `StoryHeader` | Current story, and one segment per story for the progress |
| `Notice` | Yellow for hints, red for failures. Always with an icon and a sentence that says what to do |
| `BottomActions` | One filled button for the next step, at most one outlined button beside it |
| `SubmitButton` | Shows progress and ignores further taps while a request is running |

## Layout

- Below 600 dp: one column. While voting, the deck sits at the bottom. The result follows directly after the table.
- From 600 dp, including phones in landscape: two columns, story and table on the left, cards or result on the right.
- Content draws behind the system bars and stays clear of the keyboard and cutouts.

## Accessibility

- Contrast is at least 4.5:1 for text and 3:1 for outlines in both themes. `ContrastTest` checks every pair, including
  the table.
- Touch targets are at least 48 dp on screens from 360 dp width on.
- Cards are announced as "5 points" or "Infinity, too big to estimate", seats as "Maya: has voted", bars as
  "8 points: 2 votes". The room code is read letter by letter. The result is announced when it appears.
- Layouts are rendered at 200 % font size as part of the tests.

## Words

Short sentences, no exclamation marks, no blame. Buttons say what happens ("Save and next"). Errors say what to do next.
The app contains no example names, titles or stories: everything on the screen comes from the people in the room.
English and Turkish are equal: lint fails the build if a text is missing in one of them.
