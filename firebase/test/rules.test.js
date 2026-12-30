import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { after, before, beforeEach, test } from 'node:test'
import { assertFails, assertSucceeds, initializeTestEnvironment } from '@firebase/rules-unit-testing'
import { get, onValue, ref, serverTimestamp, set, update } from 'firebase/database'

const CODE = 'K7M4QX'
const PROOF = 'a'.repeat(64)
const WRONG_PROOF = 'b'.repeat(64)
const LOGIN = 's00'
const LOGOUT = 's01'
const DAY = 24 * 60 * 60 * 1000

let env
let host
let maya
let stranger

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-plandeck',
    database: { rules: readFileSync(new URL('../database.rules.json', import.meta.url), 'utf8') }
  })
})

after(() => env.cleanup())

beforeEach(async () => {
  await env.clearDatabase()
  host = env.authenticatedContext('host').database()
  maya = env.authenticatedContext('maya').database()
  stranger = env.authenticatedContext('stranger').database()
})

// The same writes as in FirebaseRoomRepository.

const write = (db, values) => update(ref(db), values)

const participant = (name) => ({ name, online: true, joinedAt: serverTimestamp() })

const room = (uid, changes = {}) => ({
  title: 'Release 1.2',
  hostId: uid,
  createdAt: serverTimestamp(),
  participants: { [uid]: participant('Ada') },
  stories: { [LOGIN]: { title: 'Login' }, [LOGOUT]: { title: 'Logout' } },
  round: { storyId: LOGIN, phase: 'voting' },
  ...changes
})

const create = (db = host, uid = 'host', { code = CODE, proof = PROOF, ...changes } = {}) =>
  write(db, {
    [`secrets/${code}`]: proof,
    [`members/${code}/${uid}`]: proof,
    [`rooms/${code}`]: room(uid, changes)
  })

const join = (db, uid, { proof = PROOF, name = 'Maya' } = {}) =>
  write(db, {
    [`members/${CODE}/${uid}`]: proof,
    [`rooms/${CODE}/participants/${uid}`]: participant(name)
  })

const vote = (db, uid, card = '5', story = LOGIN) =>
  write(db, { [`votes/${CODE}/${story}/${uid}`]: card, [`rooms/${CODE}/voted/${uid}`]: true })

const reveal = (db) =>
  write(db, { [`rooms/${CODE}/round/phase`]: 'revealed', [`rooms/${CODE}/round/deadline`]: null })

const nextRound = (story) => ({
  [`rooms/${CODE}/round`]: { storyId: story, phase: 'voting' },
  [`rooms/${CODE}/voted`]: null,
  [`votes/${CODE}`]: null
})

const leave = (db, uid) =>
  write(db, {
    [`rooms/${CODE}/participants/${uid}`]: null,
    [`rooms/${CODE}/voted/${uid}`]: null,
    [`members/${CODE}/${uid}`]: null
  })

const close = (db) =>
  write(db, { [`rooms/${CODE}`]: null, [`votes/${CODE}`]: null, [`members/${CODE}`]: null, [`secrets/${CODE}`]: null })

const read = (db, path) => get(ref(db, path))

const createWithMaya = async () => {
  await create()
  await join(maya, 'maya')
}

test('a whole session is allowed', async () => {
  await assertSucceeds(create())
  await assertSucceeds(join(maya, 'maya'))
  await assertSucceeds(write(host, { [`rooms/${CODE}/round/deadline`]: Date.now() + 30_000 }))
  await assertSucceeds(vote(maya, 'maya', 'question'))
  await assertSucceeds(vote(maya, 'maya', '8'))
  await assertSucceeds(vote(host, 'host', '5'))
  await assertSucceeds(reveal(host))
  const votes = await assertSucceeds(read(maya, `votes/${CODE}/${LOGIN}`))
  assert.deepEqual(votes.val(), { host: '5', maya: '8' })

  await assertSucceeds(
    write(host, { [`rooms/${CODE}/stories/${LOGIN}/estimate`]: '8', ...nextRound(LOGOUT) })
  )
  await assertSucceeds(write(host, { [`rooms/${CODE}/stories/s02`]: { title: 'Audit log' } }))
  await assertSucceeds(vote(maya, 'maya', '3', LOGOUT))
  await assertSucceeds(close(host))
  await env.withSecurityRulesDisabled(async (admin) => {
    assert.equal((await get(ref(admin.database()))).val(), null)
  })
})

