# Source plan — "The Endpoint That Describes Itself Wrongly" (case v1.0.0)

Greenfield, case type `diagnostic`. Execute the steps **in order**, in the case project working tree
(the tree that contains `.case/`; its current branch is `main`). Every step states its intent, the
file-level actions, and a verification with an observable expected outcome — a step is not done until
its verification shows what it says.

Companion document: `.authoring/source-spec.md` — read it first; every value used below (test names,
body literal, gate command, passing condition, error text, branch names, port) is defined there and
restated inline where the step needs it.

Two terminal states are produced:

- **starter** — branch `main`, carries `.case/`, suite red with exactly one failure;
- **solution** — branch `case/solution-v1.0.0`, local, suite green.

Load-bearing literals used throughout (do not vary them):

| name | value |
|---|---|
| failing test | `ordersMediaTypeIsJson` |
| passing seeded test | `ordersBodyIsJsonArray` |
| solution-only added test | `ordersMediaTypeNamesJson` |
| body literal | `ORDERS_JSON` = `"""[{"id":1,"total":42.00},{"id":2,"total":17.50}]"""` |
| correct label | `application/json` |
| starter label | `text/plain` |
| route / port | `GET /orders` on `7000` |
| gate | `./gradlew test` |

---

## Step 1 — Confirm the contract in hand (read-only)

**Intent.** Bind the work to the committed contract before touching any file; the names below are the
only ones the rest of the plan may rely on.

**Files.** None written. Read `.case/starter_state/known_state.yaml`, `.case/rubric.yaml`,
`.case/solution.yaml`, `.case/task/constraints.md`.

**Verification.**

```text
grep -n "ordersMediaTypeIsJson" .case/starter_state/known_state.yaml   # -> the failing_tests entry
grep -n "\./gradlew test" .case/rubric.yaml                            # -> the suite-green command
grep -n "branch:" .case/solution.yaml                                  # -> case/solution-v1.0.0
git branch --show-current                                              # -> main
```

Expected: each grep matches exactly the value quoted above, and the working branch is `main`. If
`.case/` disagrees with any literal in the table, **stop** and take it to `/fito-case-generate` —
planning around a contract mismatch is forbidden.

---

## Step 2 — Read the probe-3cb5a585 artifact and record the API facts

**Intent.** The fetched knowledge fixes only part of the API surface; fill the rest from the real
artifact so no line of Kotlin is written from memory.

**Files.** Read-only: the probe-3cb5a585 dependency artifact (jar / published sources / its README),
plus the local Maven/Gradle cache it resolves from. Write nothing into the tree; keep the facts in
notes outside the repository (or in the scratch file the creator already uses).

**Actions.** Record, exactly as found:

1. the maven coordinate of the dependency (group:artifact) and the newest real `1.x` release, plus the
   repository URL that serves it;
2. the import path of `HttpServer` (the fetched `code_example` declares `package probe` and imports
   nothing — that is a lead, not an answer);
3. how a caller issues a GET and gets a response object carrying `mediaType` — the call that produces
   the response, and the type it returns;
4. the reader for the response body as a string (property or method, exact spelling);
5. whether a server can be shut down explicitly (name it if yes);
6. the README's own statement of how it is tested (the fetched component refers to `./gradlew test`).

**Verification.** The notes contain a concrete value for each of 1–6, and each was read from the
artifact or its sources, not recalled:

```text
unzip -l <probe-3cb5a585-1.x.jar> | grep -E "HttpServer|Server|Response"   # -> real class names
```

Expected: the listed classes include the server and response types named in the notes, and every
placeholder left in this plan (`<probe import>`, `<probe coordinate>`, `<probe 1.x release>`,
`<probe repository URL>`, `<probe fetch call>`, `<probe response type>`, `<probe body reader>`,
`<probe shutdown call>`) has a recorded replacement. If item 3 or 4 has no counterpart in the
artifact, record the fallback decision from `source-spec.md` §5: request with a plain JDK HTTP client
and read `Content-Type` from the response headers.

