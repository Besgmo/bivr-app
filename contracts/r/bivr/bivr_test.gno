package bivr

import (
	"chain"
	"chain/banker"
	"chain/runtime"
	"strings"
	"testing"

	"gno.land/p/nt/avl/v0"
	"gno.land/p/nt/testutils/v0"
	"gno.land/p/nt/uassert/v0"
)

// unit is what the tests count stakes in: 0.1 GNOT.
const unit int64 = 100000

var (
	realmAddr = chain.PackageAddress("gno.land/r/bivr/bivr")
	alice     = testutils.TestAddress("alice")
	bob       = testutils.TestAddress("bob")
	carol     = testutils.TestAddress("carol")
	house     = testutils.TestAddress("house")
)

// reset empties the realm: its state carries over between tests while the test
// bank starts empty each time.
func reset() {
	month = newPlan("month", "30 days", 30*day, day, 12*hour, 36*hour)
	demo = newPlan("demo", "10 minutes", 10*60, 60, 60, 3*60)
	sprints = avl.Tree{}
	treasury = house
}

// who clears attached coins and names a signing account. SetRealm acts on the
// frame that calls it, so every test writes testing.SetRealm(who(...)) itself.
func who(a address) runtime.Realm {
	testing.SetOriginSend(nil)
	return testing.NewUserRealm(a)
}

// paying makes the next call carry coins, put where the bank would put them.
func paying(amount int64) {
	coins := chain.Coins{{Denom: Denom, Amount: amount}}
	testing.SetOriginSend(coins)
	testing.IssueCoins(realmAddr, coins)
}

// wait moves the chain clock: the test chain makes a block every 5 seconds.
func wait(seconds int64) { testing.SkipHeights(seconds / 5) }

func balance(a address) int64 { return banker.NewReadonlyBanker().GetCoin(a, Denom) }

func join(cur realm, a address, planID string, stake int64) {
	testing.SetRealm(who(a))
	paying(stake)
	Join(cross(cur), planID)
	testing.SetOriginSend(nil)
}

func checkIn(cur realm, a address, words string) {
	testing.SetRealm(who(a))
	CheckIn(cross(cur), words)
}

func claim(cur realm, a address) {
	testing.SetRealm(who(a))
	Claim(cross(cur))
}

func quit(cur realm, a address) {
	testing.SetRealm(who(a))
	Quit(cross(cur))
}

func sync(cur realm, planID string) int {
	testing.SetRealm(who(carol))
	return Sync(cross(cur), planID)
}

// assertSolvent checks that the realm holds exactly what the pools say, and at
// least what it owes to every sprint.
func assertSolvent(t *testing.T) {
	owed := month.pending + demo.pending
	sprints.Iterate("", "", func(_ string, v any) bool {
		s := v.(*sprint)
		switch {
		case s.status == StatusActive:
			owed += s.left + s.accrued()
		case !s.claimed:
			owed += s.left + s.bonus
		}
		return false
	})
	uassert.Equal(t, month.held+demo.held, balance(realmAddr), "balance differs from the books")
	uassert.True(t, owed <= month.held+demo.held, "the realm owes more than it holds")
}

func TestJoinHoldsTheStake(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)

	s := get(alice)
	uassert.Equal(t, StatusActive, s.status)
	uassert.Equal(t, 10*unit, s.left)
	uassert.Equal(t, 10*unit, demo.weight)
	uassert.Equal(t, 10*unit, demo.held)
	uassert.Equal(t, int64(0), month.held)
	assertSolvent(t)
}