test('nobody can use the database without signing in', async () => {
  const anonymous = env.unauthenticatedContext().database()
  await assertFails(create(anonymous, 'host'))
  await create()
  await assertFails(read(anonymous, `rooms/${CODE}`))
  await assertFails(join(anonymous, 'maya'))
})

test('rooms, codes and passcodes cannot be listed', async () => {
  await createWithMaya()
  for (const path of ['/', 'rooms', 'secrets', 'members', 'votes', `secrets/${CODE}`, `members/${CODE}`]) {
    await assertFails(read(maya, path))
    await assertFails(read(host, path))
  }
})

test('joining needs the right passcode', async () => {
  await create()
  await assertFails(join(stranger, 'stranger', { proof: WRONG_PROOF }))
  await assertFails(write(stranger, { [`rooms/${CODE}/participants/stranger`]: participant('Eve') }))
  await assertFails(read(stranger, `rooms/${CODE}`))
  await assertSucceeds(join(maya, 'maya'))
  await assertSucceeds(read(maya, `rooms/${CODE}`))
})

test('a room that does not exist cannot be joined', async () => {
  await assertFails(join(maya, 'maya'))
})

test('nobody can join in the name of someone else', async () => {
  await create()
  await assertFails(join(stranger, 'maya'))
})

test('nobody can change the membership of someone else', async () => {
  await createWithMaya()
  await join(stranger, 'stranger')
  await assertFails(set(ref(stranger, `members/${CODE}/maya`), null))
  await assertFails(set(ref(stranger, `members/${CODE}/kerem`), PROOF))
  await assertFails(set(ref(stranger, `members/${CODE}`), null))
  await assertFails(set(ref(host, `members/${CODE}`), { kerem: PROOF }))
})

test('an existing room cannot be replaced', async () => {
  await create()
  await assertFails(create(stranger, 'stranger'))
  await assertFails(set(ref(stranger, `secrets/${CODE}`), WRONG_PROOF))
  await assertFails(set(ref(host, `secrets/${CODE}`), WRONG_PROOF))
  await assertFails(close(stranger))
})

test('votes stay hidden until the reveal', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await assertFails(read(host, `votes/${CODE}/${LOGIN}`))
  await assertFails(read(host, `votes/${CODE}/${LOGIN}/maya`))
  await assertSucceeds(read(maya, `votes/${CODE}/${LOGIN}/maya`))

  await reveal(host)
  await assertSucceeds(read(host, `votes/${CODE}/${LOGIN}`))
  await assertFails(read(stranger, `votes/${CODE}/${LOGIN}`))
})

test('votes cannot be changed after the reveal or for another story', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await assertFails(vote(maya, 'maya', '5', LOGOUT))
  await reveal(host)
  await assertFails(vote(maya, 'maya', '13'))
})

test('nobody can vote for someone else or without joining', async () => {
  await createWithMaya()
  await assertFails(vote(maya, 'host'))
  await assertFails(vote(host, 'maya'))
  await assertFails(vote(stranger, 'stranger'))
})

test('nobody can clear votes except the host', async () => {
  await createWithMaya()
  await join(stranger, 'stranger')
  await vote(maya, 'maya')
  await assertFails(set(ref(stranger, `votes/${CODE}`), null))
  await assertFails(set(ref(stranger, `votes/${CODE}/${LOGIN}/maya`), null))
  await assertFails(set(ref(stranger, `votes/${CODE}/${LOGIN}/maya`), '1'))
  await assertFails(set(ref(stranger, `rooms/${CODE}/voted`), null))
  await assertFails(set(ref(stranger, `rooms/${CODE}/voted/maya`), null))
  await assertFails(set(ref(host, `votes/${CODE}`), { [LOGIN]: { maya: '1' } }))
  await assertFails(set(ref(host, `rooms/${CODE}/voted`), { host: true }))
  await assertSucceeds(write(host, nextRound(LOGIN)))
})

test('a former member cannot change the vote or take over', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  // A modified app could leave its "has voted" marker behind.
  await write(maya, { [`rooms/${CODE}/participants/maya`]: null, [`members/${CODE}/maya`]: null })
  await assertFails(set(ref(maya, `votes/${CODE}/${LOGIN}/maya`), '8'))
  await set(ref(host, `rooms/${CODE}/participants/host/online`), false)
  await assertFails(set(ref(maya, `rooms/${CODE}/hostId`), 'maya'))
})

test('only the revealed story can be read', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await reveal(host)
  await assertFails(read(maya, `votes/${CODE}/${LOGOUT}`))
  await assertFails(read(maya, `votes/${CODE}`))
})