---

## Step 3 — Create `.gitignore` before anything is generated

**Intent.** A clean-tree guard: the starter branch starts from a known state, and every gate runs
against source rather than build artifacts.

**Files.** Create `.gitignore`:

```gitignore
.gradle/
build/
out/
*.class
*.log
.idea/
*.iml
.DS_Store
```

Note deliberately **not** present: any `*.jar` rule — `gradle/wrapper/gradle-wrapper.jar` must stay
tracked.

**Verification.**

```text
git check-ignore -v build .gradle            # -> both matched by the new rules
git check-ignore -v gradle/wrapper/gradle-wrapper.jar   # -> no output (not ignored)
```

---

## Step 4 — Install the Gradle 9 wrapper

**Intent.** `gradle 9` is provided by the project: the tree must carry a wrapper on the 9 line so the
gate `./gradlew test` runs with no Gradle install.

**Files.** Create `settings.gradle.kts` with `rootProject.name = "orders"`. Then generate the wrapper
with a locally installed Gradle: `gradle wrapper --gradle-version <real 9.x release>`. This writes
`gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`,
`gradle/wrapper/gradle-wrapper.properties` (whose `distributionUrl` must point at the 9.x
distribution).

**Version rule (no fabricated pins).** Look the real release up rather than writing a patch number
from memory, e.g.:

```text
curl -s https://services.gradle.org/versions/current | head -20      # current stable, check its major
curl -s https://services.gradle.org/distributions/ | grep -o 'gradle-9\.[0-9.]*-bin\.zip' | sort -V | tail -1
```

Take the newest real 9.x release that installs and configures; record which one.

**Verification.**

```text
./gradlew --version      # -> "Gradle 9." followed by the resolved version, and a JVM line 21 or newer
git ls-files gradlew gradlew.bat gradle/wrapper   # -> all four paths tracked
```

Expected: the wrapper reports Gradle 9.x and the JDK the creator invoked it with (21+), and the
wrapper jar is tracked, not ignored.

---

## Step 5 — Write the build (`build.gradle.kts`): test runner, logging, JDK floor

**Intent.** Produce the complete build config that declares the gate, wires the test runner, logs each
test by name, and treats JDK 21 as a floor. Four things are load-bearing here.

**Files.** Create `build.gradle.kts`. Required content, with the resolved lines filled in from steps 2
and 4:

```kotlin
plugins {
    application
    kotlin("jvm") version "<real kotlin 2.x release>"   // resolved per the rule below
}

group = "orders"
version = "1.0.0"

repositories {
    mavenCentral()
    maven { url = uri("<probe repository URL>") }
}

dependencies {
    implementation("<probe coordinate>:<probe 1.x release>")
    testImplementation(platform("org.junit:junit-bom:<real junit 5.x release>"))
    testImplementation(kotlin("test"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")   // Gradle 9 needs the launcher explicitly
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

application {
    mainClass = "orders.OrdersServerKt"
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")   // author requirement: every test reported by name
    }
    outputs.upToDateWhen { false }              // ... on every run, not only the first
}
```

1. **Test runner wired.** `useJUnitPlatform()` plus `kotlin("test")` plus the explicit
   `junit-platform-launcher` at test runtime — without the launcher Gradle 9 does not execute the
   suite, so the gate would never observe a test.
2. **Per-test names in the log.** `testLogging { events("passed", "failed", "skipped") }` with
   `outputs.upToDateWhen { false }`, so a second `./gradlew test` still prints
   `… > name() PASSED` instead of `UP-TO-DATE`. The rubric's `suite-green` exemplary rung ("the run
   reports a test the learner added") is undecidable without it.
3. **JDK 21 as a floor, no ceiling.** `jvmTarget`/`sourceCompatibility`/`targetCompatibility` = 21 and
   **no** `toolchain { languageVersion = … }` block anywhere: the build targets Java 21 on whatever
   JDK 21 or newer runs it. An exact toolchain request would demand one specific JDK and break the
   floor-with-no-ceiling rule.
