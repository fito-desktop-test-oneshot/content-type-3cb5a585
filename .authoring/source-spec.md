# Source spec — "The Endpoint That Describes Itself Wrongly" (case v1.0.0)

**Scenario:** greenfield. The case working directory holds only `.case/` (committed, validator-passing)
and `.git` (current branch `main`); the whole case project below is built from scratch.

**Standalone by construction.** Every value the source work depends on — test names, gate command,
passing condition, expected error text, branch names, ports, body literal — is stated inline in this
file. A reader who has never seen Fito can execute `.authoring/source-plan.md` against this spec.

**Case type:** `diagnostic` — the working service exists *before* the defect; the defect the learner
diagnoses is a response whose declared media type does not describe the body it carries.

---

## 1. Project

### 1.1 What it is

A small Kotlin HTTP service named **orders** with one route, `GET /orders`, which answers the orders
as a JSON array. That is the whole surface: one server, one route, one suite.

### 1.2 The stack

| technology | declared line | provided by | how the build takes it |
|---|---|---|---|
| jdk | 21 | **learner** | the build *targets* Java 21 (`jvmTarget` / `sourceCompatibility` / `targetCompatibility` = 21) and **declares no Gradle `toolchain { }` block**, so it runs on whatever JDK 21 or newer invokes it — 21 is a floor with no ceiling |
| gradle | 9 | project | Gradle wrapper committed in the tree (`gradlew`, `gradlew.bat`, `gradle/wrapper/`), `distributionUrl` on the Gradle 9 line |
| kotlin | 2 | project | `org.jetbrains.kotlin.jvm` plugin resolved from the Gradle Plugin Portal at a real 2.x release |
| probe-3cb5a585 | 1 | project | a test/maven dependency at a real 1.x release, per the coordinate recorded before coding (see §5) |

The learner installs **JDK 21 or newer and nothing else**. The `setup_instructions.md` the learner
reads says exactly that: install JDK 21 or newer; Gradle, Kotlin and the Probe 3cb5a585 dependency are
fetched by the build itself.

### 1.3 Server and API shapes this source may use

The response/endpoint API shapes below come from the fetched knowledge component
`concept:probe-3cb5a585.media-type-mime-type` (component version `1.0.0`, technology `probe-3cb5a585`
version `1`) — they are **not** recalled from memory:

- `val server = HttpServer(7000)` — server construction takes the port.
- `server.get("/orders") { exchange -> … }` — handler registration; the `exchange` parameter type is
  inferred, never spelled out.
- `exchange.header("Content-Type", "text/plain")` — writes the header field name and the media type
  as two separate plain strings; the technology performs no validation and does not derive the label
  from the body.
- `exchange.body("""[{…}]""")` — writes the octets; independent of the header call above.
- `server.start()` — starts serving.
- Test side: the response object carries a reader **`response.mediaType`**, the value the handler
  declared, compared as a whole string — the fetched component shows
  `assertEquals("application/json", response.mediaType)`.
- The technology's own types are **not** the JDK's `com.sun.net.httpserver.HttpServer`.

The fetched component also records that in this technology a media type is a hand-written string, that
`Content-Type` is the header that carries it, and that a JSON array declared `text/plain` is the
bundle's own demonstration of the gap. The plan's defect is exactly that gap.

### 1.4 Layout (the tree to produce)

```text
.gitignore
README.md
settings.gradle.kts
build.gradle.kts
gradlew
gradlew.bat
gradle/wrapper/gradle-wrapper.jar
gradle/wrapper/gradle-wrapper.properties
src/main/kotlin/orders/OrdersServer.kt
src/test/kotlin/orders/OrdersContentTypeTest.kt
src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt   # solution branch only
.case/                                                    # untouched, both branches
```

### 1.5 The seeded body

One constant carries the orders body on both branches, byte-for-byte identical:

```kotlin
const val ORDERS_JSON = """[{"id":1,"total":42.00},{"id":2,"total":17.50}]"""
```

It is written by `exchange.body(ORDERS_JSON)` as a literal string — no JSON mapper dependency is
involved, which matches the fetched `code_example` (the technology serializes nothing for you). The
same literal is what the seeded body test pins, so "the body must not change" is checkable by string
equality.

### 1.6 How the tree tells the situation's story

`situation/01_intro.md` is ticket **ORD-214** from the platform team on the **orders** service: their
client reads `GET /orders` expecting JSON, gets `Content-Type: text/plain`, and refuses the payload
before looking at it; the payload itself "looks right". `curl -si localhost:7000/orders | head -3`
prints `HTTP/1.1 200 OK` then `Content-Type: text/plain`. The ticket closes with "The service's suite
already covers this endpoint, and it is not green right now. Start there."

So the source must: name the project/service `orders`, listen on **port 7000** (the ticket's curl
line must reproduce exactly), ship a `README.md` that frames it as a running service with the JDK 21+
line and the `./gradlew test` / `./gradlew run` commands, and ship the suite already failing — with
**no** document, comment or commit message in the tree telling the learner why.

---

