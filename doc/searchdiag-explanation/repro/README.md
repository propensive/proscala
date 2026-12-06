# Reproduction: searchdiag-explanation

A macro-implemented given marked `@scala.annotation.internal.explanation` is
never a candidate in an implicit search. The compiler expands it only when it
has a missing-argument error to report, and the errors its macro reports become
that error's message.

Compile in **two runs** — the macro library first, then each use site against
it, with `-Zexplanation-givens` (the test-suite copies carry it as a
`//> using options` directive, which batch `scalac` does not read):

```
scalac -d out Macro_1.scala
scalac -Zexplanation-givens -classpath out -d out Test_2.scala       # must fail: CUSTOM EXPLANATION: Missing
scalac -Zexplanation-givens -classpath out -d out Nested_2.scala     # must fail: CUSTOM EXPLANATION: Holder
scalac -Zexplanation-givens -classpath out -d out NotGiven_2.scala   # must fail: NotGiven of a present type
scalac -Zexplanation-givens -classpath out -d out Erroneous_2.scala  # must fail with two `Not found` errors, and no assertion
scalac -Zexplanation-givens -classpath out -d out Pos_2.scala        # must succeed
scalac -Zexplanation-givens -classpath out -d out Inline_2.scala     # must succeed
scalac -Zexplanation-givens -classpath out -d out Candidate_2.scala  # must succeed
```

`Test_2.scala` summons a `Missing` which has an `@implicitNotFound` message of
its own; the error reported is the macro's.

`Nested_2.scala` summons a `Holder` whose only instance requires an `Absent`.
The explanation is asked for once, for `Holder`: the type which was sought, not
the requirement which was not met. What lies beneath is the macro's to find.

`NotGiven_2.scala`, `Pos_2.scala` and `Inline_2.scala` are searchdiag's cases:
`NotGiven` holds exactly when it should, a `summonFrom` reaches its fallback, a
default `using` argument applies, and a search inside the body of an `inline
def` finds the companion's instance. Here they hold by construction, since the
given takes no part in any of those searches.

`Candidate_2.scala` shows that directly. `Anything.first` and `Anything.second`
would each *succeed* for any type; were either a candidate, every search in
their scope would find it ahead of a companion's instance, and with both, every
search would be ambiguous. With the patch the file compiles, and `Figure` and
`Side` are found in their companions. Without `-Zexplanation-givens` the
annotation means nothing, and the searches are ambiguous.