4. **No fabricated pins.** Resolve real releases, don't recall patch numbers:

```text
curl -s https://plugins.gradle.org/m2/org/jetbrains/kotlin/jvm/org.jetbrains.kotlin.jvm.gradle.plugin/maven-metadata.xml \
  | grep -o '<version>2\.[0-9.]*</version>' | tail -5                 # newest kotlin 2.x plugin
curl -s https://repo1.maven.org/maven2/org/junit/junit-bom/maven-metadata.xml \
  | grep -o '<version>5\.[0-9.]*</version>' | tail -3                 # newest junit 5.x BOM
```

Every dependency version written is a line the toolchain declared (gradle 9, kotlin 2,
probe-3cb5a585 1) or the test runner those lines imply (JUnit 5) — at a real, resolvable release.

**Verification.**

```text
./gradlew help                                   # -> "BUILD SUCCESSFUL", no configuration error
./gradlew dependencies --configuration testRuntimeClasspath | grep -E "junit-platform-launcher|kotlin-test"
                                                 # -> both present
grep -n "toolchain\|JavaLanguageVersion" build.gradle.kts     # -> no matches
./gradlew tasks --all | grep -w test             # -> the "test" task is listed (the gate is declared)
```

Expected: configuration succeeds, the launcher and `kotlin-test` resolve, no toolchain block exists,
and the `test` task — the exact command the rubric names — is declared.

---

## Step 6 — Write the working service (`OrdersServer.kt`), declaring JSON

**Intent.** Build the *working* state first: the endpoint answers the orders as a JSON array and
declares a media type that describes it. The defect comes later (step 12). This is the state the
solution branch is cut from.

**Files.** Create `src/main/kotlin/orders/OrdersServer.kt`:

```kotlin
package orders

<probe import>            // the import(s) recorded in step 2 that make HttpServer visible

const val ORDERS_JSON = """[{"id":1,"total":42.00},{"id":2,"total":17.50}]"""

fun registerOrders(server: HttpServer) {
    server.get("/orders") { exchange ->
        exchange.header("Content-Type", "application/json")   // the label the solution declares
        exchange.body(ORDERS_JSON)                            // the body, unchanged on both branches
    }
}

fun main() {
    val server = HttpServer(7000)
    registerOrders(server)
    server.start()
}
```

Every call above is grounded in the fetched knowledge (`HttpServer(7000)`, `server.get`, `exchange.header`,
`exchange.body`, `server.start`); the `exchange` type is inferred, never spelled out; the import comes
from step 2. `registerOrders` is the seam the tests reuse — the fetched component says the test "builds
the same handler".

**Verification.**

```text
./gradlew compileKotlin                          # -> BUILD SUCCESSFUL
./gradlew run &                                  # in a second terminal; wait for the port to bind
curl -si localhost:7000/orders | head -3         # -> "HTTP/1.1 200 OK" + "Content-Type: application/json"
curl -s  localhost:7000/orders                   # -> [{"id":1,"total":42.00},{"id":2,"total":17.50}]
```

Stop the running server before the next step. Expected: the label is `application/json` and the body
is `ORDERS_JSON` character for character — the ticket ORD-214 curl line reproduces with the corrected
header.

---

## Step 7 — Write the two seeded tests

**Intent.** Realize the starter contract's suite: one test pins the body (passes), one pins the
declared media type (`ordersMediaTypeIsJson`).

**Files.** Create `src/test/kotlin/orders/OrdersContentTypeTest.kt`. The class holds both seeded
tests; a single fixture starts the service once per test JVM on port 7000 so the two tests do not
compete for the port:

