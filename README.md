# CPEN 221 Quiz 5 practice: coding questions

Runnable tests for the Q4 (programming) part of the five Quiz 5 mock quizzes.
The questions, the conceptual parts (Q1 to Q3), the model solutions and a
common-mistakes checklist for each problem are on the practice page:

**Practice page:** https://claude.ai/artifact/DAAKhLiAazXEvFdmTdwMyF

Quiz 5 covers L20 (shared memory, locks), L21 (concurrency guidelines) and
L23 (deadlock). These mocks are unofficial practice written from the slides;
they are not the real quiz.

## What you need

A JDK, version 17 or newer (`java -version` and `javac -version` should both
work in a terminal). Nothing else: no IntelliJ project, Gradle or Maven, so it
runs the same on everyone's computer.

## Run the tests

```
git clone https://github.com/swoodssakana-sys/cpen221-quiz5-practice.git
cd cpen221-quiz5-practice
```

| | Windows (Command Prompt or IntelliJ terminal) | macOS / Linux |
|---|---|---|
| test your code for mock 1 | `run 1` | `bash run.sh 1` |
| test the model solution | `run 1 --solution` | `bash run.sh 1 --solution` |

In PowerShell, type `.\run 1`.

Write your answer in the file under `mockN-*/src/` (for mock 1,
`mock1-safebank/src/SafeBank.java`), or write it on the practice page and
paste it in. Then run the tests. The script compiles your file together with
the hidden tests and prints PASS or FAIL for each test and a score.

| Mock | File you edit | Topic |
|---|---|---|
| 1 | `mock1-safebank/src/SafeBank.java` | per-account locks, deadlock-free transfer (lock ordering) |
| 2 | `mock2-tickets/src/TicketCounter.java` | AtomicInteger and compareAndSet loops, no locks |
| 3 | `mock3-scoreboard/src/ScoreBoard.java` | critical-section size: slow work outside the lock, retry if changed |
| 4 | `mock4-kitchen/src/Kitchen.java` | ReentrantLock, global lock order, tryLock with back-off, unlock in finally |
| 5 | `mock5-wordcounter/src/WordCounter.java` | lock striping, atomic multi-stripe operations |

## How the tests work

- Each test runs with a time limit. If it runs out, the harness asks the JVM
  whether threads are deadlocked and prints which thread waits for which lock.
- The "many threads" tests start 8 or more threads at the same moment and
  repeat hundreds of times, to make races likely to show up. Some tests also
  hold a lock from the test thread to check that your code locks the right
  objects.
- The "rules" lines scan your source for things the question forbids (for
  example `synchronized` in the AtomicInteger question), like the post-quiz
  rule check.
- **Passing is not proof.** A race that did not happen during one run goes
  unnoticed. Run each mock a few times, and read the checklist on the page.

The real quiz uses the PrairieLearn editor (Save & Grade) with no syntax
checks, so try writing your answer without an IDE first, then run the tests.

## Layout

```
common/TestKit.java        the test harness
mockN-*/src/               the starter files (edit these)
mockN-*/tests/             the hidden tests
mockN-*/solution/          the model solution
run.bat, run.sh            compile and run one mock
```