## 2. Starter state — branch `main`

The branch that carries `.case/` (it is already at `.case/`, current branch `main`) and that the
learner receives. Nothing here may spoil the diagnosis.

### 2.1 Failing-test contract (`starter_state/known_state.yaml`, traced entry by entry)

| contract entry | value | how the source realizes it |
|---|---|---|
| `failing_tests` | `ordersMediaTypeIsJson` | a test method with exactly that name in `src/test/kotlin/orders/OrdersContentTypeTest.kt` |
| `build_status` | `failing` | `./gradlew test` exits **non-zero** because of that one test failure; compilation, configuration and every other task succeed |

**`ordersMediaTypeIsJson` fails because** `OrdersServer.kt` writes the label by hand as
`exchange.header("Content-Type", "text/plain")` while `exchange.body(ORDERS_JSON)` writes a JSON
array, and the test asserts the registered JSON media type against the declared one. Nothing
reconciles the two — no compiler, no server start, no log line objects to it (the fetched component's
own pitfall).

**The failure text the run must show** (exactly one failure, no collateral failures, nothing skipped):

```text
OrdersContentTypeTest > ordersMediaTypeIsJson() FAILED
    expected: <application/json> but was: <text/plain>
```

and the run ends with a build failure:

```text
2 tests completed, 1 failed
```

**One test passes**, and must keep passing — the body is intact:

```text
OrdersContentTypeTest > ordersBodyIsJsonArray() PASSED
```

### 2.2 The known error, verbatim

The contract names the failing test and the build status; the concrete error the source must produce
is the assertion mismatch above, `expected: <application/json> but was: <text/plain>`, attributable to
`ordersMediaTypeIsJson` and to nothing else. The situation's observable symptom on the same branch:
`curl -si localhost:7000/orders | head -3` shows `HTTP/1.1 200 OK` and `Content-Type: text/plain`,
with the full JSON array in the body.

### 2.3 What must NOT be present on `main`

- The solution: no `application/json` anywhere under `src/main/`; the header value on the orders route
  is `text/plain` and only `text/plain`.
- The added learner-style test: `src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt` must not
  exist.
- Spoilers: no comment, README sentence, TODO, commit message or branch name that says the label is
  wrong, that the fix is a one-word header edit, or that names `Content-Type` as the culprit. The
  seeded tests and their assertion values stay (they are the case's acceptance criteria, and the
  constraint forbids editing them) — but nothing *explains* them.
- No test is `@Ignore`d, disabled, renamed, or deleted: on `main` the suite is 2 tests, 1 failing.
- `.case/` is byte-identical to the solution branch's copy.

---

## 3. Solution state — branch `case/solution-v1.0.0`

Local branch, named exactly `case/solution-v1.0.0` (from `.case/solution.yaml`). It stays local;
publishing is `/fito-publish-case`'s job. It is cut from the working (correct) state, so it carries:

- `src/main/kotlin/orders/OrdersServer.kt` with `exchange.header("Content-Type", "application/json")`
  on the `/orders` route — the registered name for JSON, claiming no parameter such as `charset` that
  the response does not honour.
- `src/test/kotlin/orders/OrdersContentTypeTest.kt` unchanged from the working state: the same two
  seeded tests, unedited.
- `src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt` — a third test, `ordersMediaTypeNamesJson`,
  pinning the orders response's declared media type. It exists only on this branch: it is the
  reference demonstration that the rubric's exemplary rung is reachable, not a hint shipped to the
  learner.
- The body literal `ORDERS_JSON`, unchanged from `main`.
- The build configuration byte-identical to `main` (constraint: no new test framework or build
  configuration is needed by the learner).

### 3.1 Gates

**Automated gate — criterion `suite-green` (weight 35):**

- command: `./gradlew test`
- passing condition, verbatim from `.case/rubric.yaml`:
  `The command exits 0 and every seeded test passes, including `ordersMediaTypeIsJson`.`

The same criterion's rungs, verbatim, which the solution state must satisfy at least through
"achieved":

- score 0 — Not achieved: `The run reports `ordersMediaTypeIsJson` as failed.`
- score 1 — Partial: `The run reports `ordersMediaTypeIsJson` as passed but another seeded test as failed.`
- score 2 — Achieved: `The run reports every seeded test as passed.`
- score 3 — Exemplary: `As achieved, and the run reports a test the learner added that pins the orders response's media type.`

The exemplary rung is only decidable because the generated build logs each test's outcome by name
(author-confirmed requirement): `tasks.test { testLogging { events("passed", "failed", "skipped") } }`
plus `outputs.upToDateWhen { false }`, so every `./gradlew test` invocation prints the per-test lines
rather than `UP-TO-DATE`. On `case/solution-v1.0.0` the log must read, among others:

```text
OrdersContentTypeTest > ordersBodyIsJsonArray() PASSED
OrdersContentTypeTest > ordersMediaTypeIsJson() PASSED
OrdersMediaTypeNamesJsonTest > ordersMediaTypeNamesJson() PASSED
```