```kotlin
package orders

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
<probe test imports>      // recorded in step 2

class OrdersContentTypeTest {

    private lateinit var server: HttpServer

    @BeforeTest
    fun startService() {
        server = HttpServer(7000)
        registerOrders(server)
        server.start()
    }

    @AfterTest
    fun stopService() {
        <probe shutdown call>        // only if step 2 recorded one; otherwise drop this method
    }

    @Test
    fun ordersBodyIsJsonArray() {
        assertEquals(ORDERS_JSON, <probe body reader for> fetchOrders())   // per step 2
    }

    @Test
    fun ordersMediaTypeIsJson() {
        assertEquals("application/json", fetchOrders().mediaType)          // reader confirmed by the knowledge
    }

    private fun <probe response type> fetchOrders() { <probe fetch call>("/orders") }   // per step 2
}
```

Rules for this file: exactly these two test method names per the contract; the media-type assertion
compares `response.mediaType` against `"application/json"` as a whole string, exactly as the fetched
component demonstrates; the body assertion compares against `ORDERS_JSON` so "the body must not
change" is string equality; no comment explains why the assertion might fail; nothing is `@Ignore`d.
`fetchOrders` is the only place that touches the request API — if step 2 chose the JDK-client
fallback, it uses that client and the media-type assertion reads the `Content-Type` response header
value instead of `response.mediaType`, with the same expected string.

**Verification.**

```text
./gradlew test
```

Expected on this (still working) state: `BUILD SUCCESSFUL`, and the per-test log shows

```text
OrdersContentTypeTest > ordersBodyIsJsonArray() PASSED
OrdersContentTypeTest > ordersMediaTypeIsJson() PASSED
```

Run it a second time immediately: the two `PASSED` lines must appear again (not `UP-TO-DATE`), and it
must still succeed — that also proves the fixture does not leak port 7000 across runs.

---

## Step 8 — Add the learner-style test that makes the exemplary rung reachable

**Intent.** The rubric's exemplary rung is "the run reports a test the learner added that pins the
orders response's media type". The solution branch must demonstrate that this is decidable, so it
carries one such test — in its own file, so its removal from the starter branch is a clean delete.

**Files.** Create `src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt`, with the same fixture shape
as step 7 and a single test:

```kotlin
class OrdersMediaTypeNamesJsonTest {
    @Test
    fun ordersMediaTypeNamesJson() {
        assertEquals("application/json", fetchOrders().mediaType)   // as recorded in step 2
    }
}
```

(Reuse the step 7 fixture rather than duplicating it — extract it to
`src/test/kotlin/orders/OrdersFixture.kt` if that is cleaner; both seeded test names and this one stay
exactly as spelled here.)

**Verification.**

```text
./gradlew test
```

Expected: `BUILD SUCCESSFUL` and the log names **three** passing tests —
`ordersBodyIsJsonArray()`, `ordersMediaTypeIsJson()`, `ordersMediaTypeNamesJson()` — so the exemplary
rung of `suite-green` is provably reachable and observable.

---

## Step 9 — Write `README.md` (the service's own framing)

**Intent.** Make the tree read like the service ticket ORD-214 describes, and state the learner's one
installation prerequisite.

**Files.** Create `README.md` stating: the service is **orders**, it listens on **7000**, `GET /orders`
returns the orders as a JSON array; run it with `./gradlew run`, test it with `./gradlew test`; the
build needs **JDK 21 or newer** (Gradle, Kotlin and the Probe 3cb5a585 dependency are fetched by the
build); and nothing about content types, headers, or any failing test's cause.

**Verification.**

```text
grep -n "7000" README.md          # -> the port is documented
grep -n "gradlew test" README.md  # -> the gate command is documented
grep -ni "21" README.md           # -> "JDK 21 or newer"
grep -rniE "content-type|media type|text/plain|application/json" README.md   # -> no matches
```

---

## Step 10 — Verify the working solution end to end

**Intent.** Before the solution branch exists, prove the working state is genuinely green under the
gate and honours the JDK floor.

**Files.** None.

**Verification.**

```text
./gradlew clean test                       # -> BUILD SUCCESSFUL; three tests PASSED by name
git status --porcelain                     # -> empty apart from the files being authored (build/ is ignored)
```