test('the vote and its marker belong together', async () => {
  await createWithMaya()
  await assertFails(set(ref(maya, `rooms/${CODE}/voted/maya`), true))
  await assertFails(set(ref(maya, `votes/${CODE}/${LOGIN}/maya`), '5'))
  await vote(maya, 'maya')
  await assertFails(set(ref(maya, `votes/${CODE}/${LOGIN}/maya`), null))
  await assertFails(set(ref(maya, `rooms/${CODE}/voted/maya`), 'x'.repeat(1000)))
})

test('only the host runs the session', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await assertFails(reveal(maya))
  await assertFails(write(maya, { [`rooms/${CODE}/round/deadline`]: Date.now() + 30_000 }))
  await assertFails(write(maya, nextRound(LOGOUT)))
  await assertFails(write(maya, { [`rooms/${CODE}/stories/${LOGIN}/estimate`]: '1' }))
  await assertFails(write(maya, { [`rooms/${CODE}/stories/${LOGIN}`]: null }))
  await assertFails(write(maya, { [`rooms/${CODE}/title`]: 'Mine' }))
  await assertFails(write(maya, { [`rooms/${CODE}/participants/host/online`]: false }))
  await assertFails(write(maya, { [`rooms/${CODE}/participants/host`]: null }))
  await assertFails(close(maya))
})

test('a participant can take over only while the host is away', async () => {
  await createWithMaya()
  await join(env.authenticatedContext('kerem').database(), 'kerem')
  const takeOver = () => set(ref(maya, `rooms/${CODE}/hostId`), 'maya')
  await assertFails(takeOver())

  await assertSucceeds(set(ref(host, `rooms/${CODE}/participants/host/online`), false))
  await assertFails(set(ref(stranger, `rooms/${CODE}/hostId`), 'stranger'))
  await assertFails(set(ref(maya, `rooms/${CODE}/hostId`), 'kerem'))
  await assertSucceeds(takeOver())
  await assertSucceeds(write(maya, { [`rooms/${CODE}/round/deadline`]: Date.now() + 30_000 }))
  await assertFails(reveal(host))
})

test('leaving ends the access', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await assertSucceeds(leave(maya, 'maya'))
  await assertFails(read(maya, `rooms/${CODE}`))
  await assertFails(set(ref(maya, `rooms/${CODE}/participants/maya/online`), true))
})

test('nobody can listen without being shown to the others', async () => {
  await create()
  await assertFails(set(ref(stranger, `members/${CODE}/stranger`), PROOF))
  await join(maya, 'maya')
  await assertFails(set(ref(maya, `rooms/${CODE}/participants/maya`), null))
  await assertFails(set(ref(maya, `members/${CODE}/maya`), null))
})

test('a membership cannot be prepared for a later room', async () => {
  await create(stranger, 'stranger')
  await assertSucceeds(write(stranger, { [`rooms/${CODE}`]: null, [`secrets/${CODE}`]: null }))
  await assertFails(create())

  // Another code still works, which is what the app tries next.
  await assertSucceeds(create(host, 'host', { code: 'ABC234' }))
  await assertFails(read(stranger, 'rooms/ABC234'))
})

test('the host cannot look at the votes and reopen the round', async () => {
  await createWithMaya()
  await vote(maya, 'maya')
  await reveal(host)
  const round = `rooms/${CODE}/round`
  await assertFails(write(host, { [`${round}/phase`]: 'voting' }))
  await assertFails(write(host, { [round]: { storyId: LOGIN, phase: 'voting' } }))
  await assertFails(write(host, { [round]: { storyId: LOGOUT, phase: 'voting' } }))
  await assertFails(write(host, { [`${round}/phase`]: null }))
  await assertFails(write(host, { [round]: null }))
  await assertSucceeds(write(host, nextRound(LOGIN)))
})

/** Records what a listener receives. The last entry is "cancelled" once the server has ended it. */
const listen = (db, path) => {
  const events = []
  const cancelled = new Promise((resolve) => {
    onValue(
      ref(db, path),
      (snapshot) => events.push(snapshot.val()),
      () => {
        events.push('cancelled')
        resolve()
      }
    )
  })
  return { events, cancelled }
}

test('listeners of a room end when it is closed', { timeout: 10_000 }, async () => {
  await createWithMaya()
  const { events, cancelled } = listen(maya, `rooms/${CODE}`)
  await read(maya, `rooms/${CODE}`)
  await close(host)
  await cancelled
  assert.equal(events[0].title, 'Release 1.2')
  assert.equal(events.at(-1), 'cancelled')
})

