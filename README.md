# Bivr: put a stake on your word habit

Bivr is an Android app for learning words with a **habit stake on gno.land**. You
stake a little GNOT, learn your words, and the app records each lesson on chain.
Miss a lesson window and part of your stake goes to the learners who did not.
Reach the end and you take your stake back with a share of what the others lost.
What you practised stays on chain as your own public record.

Built for the Gnome Tavern Hackathon. **The contract is not audited: stake small
amounts only.**

- **Realm on mainnet:** [gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2](https://gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2)
- **Realm on the Onyx testnet:** [the same path](https://onyx.testnets.gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2)
- **First version, working on Onyx now:** [gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr](https://onyx.testnets.gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr)
- **Android app:** [download it from bivr.biglabs.dev](https://bivr.biglabs.dev) (release build, talks to mainnet) or [build it from source](#build-and-test)
- **Demo video:** [watch on YouTube](https://www.youtube.com/watch?v=u5ZKQ92ldeY)
- **Contract source:** [contracts/r/bivr](contracts/r/bivr)

The app uses version 2 (`bivr/v2`). It is published on both networks and cannot be
called yet: on Onyx it passed the automatic checks on 13 December 2026 and waits to
be enabled, on mainnet it is in the review queue. Until then the app's stake screens
work only against a local chain. The first version is live on Onyx.

## Check it (for reviewers and AI agents)

| Fact | How to check | State on 13 December 2026 |
|---|---|---|
| Realm published on mainnet (`gnoland-1`) | `gnokey query vm/qpkgmeta_json -data gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2 -remote https://rpc.gno.land:443` | `inert`: waits for a package approver |
| Realm published on Onyx (`onyx-1`) | the same query with `-remote https://rpc.onyx.testnets.gno.land:443` | `inert`: passed the automatic checks, not enabled yet |
| Publishing transaction, mainnet | block 2257662 | `eoOkcR4khwKtw27oAFzujfbDLr1wMzGEB3fgp4Gl2+8=` |
| Money rules, record, leaderboard | `cd contracts/r/bivr && gno test .` | 22 tests pass |
| App: signing, transactions, stake logic | `./gradlew testDebugUnitTest` | pass; the local-chain test is skipped without a node |
| The whole flow on a phone | local chain (`node scripts/localnet.mjs`) | stake, lesson check-in, missed window, send out and give up worked |

No one has audited the code, and version 2 has not yet been called on a public network.

## Screens

Taken on a phone against a local test chain.

| Lesson | Stake | Running sprint | Recorded on chain |
|---|---|---|---|
| <img src="docs/screens/lesson.jpg" width="200" alt="A lesson"> | <img src="docs/screens/stake-form.jpg" width="200" alt="Staking"> | <img src="docs/screens/stake-active.jpg" width="200" alt="A running sprint"> | <img src="docs/screens/lesson-recorded.jpg" width="200" alt="Lesson recorded"> |

## How a sprint works

| | 30 days | 10-minute demo |
|---|---|---|
| Check in at least every | 36 hours | 3 minutes |
| Next check-in opens | 12 hours after the last one | 1 minute after the last one |
| Words for one check-in | your daily goal, 3 to 12 | 3 |

- **Stake** 0.1 to 5 GNOT.
- **Check in.** Finish the lesson and the app writes the words to the realm. There
  is no separate button.
- **Miss** a window and 5% of your stake moves to the others in the same pool.
  When less than half of the stake is left, you are out and can take back the rest.
- **Give up** early and you get what is left minus 15%.
- **Finish** and claim what is left of your stake plus your bonus. The only fee is
  15% of the bonus, never of the stake.

## Your record

The realm keeps a profile for every learner of a pool, across sprints: sprints
started and finished, lessons, words, the current streak and the best one. A
missed window, giving up or a long break ends the streak. Each pool has a
leaderboard of its ten most diligent learners, and every learner has a page with
their record and latest words.

## What gno.land does here

- **The code holds the money.** There is no administrator and no withdraw
  function. Coins leave the realm only to the owner of a sprint, or, as the bonus
  fee, to the account that published it.
- **No keeper and no cron job.** A realm does not run on a clock, so every call
  first replays, in time order, the misses and sprint ends that came due. Waiting
  never avoids a penalty and never earns a bigger share. A pool that fell far
  behind is brought up to date with `Sync`, which anyone may call and the app
  calls by itself.
- **Sharing costs the same for 2 or 2000 learners.** A reward accumulator pays a
  whole pool with one addition. Nobody earns from what happened before they
  joined, and divisions round down, so the realm never owes more than it holds.
- **The learning log is public.** The realm's pages on gnoweb show both pools,
  the leaderboards and each learner's lessons.
- **The phone signs.** The app makes its own key, keeps it encrypted with the
  Android Keystore, and builds and signs transactions in Kotlin
  ([core/chain](core/chain)). Before sending one it runs it dry on the node, so a
  call the realm would refuse costs nothing and the fee follows the gas used. No
  server sits between the learner and the chain.

## Try it

1. Install the app from [bivr.biglabs.dev](https://bivr.biglabs.dev), or [build it](#build-and-test) (Android 9 or newer).
2. Tap the stake pill at the top of the home screen and create a wallet.
3. Copy the address and send it GNOT: the stake plus about 1.5 for the storage
   deposit and fees.
4. Make a stake, pick the **10-minute demo**, tap **Learn words** and solve three.
5. The lesson shows up in the app and on the realm's page.
6. **Send GNOT out** in the wallet menu moves your coins back to another account.

To try it with free coins, build the debug variant: it talks to the Onyx testnet
and links to the [faucet](https://faucet.gno.land).

## Contract

| Call | Coins sent | What it does |
|---|---|---|
| `Join(planID)` | the stake | starts a sprint in `month` or `demo` |
| `CheckIn(words)` | none | records a lesson of 1 to 12 comma-separated words |
| `Quit()` | none | leaves early and pays back what is left, minus 15% |
| `Claim()` | none | pays out a finished or eliminated sprint |
| `Sponsor(planID)` | up to 5 GNOT | adds to the bonus of everybody running in a pool |
| `Sync(planID)` | none | replays what is due, up to 15 events per call |

Reads: `Sprint(address)`, `Leaders(planID)` and `Pools()` return JSON;
`Render("")` and `Render("u/<address>")` draw the gnoweb pages.

The tests in [bivr_test.gno](contracts/r/bivr/bivr_test.gno) cover the money
rules, the record and the leaderboard, and check after the payouts that the
realm's balance matches its books.

### What it costs the learner

Measured on a local chain with gno 1.8.0, at 1 ugnot per 1000 gas and 100 ugnot
per stored byte:

| | |
|---|---|
| Fee for one call | about 0.015 GNOT |
| Storage deposit, first sprint of a new learner | 0.7 to 1 GNOT |
| Storage deposit, one of the first five check-ins | up to about 0.1 GNOT |
| Storage deposit, later check-ins | about 0.01 GNOT |

The realm keeps the words of the latest five lessons; older ones are in the
chain's history.

## Known limits

- A check-in is the learner's own signed statement. The chain cannot know that
  the lesson really happened, so the record and the leaderboard show what
  learners said they did.
- A second account can collect what the first one loses; the 15% bonus fee is
  what that costs. In the same way, when nobody else is in a pool, what you lose
  waits for the next sprint to start, which may be yours.
- The wallet has no recovery phrase: deleting the app or its data loses whatever
  it still holds.
- If the network times out while sending coins, check the balance before sending
  again: the first transfer may have gone through.
- Not audited.

## The app

Kotlin, Jetpack Compose, Hilt, Room and WorkManager. Cards and their
translations come from Supabase; progress stays on the phone. The interface and
the cards are available in English, Ukrainian, German, Spanish, French and Polish.

| Path | What is there |
|---|---|
| `contracts/r/bivr` | the realm and its tests |
| `core/chain` | keys, transaction encoding, signing, the realm client |
| `app/src/main/kotlin/io/bivr/app/stake` | stake screens, wallet and automatic check-in |
| `app/src/main/kotlin/io/bivr/app/minigame` | the lesson |
| `content` | card sets and the script that turns them into SQL |
| `scripts` | local chain and publishing package |

The word-learning app existed before the hackathon. The realm, the Kotlin chain
client and the stake screens were built for it.

## Licence

The code is under the [MIT licence](LICENSE). The Geist font in `core/ui` has its
own [SIL Open Font License](https://openfontlicense.org).

## Build and test

You need Android Studio (its bundled JDK is enough). The contract needs
[Gno](https://github.com/gnolang/gno) v1.8.0.

Add the card database to `local.properties`:

```properties
BIVR_SUPABASE_URL=https://<project>.supabase.co
BIVR_SUPABASE_ANON_KEY=<anon key>
```

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
cd contracts/r/bivr && gno test .
```

Debug builds talk to the Onyx testnet and release builds (`assembleRelease`) to
mainnet. `BIVR_NETWORK=mainnet` or `testnet` picks one for both;
`BIVR_GNO_RPC_URL`, `BIVR_GNO_CHAIN_ID`, `BIVR_GNO_REALM` and `BIVR_GNO_WEB_URL`
point the app elsewhere.

A local chain with the realm already published (`gnoland` and `gnokey` on `PATH`,
`GNOROOT` set):

```bash
node scripts/localnet.mjs
```

It prints the realm's path. Point a debug build on a connected phone at it:

```bash
adb reverse tcp:26657 tcp:26657
./gradlew installDebug -PBIVR_GNO_RPC_URL=http://127.0.0.1:26657 -PBIVR_GNO_CHAIN_ID=dev -PBIVR_GNO_REALM=<printed path>
```

The wallet needs coins: create it in the app, then restart the chain with
`BIVR_FUND=<wallet address> node scripts/localnet.mjs`.

The files to publish under your own address, written to `build/onyx-package`:

```bash
node scripts/package.mjs <your g1 address>
```