func TestJoinIsRefused(cur realm, t *testing.T) {
	reset()
	testing.SetRealm(who(alice))
	paying(MinStake - 1)
	uassert.AbortsWithMessage(t, cur, "stake must be between 0.1 and 5 GNOT", func() { Join(cross(cur), "demo") })

	testing.SetRealm(who(alice))
	paying(MaxStake + 1)
	uassert.AbortsWithMessage(t, cur, "stake must be between 0.1 and 5 GNOT", func() { Join(cross(cur), "demo") })

	testing.SetRealm(who(alice))
	paying(unit)
	uassert.AbortsWithMessage(t, cur, "plan must be month or demo", func() { Join(cross(cur), "week") })

	testing.SetRealm(who(alice))
	uassert.AbortsWithMessage(t, cur, "send ugnot, and nothing else, with this call", func() { Join(cross(cur), "demo") })

	join(cur, alice, "demo", unit)
	testing.SetRealm(who(alice))
	paying(unit)
	uassert.AbortsWithMessage(t, cur, "you already have a running sprint", func() { Join(cross(cur), "month") })

	testing.SetRealm(who(alice))
	paying(unit)
	uassert.AbortsWithMessage(t, cur, "this call does not take coins", func() { CheckIn(cross(cur), "meerkat") })
}

func TestCheckIn(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)

	checkIn(cur, alice, " meerkat , stand up, 9-to-5,, кіт ")
	s := get(alice)
	uassert.Equal(t, 1, s.checkIns)
	_, words := logged(s.log[0])
	uassert.Equal(t, "meerkat, stand up, 9-to-5, кіт", words)

	testing.SetRealm(who(alice))
	uassert.AbortsContains(t, cur, "too soon", func() { CheckIn(cross(cur), "owl") })

	wait(60)
	checkIn(cur, alice, "owl")
	uassert.Equal(t, 2, get(alice).checkIns)
}

func TestWordsAreChecked(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	bad := func(msg, words string) {
		testing.SetRealm(who(alice))
		uassert.AbortsWithMessage(t, cur, msg, func() { CheckIn(cross(cur), words) })
	}
	bad("list between 1 and 12 words, separated by commas", " , ")
	bad("list between 1 and 12 words, separated by commas", "a,b,c,d,e,f,g,h,i,j,k,l,m")
	bad("a word is longer than 32 characters", strings.Repeat("a", 33))
	bad("words may hold letters, digits, spaces, hyphens and apostrophes", "[owl](https://x)")
	bad("words may hold letters, digits, spaces, hyphens and apostrophes", `owl", "x`)
	uassert.Equal(t, 0, get(alice).checkIns)
}

func TestAMissPaysTheOthers(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	join(cur, bob, "demo", 10*unit)

	wait(100)
	checkIn(cur, bob, "owl")
	wait(80) // alice's window is exactly 180 seconds old: still open
	uassert.Equal(t, 0, sync(cur, "demo"))
	wait(5)
	uassert.Equal(t, 1, sync(cur, "demo"))

	a, b := get(alice), get(bob)
	uassert.Equal(t, 1, a.misses)
	uassert.Equal(t, int64(950000), a.left)
	uassert.Equal(t, int64(0), a.accrued(), "nobody earns from their own miss")
	uassert.Equal(t, int64(50000), b.accrued())
	assertSolvent(t)
}

func TestLostWithNobodyElseGoesToTheNext(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	wait(185)
	sync(cur, "demo")
	uassert.Equal(t, int64(50000), demo.pending)

	join(cur, bob, "demo", 10*unit)
	uassert.Equal(t, int64(0), demo.pending)
	uassert.Equal(t, int64(50000), get(bob).accrued())
	uassert.Equal(t, int64(0), get(alice).accrued())
	assertSolvent(t)
}

func TestFinishAndClaim(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	join(cur, bob, "demo", 10*unit)
	for i := 0; i < 3; i++ { // alice checks in at 150, 300 and 450 seconds
		wait(150)
		checkIn(cur, alice, "owl")
	}
	testing.SetRealm(who(alice))
	uassert.AbortsWithMessage(t, cur, "this sprint is still running", func() { Claim(cross(cur)) })

	wait(150) // 600 seconds: both sprints are over
	claim(cur, alice)

	a, b := get(alice), get(bob)
	uassert.Equal(t, StatusFinished, a.status)
	uassert.Equal(t, 0, a.misses)
	uassert.Equal(t, 3, b.misses) // at 180, 360 and 540 seconds
	uassert.Equal(t, int64(850000), b.left)
	uassert.Equal(t, int64(150000), a.bonus)
	uassert.Equal(t, int64(22500), balance(house), "15% of the bonus")
	uassert.Equal(t, int64(1127500), balance(alice))
	assertSolvent(t)

	testing.SetRealm(who(alice))
	uassert.AbortsWithMessage(t, cur, "this sprint is already paid out", func() { Claim(cross(cur)) })

	claim(cur, bob)
	uassert.Equal(t, int64(850000), balance(bob))
	uassert.Equal(t, int64(0), demo.held)
	uassert.Equal(t, int64(0), demo.weight)
	assertSolvent(t)
}