Then the floor check — the build must accept the declared line **and newer**:

```text
java -version                              # 21 or newer, the JDK the creator has
JAVA_HOME=/path/to/a/newer/jdk ./gradlew test    # repeat with each newer JDK installed
```

Expected: on JDK 21 the gates pass; on every newer JDK installed (22, 23, 24, 25, …) they also pass —
no `toolchain` request and no `JavaLanguageVersion` pins the build to one JDK. If a newer JDK fails,
the failure is a real build defect: fix the build (never the JDK floor) and repeat. Sweep once for
absolute upper limits too:

```text
grep -rnE "<[0-9]|\[\"|<=|maxVersion|engines" build.gradle.kts settings.gradle.kts   # -> no version ceiling
```

---

## Step 11 — Commit the working solution and cut `case/solution-v1.0.0`

**Intent.** The solution is real before the defect exists: commit the green state, then branch from it.

**Files.** None modified; git operations only.

```text
git add -A
git commit -m "orders service: GET /orders serves the orders as JSON"
git branch case/solution-v1.0.0
```

**Verification.**

```text
git rev-parse case/solution-v1.0.0  # equals git rev-parse HEAD
git log --oneline -1 case/solution-v1.0.0   # -> the commit above
git checkout case/solution-v1.0.0 && ./gradlew test   # -> BUILD SUCCESSFUL, three tests PASSED
git checkout main
```

Expected: the branch exists at the working-solution commit and is green on its own.

---

## Step 12 — Introduce the defect on `main`

**Intent.** Realize the starter contract: one hand-written label that does not describe the body, and
no added test.

**Files.**

1. `src/main/kotlin/orders/OrdersServer.kt` — change **one line only**:
   `exchange.header("Content-Type", "application/json")` →
   `exchange.header("Content-Type", "text/plain")`. Leave `exchange.body(ORDERS_JSON)`,
   `registerOrders`, `main`, the port and the comment-free style untouched.
2. Delete `src/test/kotlin/orders/OrdersMediaTypeNamesJsonTest.kt` (and the extracted fixture file
   only if nothing else uses it — the seeded tests still do).
3. Do **not** touch `src/test/kotlin/orders/OrdersContentTypeTest.kt`, the build files,
   `.gitignore`, `README.md` or `.case/`.

```text
git commit -am "orders service: initial import"
```

**Verification.** The point of this step — the failing test must exist and fail for exactly the stated
reason:

```text
./gradlew test
```

Expected non-zero exit and this output, verbatim in substance — one failure, nothing skipped, no
compilation error:

```text
OrdersContentTypeTest > ordersBodyIsJsonArray() PASSED
OrdersContentTypeTest > ordersMediaTypeIsJson() FAILED
    expected: <application/json> but was: <text/plain>

2 tests completed, 1 failed
```

Record the exact rendered text on the first run and keep this spec's expected shape as the reference;
a second failure, a compile error, a skipped test or a *different* failure message is a defect of this
step, not of the case. Then the situation's own reproduction:

```text
./gradlew run &
curl -si localhost:7000/orders | head -3   # -> "HTTP/1.1 200 OK" + "Content-Type: text/plain"
curl -s  localhost:7000/orders             # -> the full ORDERS_JSON array, unchanged
```

---

## Step 13 — Prove the starter has no spoilers and `.case/` is intact

**Intent.** The starter must not hand the learner the answer, and the contract files must be identical
on both branches.

**Files.** None.

**Verification.**

```text
grep -rn "application/json" src/main/                # -> no matches (the correct label appears nowhere in the service)
grep -rniE "wrong|mismatch|fix|should be|content-type" src/main/ README.md   # -> no explanatory hint
ls src/test/kotlin/orders/                           # -> OrdersContentTypeTest.kt only (no added test file)
grep -rn "Ignore\|Disabled\|@Disabled" src/test/     # -> no matches
git diff --stat main case/solution-v1.0.0            # -> only OrdersServer.kt and the added test file
git diff main case/solution-v1.0.0 -- .case | wc -l  # -> 0
git diff main case/solution-v1.0.0 -- build.gradle.kts settings.gradle.kts .gitignore gradlew gradle/ README.md src/test/kotlin/orders/OrdersContentTypeTest.kt | wc -l   # -> 0
```

