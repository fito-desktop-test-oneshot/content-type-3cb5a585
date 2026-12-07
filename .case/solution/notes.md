# Solution notes — evaluator only

## Intended approach

The learner should read the orders response from the body it produces back to the media type the
response declares, notice that the declaration is written by hand and disagrees with the JSON array
the endpoint returns, and change that declaration so it names JSON (`application/json`) — leaving
the body exactly as it was. Where the declaration lives is part of the diagnosis: the notes do not
name it, and the rubric does not reward finding it by accident.

## What each criterion should see

### media-type-declaration (ai, weight 65)

The final patch declares a media type that describes the JSON body, and the body is unchanged. A
patch that swaps the label for another non-JSON type, or that "fixes" the mismatch by rewriting the
endpoint to answer in plain text, sits at `partial` at best: the response and its body still
disagree, just in the other direction. At `exemplary` the declared type is the registered name for
JSON and claims no parameter (a charset, say) the response does not honour.

### suite-green (automated, weight 35)

`./gradlew test` exits 0 with every seeded test passing. At `exemplary`, the run's per-test log
also names a test the learner added that pins the orders response's media type. The build must
report each test's outcome by name for that rung to be decidable — the plan-source spec requires
that logging, and the post-source re-generate confirms it against the built tree.

## Known traps

- Editing the failing assertion instead of the response. The constraints forbid it and the diff
  shows it.
- Serving the orders through a value the framework serializes for the learner, which sets the type
  as a side effect. Legitimate, as long as the body stays the same orders and the declared type is
  the registered one for JSON.
- Adding a `charset` parameter to look thorough, when nothing in the response establishes one.