func TestWaitingToClaimEarnsNothing(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	wait(150)
	checkIn(cur, alice, "owl")
	wait(150)
	checkIn(cur, alice, "owl")
	wait(150)
	checkIn(cur, alice, "owl")
	wait(50)
	join(cur, carol, "demo", 10*unit) // at 500 seconds

	wait(500) // alice ended at 600; carol misses at 680 and 860
	sync(cur, "demo")

	uassert.Equal(t, StatusFinished, get(alice).status)
	uassert.Equal(t, int64(0), get(alice).bonus)
	uassert.Equal(t, int64(100000), demo.pending)
	assertSolvent(t)
}

func TestMissingTooMuchPutsYouOut(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "month", 10*unit)
	join(cur, bob, "month", 10*unit)
	for i := 0; i < 12; i++ { // bob keeps up, alice never comes back
		wait(35 * hour)
		checkIn(cur, bob, "owl")
	}

	a := get(alice)
	uassert.Equal(t, StatusEliminated, a.status)
	uassert.Equal(t, 11, a.misses)
	uassert.Equal(t, int64(450000), a.left)
	uassert.Equal(t, int64(550000), get(bob).accrued())
	uassert.Equal(t, 10*unit, month.weight)
	assertSolvent(t)

	testing.SetRealm(who(alice))
	testing.SetOriginSend(chain.Coins{{Denom: Denom, Amount: unit}})
	uassert.AbortsWithMessage(t, cur, "claim your last sprint first", func() { Join(cross(cur), "month") })

	claim(cur, alice)
	uassert.Equal(t, int64(450000), balance(alice))
	uassert.Equal(t, int64(0), balance(house))
	assertSolvent(t)

	join(cur, alice, "month", unit)
	uassert.Equal(t, StatusActive, get(alice).status)
	assertSolvent(t)
}

func TestQuit(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	join(cur, bob, "demo", 10*unit)
	quit(cur, alice)

	uassert.Equal(t, StatusQuit, get(alice).status)
	uassert.Equal(t, int64(850000), balance(alice))
	uassert.Equal(t, int64(150000), get(bob).accrued())
	uassert.Equal(t, 10*unit, demo.weight)
	assertSolvent(t)

	testing.SetRealm(who(alice))
	uassert.AbortsWithMessage(t, cur, "this sprint is Quit", func() { Quit(cross(cur)) })
	testing.SetRealm(who(alice))
	uassert.AbortsWithMessage(t, cur, "this sprint is already paid out", func() { Claim(cross(cur)) })
}

func TestSponsorSplitsByStake(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	join(cur, bob, "demo", 30*unit)

	testing.SetRealm(who(carol))
	paying(4 * unit)
	Sponsor(cross(cur), "demo")
	uassert.Equal(t, unit, get(alice).accrued())
	uassert.Equal(t, 3*unit, get(bob).accrued())

	join(cur, carol, "demo", 10*unit) // late: nothing from before
	uassert.Equal(t, int64(0), get(carol).accrued())

	testing.SetRealm(who(house))
	paying(5 * unit)
	Sponsor(cross(cur), "demo")
	uassert.Equal(t, 2*unit, get(alice).accrued())
	uassert.Equal(t, unit, get(carol).accrued())
	uassert.Equal(t, 6*unit, get(bob).accrued())
	assertSolvent(t)
}