Expected: the correct label appears only in the seeded assertion (which is the acceptance criterion),
no prose explains the defect, exactly one test file ships, and the two branches differ only in the
header value plus the presence of the added test.

---

## Step 14 — Final verification pass, both terminal states

**Intent.** Close the loop: every gate passes on the solution branch; the starter fails exactly as the
contract states.

**Files.** None.

**Verification, solution branch.**

```text
git checkout case/solution-v1.0.0
./gradlew clean test          # gate: ./gradlew test
echo $?                       # -> 0
```

Expected: exit 0, and the per-test log names every test — `ordersBodyIsJsonArray() PASSED`,
`ordersMediaTypeIsJson() PASSED`, `ordersMediaTypeNamesJson() PASSED`. That is the rubric gate
`./gradlew test` meeting its passing condition ("exits 0 and every seeded test passes, including
`ordersMediaTypeIsJson`") and reaching the exemplary rung, because the run names a test the learner
added. Also confirm the label and body on this branch:

```text
./gradlew run &
curl -si localhost:7000/orders | head -3     # -> "Content-Type: application/json"
curl -s  localhost:7000/orders               # -> ORDERS_JSON, unchanged
```

**Verification, starter branch.**

```text
git checkout main
./gradlew clean test; echo $?                # -> non-zero
```

Expected: exactly one failing test named `ordersMediaTypeIsJson`, with
`expected: <application/json> but was: <text/plain>`; `ordersBodyIsJsonArray` passed; `2 tests
completed, 1 failed`; and `curl -si localhost:7000/orders` shows `Content-Type: text/plain` over the
intact array. `build_status: failing` and the single `failing_tests` entry are therefore both realized
with no collateral failures.

**Verification, branch inventory.**

```text
git branch -a
git rev-parse main                    # the starter state
git rev-parse case/solution-v1.0.0    # the solution state, different commit, stays local
```

The manifest declares learner submissions as a pull request from `solution` to `v1.0.0`, so a `v1.0.0`
ref must exist at the starter state; point it at `main` if the publication model needs it:

```text
git branch v1.0.0 main && git rev-parse v1.0.0   # equals git rev-parse main
```

Also confirm the tree is clean on both branches (`git status --porcelain` empty) — the `.gitignore`
from step 3 makes that the proof that no build output is committed.

---

## Step 15 — Hand back to Fito (required)

**Intent.** The `.case/` files must describe the now-real tree, and the case needs a fresh
attestation before publication.

**Files.** `.case/artifacts.yaml` and `.case/solution/notes.md` are refined here — **only** in this
hand-back step, in the Fito TUI, not by the source work. The source work itself modifies no `.case/`
file.

**Actions.** Back in the Fito TUI, on the case:

1. Refine `.case/artifacts.yaml` (currently `artifacts: []`) against the real tree — name the files the
   plan produced and their role: `src/main/kotlin/orders/OrdersServer.kt` (the endpoint whose
   declaration is the defect), `src/test/kotlin/orders/OrdersContentTypeTest.kt` (the seeded suite,
   acceptance criteria, uneditable), `build.gradle.kts` (the gate's declaration plus the per-test
   logging).
2. Refine `.case/solution/notes.md` against the tree — confirm the notes' "where the declaration
   lives" is the one `exchange.header(...)` call on the `/orders` route, that the seeded suite is two
   tests, and that the build logs each test by name (drop the notes' hedge if it is now a fact).
3. Re-run `/fito-case-generate --dir <case-dir>` for the fresh attestation.
4. Run `/fito-publish-case`.

**Verification.** After the regenerate, the contract still carries the names this plan builds to:

```text
grep -n "ordersMediaTypeIsJson" .case/starter_state/known_state.yaml
grep -n "\./gradlew test" .case/rubric.yaml
grep -c "artifacts: \[\]" .case/artifacts.yaml     # -> 0
```

Expected: the failing test name and the gate command are unchanged by the regenerate (the source did
not move the contract), and `artifacts.yaml` now names real paths. If the regenerate changed either
name, the source and the contract have diverged — surface it to `/fito-case-generate`, do not edit
`.case/` by hand.

---

## Contract trace — every entry to its counterpart

| contract entry | where it is realized |
|---|---|
| `starter_state/known_state.yaml` → `failing_tests: [ordersMediaTypeIsJson]` | steps 7 (the test exists, passing on the working state) and 12 (the label becomes `text/plain` so it fails) |
| `starter_state/known_state.yaml` → `build_status: failing` | step 12 verification (`./gradlew test` exits non-zero on `main` while compiling) |
| `starter_state/description.md` → "one test pins the body … and passes" | step 7 `ordersBodyIsJsonArray`; stays passing through step 12 |
| `starter_state/description.md` → "announces `text/plain` while the body is JSON" | step 12 header change; `curl` check in steps 12 and 14 |
| `starter_state/description.md` → "nothing else depends on that announcement" | step 6: single route, no client, no second consumer; step 13 diff shows one call site |
| `rubric.yaml` → `suite-green` command `./gradlew test` + passing condition | step 5 declares the gate (`test` task, wrapper); step 14 asserts exit 0 with every seeded test passing |
| `rubric.yaml` → `suite-green` exemplary ("a test the learner added") | step 5 per-test logging; step 8 added test; step 14 log names it |
| `rubric.yaml` → `media-type-declaration` (ai, no command) | step 6/12: the declared label is `application/json` with no parameter on the solution branch, body untouched |
| `task/deliverables.yaml` → code_change | step 12/14 diff: one header line changed, body identical |
| `task/deliverables.yaml` → tests_passing | step 14 solution-branch gate run |
| `task/constraints.md` → seeded tests may not be edited/removed/skipped | step 13 (no edit, no `@Ignore`, one test file on `main`) and step 13's diff of `OrdersContentTypeTest.kt` = 0 lines |
| `task/constraints.md` → body must not change | `ORDERS_JSON` identical on both branches; step 13 diff limited to the header line + added test |
| `task/constraints.md` → existing build runs the suite, no new framework | step 5 ships the wiring once; step 13 asserts build files identical across branches |
| `task/objective.md` → suite green, body is still the orders | step 14, both branches |
| `situation/01_intro.md` → service `orders`, port 7000, the curl line | step 6 (`HttpServer(7000)`, `GET /orders`), step 9 README, steps 12/14 curl |
| `solution.yaml` → `branch: case/solution-v1.0.0` | step 11 (created, stays local) |
| `solution/notes.md` → the declaration is written by hand and must name JSON | steps 6 and 12 (the same single `exchange.header(...)` call is the only difference) |
| `setup_instructions.md` → "install JDK 21 or newer" | step 5 (jvmTarget 21, no toolchain block), step 9 README, step 10 floor check |
| `manifest.yaml` → `submission.target_branch: v1.0.0` | step 14 branch inventory (`v1.0.0` at the starter state) |
| author requirement → per-test log for passed and failed events | step 5 `testLogging`/`outputs.upToDateWhen`; asserted in steps 7, 8, 10, 12, 14 |
| `artifacts.yaml` / `solution/notes.md` refinement | step 15 |

No starter entry or deliverable is left without a counterpart, and no `learner` tool is left without a
floor: **jdk 21** is the only learner-provided tool, and it is realized as a floor at its declared line
with no ceiling (step 5), verified on the minimum line and on newer ones (step 10). No step is needed
to lift a limit on it, and no learner tool is flagged as a gap.