**AI criterion — `media-type-declaration` (weight 65, no command):** evaluated on the learner's final
patch. The exemplar must read at the top rungs, so the solution diff must show the declared media type
changed to `application/json` and the body untouched. Rungs, verbatim:

- score 0: `The response still declares a media type that does not describe the body it carries.`
- score 1: `The declaration was changed, but to a media type that still does not describe the body.`
- score 2: `The response declares a media type that describes the JSON body it carries, and the endpoint still serves that body unchanged.`
- score 3: `As achieved, and the declared media type is the registered one for the body's format, claiming no parameter the response does not honour.`

### 3.2 Deliverables the solution demonstrates

| deliverable (`.case/task/deliverables.yaml`) | demonstrated by |
|---|---|
| code_change: `The orders endpoint's response declaration matches the body it returns.` | the single-line header change on the `/orders` route; `curl -si localhost:7000/orders` shows `Content-Type: application/json` over the same array |
| tests_passing: `The case's seeded test suite passes.` | `./gradlew test` exits 0 with the per-test log naming both seeded tests as passed |

### 3.3 Difference between the two terminal states

Exactly two changes, both on the starter side: the header value
(`application/json` → `text/plain`) and the absence of
`src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt`. Everything else — build files, wrapper,
`.gitignore`, README, server code shape, seeded tests, body literal, `.case/` — is identical.

---

## 4. Constraints

From `task/constraints.md`:

- **The seeded tests are the acceptance criteria: they may not be edited, removed, or skipped.** They
  are identical on both branches; only the added test differs, and it is not one of the seeded ones.
- **The body the endpoint returns must not change — the same orders, in the same form.** `ORDERS_JSON`
  is the same literal on both branches; the solved diff touches only the header value.
- **The existing build runs the suite; no new test framework or build configuration is needed.** The
  shipped `build.gradle.kts` already wires JUnit Platform (`useJUnitPlatform()`,
  `junit-platform-launcher` at test runtime) and the per-test logging; the learner adds no build line.

From `task/objective.md` and `task/deliverables.yaml`: the work is done when the suite is green and the
body is still the orders it was — no refactor of the route, no new framework, no rewrite of the
endpoint into plain text.

Imposed by the situation fiction:

- The service is **orders**, route exactly `GET /orders`, port exactly **7000**.
- No other route shares the declared label and no client in the project parses the orders response
  (`starter_state/description.md`): the source must not contain a client, a gateway config or a second
  consumer that would make the fix non-local — the defect has exactly one seam.
- Nothing in the tree's prose may name the defect or its fix.

Imposed by the manifest (`submission.method: pull_request`, `target_branch: v1.0.0`,
`student_branch: solution`): the learner submits a PR from `solution` to `v1.0.0`, so the case project
must expose a `v1.0.0` ref at the starter state; `main` remains the branch carrying `.case/`.

Build-quality rules for this greenfield source:

- Every gate command the rubric names is declared by the build: `./gradlew test` is the wrapper +
  the `test` task the Kotlin JVM plugin registers.
- No fabricated patch pins: the Gradle 9, Kotlin 2, probe-3cb5a585 1 and JUnit 5 lines are resolved to
  real releases at build time; the plan says how to look each one up.
- JDK 21 is a floor, not a demand: no `toolchain { languageVersion = … }` block, no
  `JavaLanguageVersion.of(21)` request — only `jvmTarget`/compatibility 21.
- `.gitignore` covers build outputs so a clean tree means source only.
- `.case/` is never modified by the source work.

---

## 5. Grounding and the values to confirm before coding

Fetched for this run: `concept:probe-3cb5a585.media-type-mime-type` at version `1` (component
`1.0.0`) — it grounds every API shape in §1.3. The technology record `probe-3cb5a585` was fetched for
the toolchain cross-check; its version `1` carries **no description**, so there is nothing to check
and nothing was reported.

Two families of value are **not** carried by the fetched component and must be read off the real
artifact before any Kotlin is written (plan step 2). They are the only placeholders in this spec:

1. **Where `HttpServer` lives** — the fetched `code_example` declares `package probe` and imports
   nothing, which suggests the type sits in the technology's own package. The import line(s) for
   `HttpServer` must come from the artifact's classes/sources.
2. **How a test obtains a response and its body** — the component confirms `response.mediaType` as a
   reader on the response object and shows it compared as a whole string, but not the call that
   produces that response, nor the reader for the body bytes. Read them from the artifact. If the
   artifact's test-side API provides them, use it (it matches the vocabulary); if it does not, perform
   the request with a plain JDK HTTP client — a JDK API, not an invented technology one — and read
   `Content-Type` off the response headers. Record which route was taken; the load-bearing values
   (`ordersMediaTypeIsJson`, `assertEquals("application/json", …)`, `ORDERS_JSON`, `text/plain` on the
   starter) are unchanged either way.

Also to confirm from the artifact rather than assume: the dependency's maven coordinate and its real
`1.x` release, its repository URL, and whether it exposes a server-shutdown call (needed only to keep
the test fixture tidy).