func TestAPoolThatIsBehindNeedsSync(cur realm, t *testing.T) {
	reset()
	// 11 sprints, 3 misses and an end each: 44 events, three calls' worth.
	for i := 0; i < 11; i++ {
		join(cur, testutils.TestAddress("many-"+itoa(int64(i))), "demo", unit)
	}
	wait(700)
	uassert.Equal(t, MaxEvents, sync(cur, "demo"))
	uassert.Equal(t, MaxEvents, sync(cur, "demo"))
	uassert.Equal(t, 44-2*MaxEvents, sync(cur, "demo"))
	uassert.Equal(t, 0, demo.active)
	uassert.Equal(t, 11, demo.finished)
	uassert.Equal(t, int64(0), demo.weight)
	assertSolvent(t)
}

func TestJoinNamesThePoolThatIsBehind(cur realm, t *testing.T) {
	reset()
	// Alice's last sprint was in the demo pool, which then falls behind.
	join(cur, alice, "demo", unit)
	quit(cur, alice)
	for i := 0; i < 11; i++ {
		join(cur, testutils.TestAddress("late-"+itoa(int64(i))), "demo", unit)
	}
	wait(700)

	testing.SetRealm(who(alice))
	paying(unit)
	uassert.AbortsContains(t, cur, "pool demo is behind: call Sync first", func() { Join(cross(cur), "month") })
}

func TestSprintShowsWhatIsDueButNotApplied(cur realm, t *testing.T) {
	reset()
	uassert.Equal(t, "null", Sprint(alice.String()))
	join(cur, alice, "demo", 10*unit)
	wait(400)

	got := Sprint(alice.String())
	uassert.True(t, strings.Contains(got, `"misses":2`), got)
	uassert.True(t, strings.Contains(got, `"left":"900000"`), got)
	uassert.True(t, strings.Contains(got, `"status":"Active"`), got)
	uassert.Equal(t, 0, get(alice).misses, "a query changes nothing")

	wait(200)
	got = Sprint(alice.String())
	uassert.True(t, strings.Contains(got, `"status":"Finished"`), got)
	uassert.True(t, strings.Contains(got, `"claimable":"850000"`), got)
}

func TestRender(cur realm, t *testing.T) {
	reset()
	uassert.True(t, strings.Contains(Render(""), "Nobody has joined yet."))
	join(cur, alice, "demo", 10*unit)
	checkIn(cur, alice, "meerkat, owl")

	uassert.True(t, strings.Contains(Render(""), "bivr:u/"+alice.String()))
	uassert.True(t, strings.Contains(Render("u/"+alice.String()), "meerkat, owl"))
	uassert.True(t, strings.Contains(Render("u/nobody"), "No sprint"))
}

func TestARecordOutlivesItsSprint(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	checkIn(cur, alice, "owl, meerkat")
	wait(150)
	checkIn(cur, alice, "kite")
	for i := 0; i < 3; i++ { // checks in until the sprint is over
		wait(150)
		if i < 2 {
			checkIn(cur, alice, "owl")
		}
	}
	claim(cur, alice)
	join(cur, alice, "demo", 10*unit)

	r := demo.learner(alice)
	uassert.Equal(t, 2, r.sprints)
	uassert.Equal(t, 1, r.finished)
	uassert.Equal(t, 4, r.checkIns)
	uassert.Equal(t, 5, r.words)
	uassert.Equal(t, 4, r.streak, "joining within a window keeps the streak")
	uassert.Equal(t, 4, r.best)
	uassert.Equal(t, 0, get(alice).checkIns, "the sprint itself is new")
	uassert.True(t, month.learner(alice) == nil, "each pool keeps its own")
}

func TestTheStreakBreaks(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	checkIn(cur, alice, "owl")
	wait(100)
	checkIn(cur, alice, "owl")

	wait(200) // a window is missed and not replayed yet
	got := Leaders("demo")
	uassert.True(t, strings.Contains(got, `"streak":0,"best":2`), got)
	uassert.Equal(t, 2, demo.learner(alice).streak, "a query changes nothing")

	checkIn(cur, alice, "owl")
	r := demo.learner(alice)
	uassert.Equal(t, 1, r.streak)
	uassert.Equal(t, 2, r.best)

	quit(cur, alice)
	uassert.Equal(t, 0, r.streak)

	join(cur, alice, "demo", 10*unit)
	wait(60)
	checkIn(cur, alice, "owl")
	wait(700) // the sprint ends and a long break follows
	sync(cur, "demo")
	got = Leaders("demo")
	uassert.True(t, strings.Contains(got, `"streak":0,"best":2`), got)
	claim(cur, alice)
	join(cur, alice, "demo", 10*unit)
	uassert.Equal(t, 0, demo.learner(alice).streak)
}