test('listeners opened after the reveal do not see the next vote', { timeout: 10_000 }, async () => {
  await createWithMaya()
  await vote(maya, 'maya', '5')
  await reveal(host)
  const { events, cancelled } = listen(host, `votes/${CODE}/${LOGIN}`)
  await read(host, `votes/${CODE}/${LOGIN}`)
  await write(maya, { [`rooms/${CODE}/participants/maya/online`]: true })
  await write(host, nextRound(LOGIN))
  await vote(maya, 'maya', '13')
  await cancelled
  await read(host, `rooms/${CODE}`)
  assert.deepEqual(events[0], { maya: '5' })
  assert.ok(!JSON.stringify(events).includes('13'), JSON.stringify(events))
})

test('a room can be read for one day', async () => {
  await createWithMaya()
  const age = (millis) =>
    env.withSecurityRulesDisabled((admin) =>
      set(ref(admin.database(), `rooms/${CODE}/createdAt`), Date.now() - millis)
    )
  await age(DAY - 60_000)
  await assertSucceeds(read(maya, `rooms/${CODE}`))
  await age(DAY + 60_000)
  await assertFails(read(maya, `rooms/${CODE}`))
})

test('malformed rooms are refused', async () => {
  const cases = {
    'easy to guess code': { code: 'ABC' },
    'code with confusing characters': { code: 'K7M4QO' },
    'plain passcode instead of a proof': { proof: 'falcon' },
    'no title': { title: null },
    'empty title': { title: '' },
    'long title': { title: 'x'.repeat(61) },
    'title that is not text': { title: 24 },
    'someone else as host': { hostId: 'maya' },
    'host who does not take part': { participants: { maya: participant('Maya') } },
    'nobody taking part': { participants: null },
    'no stories': { stories: null },
    'no round': { round: null },
    'round for an unknown story': { round: { storyId: 'unknown', phase: 'voting' } },
    'round without a phase': { round: { storyId: LOGIN } },
    'unknown phase': { round: { storyId: LOGIN, phase: 'done' } },
    'unknown field in the round': { round: { storyId: LOGIN, phase: 'voting', extra: true } },
    'no creation time': { createdAt: null },
    'creation time in the future': { createdAt: Date.now() + DAY },
    'unknown field': { extra: true }
  }
  for (const [name, changes] of Object.entries(cases)) {
    await assert.doesNotReject(assertFails(create(host, 'host', changes)), name)
  }
})

test('malformed participants are refused', async () => {
  await createWithMaya()
  const cases = {
    'no name': { name: null },
    'empty name': { name: '' },
    'long name': { name: 'x'.repeat(25) },
    'name that is not text': { name: 7 },
    'unclear presence': { online: 'yes' },
    'no presence': { online: null },
    'made up joining time': { joinedAt: 1 },
    'unknown field': { isAdmin: true }
  }
  for (const [name, changes] of Object.entries(cases)) {
    const values = { ...participant('Maya'), ...changes }
    await assert.doesNotReject(assertFails(set(ref(maya, `rooms/${CODE}/participants/maya`), values)), name)
  }
})

test('malformed stories and rounds are refused', async () => {
  await createWithMaya()
  const path = `rooms/${CODE}`
  const newStory = 's02'
  const cases = {
    'long story': { [`${path}/stories/${newStory}`]: { title: 'x'.repeat(121) } },
    'empty story': { [`${path}/stories/${newStory}`]: { title: '' } },
    'story that is not text': { [`${path}/stories/${newStory}`]: { title: 7 } },
    'story without a title': { [`${path}/stories/${newStory}`]: { estimate: '5' } },
    'story with an unknown field': { [`${path}/stories/${newStory}`]: { title: 'Login', extra: true } },
    'story with an unexpected id': { [`${path}/stories/one`]: { title: 'Login' } },
    'more than 50 stories': { [`${path}/stories/s50`]: { title: 'Login' } },
    'estimate that is not a number card': { [`${path}/stories/${LOGIN}/estimate`]: 'coffee' },
    'late deadline': { [`${path}/round/deadline`]: Date.now() + DAY },
    'deadline that is not a time': { [`${path}/round/deadline`]: 'soon' }
  }
  for (const [name, values] of Object.entries(cases)) {
    await assert.doesNotReject(assertFails(write(host, values)), name)
  }
})

test('unknown cards are refused', async () => {
  await createWithMaya()
  await assertFails(vote(maya, 'maya', '4'))
  await assertFails(vote(maya, 'maya', 5))
})