func TestTheLeaderboardKeepsTheBest(cur realm, t *testing.T) {
	reset()
	uassert.Equal(t, "[]", Leaders("demo"))
	names := []address{}
	for i := 0; i <= TopKeep; i++ {
		a := testutils.TestAddress("top-" + itoa(int64(i)))
		names = append(names, a)
		join(cur, a, "demo", unit)
		checkIn(cur, a, "owl")
	}
	last := names[TopKeep]
	uassert.Equal(t, TopKeep, len(demo.top))
	uassert.True(t, demo.top[0].owner == names[0], "the first to get there stays ahead")
	for _, r := range demo.top {
		uassert.True(t, r.owner != last, "a tie does not push anyone out")
	}

	wait(60)
	checkIn(cur, last, "owl")
	uassert.Equal(t, TopKeep, len(demo.top))
	uassert.True(t, demo.top[0].owner == last)
	uassert.Equal(t, 0, len(month.top))

	got := Leaders("demo")
	uassert.True(t, strings.HasPrefix(got, `[{"owner":"`+last.String()+`","sprints":1,"finished":0,"checkIns":2,`), got)
}

func TestTheRecordIsShown(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	checkIn(cur, alice, "owl, kite")

	got := Sprint(alice.String())
	uassert.True(t, strings.Contains(got, `"record":{"owner":"`+alice.String()+`","sprints":1,"finished":0,"checkIns":1,"words":2,"streak":1,"best":1}`), got)
	uassert.True(t, strings.Contains(Render(""), "## Leaderboard: 10 minutes"))
	uassert.True(t, !strings.Contains(Render(""), "## Leaderboard: 30 days"))
	uassert.True(t, strings.Contains(Render("u/"+alice.String()), "## All sprints"))
}

func TestTheSmallestStakeWorks(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", MinStake)
	join(cur, bob, "demo", MaxStake)
	wait(185)
	sync(cur, "demo")
	uassert.Equal(t, int64(95000), get(alice).left)
	uassert.Equal(t, int64(4750000), get(bob).left)
	assertSolvent(t)
	quit(cur, alice)
	quit(cur, bob)
	uassert.Equal(t, int64(80750), balance(alice))
	uassert.Equal(t, int64(4037500), balance(bob))
	assertSolvent(t)
}

func TestOnlyTheLatestWordsAreKept(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "demo", 10*unit)
	for i := 0; i < LogKeep+2; i++ { // one a minute, from the first minute on
		checkIn(cur, alice, "word"+itoa(int64(i)))
		wait(60)
	}

	s := get(alice)
	uassert.Equal(t, LogKeep, len(s.log))
	_, oldest := logged(s.log[0])
	_, latest := logged(s.log[LogKeep-1])
	uassert.Equal(t, "word2", oldest)
	uassert.Equal(t, "word6", latest)
	uassert.Equal(t, LogKeep+2, s.checkIns)

	got := Sprint(alice.String())
	uassert.True(t, strings.Contains(got, `"done":[1,2,3,4,5,6,7]`), got)
	uassert.True(t, strings.Contains(got, `"words":"word6"}]`), got)
	uassert.True(t, strings.Contains(Render("u/"+alice.String()), "## Latest words"))
}

func TestTheStripMarksDaysInTheMonth(cur realm, t *testing.T) {
	reset()
	join(cur, alice, "month", 10*unit)
	checkIn(cur, alice, "owl") // day 1
	wait(26 * hour)
	checkIn(cur, alice, "kite") // day 2
	wait(34 * hour)
	checkIn(cur, alice, "fox") // day 3

	got := Sprint(alice.String())
	uassert.True(t, strings.Contains(got, `"done":[1,2,3]`), got)
}
