> Testing looks for mistakes before the users find them. Unit tests check one small piece, integration tests check that pieces work together, system tests check the whole product, and in acceptance testing the client decides if it’s what they wanted. When something breaks in production, first restore the service, then look for the cause.

## The four levels

Think of building a car.

1. **Unit test:** does this brake disc have the right size? One small part, tested alone.
2. **Integration test:** do the pedal, the pipe and the disc work together?
3. **System test:** drive the whole car on a test road.
4. **Acceptance test:** the customer drives it and says “yes, that’s what I ordered”.

::dia 360x232 The test pyramid: many unit tests at the bottom, fewer integration tests in the middle, few end-to-end tests at the top | Many small and fast ones, few big and slow ones.
box 120 10 120 48 | End to end | few | no
box 76 66 208 48 | Integration | some | on
box 26 122 308 48 | Unit | many, in milliseconds | ok
text 60 38 | slow | m
text 38 94 | … | m
text 180 196 | down: fast, cheap, exact | m
text 180 216 | up: slow, but close to reality | m
::

Why a pyramid? If a unit test fails, you know exactly which method is wrong. If an end-to-end test fails, you only know that *something* is wrong. So have many of the first and few of the last.

### A unit test

```java
@Test
void refusesAWithdrawalThatIsTooLarge() {
    // prepare
    Account account = new Account(300);

    // act and check
    assertThrows(IllegalStateException.class, () -> account.withdraw(500));
    assertEquals(300, account.getBalance());
}
```

Three parts: **arrange, act, assert**. The name says what should happen. And notice the last line: it also checks that nothing was changed.

If the class needs something slow, such as a database, a unit test uses a **mock**: a fake object that gives fixed answers. The library is called Mockito.

## Other words that interviewers use

| Pair | The difference |
|---|---|
| Black box / white box | Black: I test only from outside, without knowing the code. White: I know the code and test every branch |
| Verification / validation | “Are we building it right?” / “Are we building the right thing?” |
| Smoke / sanity | Smoke: does it start at all, do the most important things work? Sanity: a quick check of one part after a small change |
| Regression | Do the old functions still work after a change? |
| Retesting | The bug is said to be fixed. Is it really? |
| Load / stress | Load: with the expected number of users. Stress: more and more, until it breaks |
| Severity / priority | How bad is the bug? / How soon must it be fixed? |

A nice example for the last line: a wrong company name on the home page has *low* severity, because everything works, but *high* priority.

### Good test cases

Someone asks you to test a field for the age, 18 to 60. Don’t try every number.

- **Boundary values:** mistakes live at the edges. Test 17, 18, 60 and 61.
- **Equivalence classes:** take one from each group: 10 (too young), 35 (right), 80 (too old).
- **The strange ones:** empty, −5, “abc”, 25.5, 999999999999.

## When it breaks in production

This question comes up in real interviews: “The application crashes in production. What do you do?” They want to see if you stay calm and have an order.

::dia 360x300 Six steps: check the size, restore the service, find the cause in logs and recent changes, reproduce it, fix it with a test, write it down | First help the users. Then be a detective.
dot 24 28 | 1
text 48 26 | How big is it? | l
text 48 44 | everyone, or one user? tell the team | l m
dot 24 78 | 2
text 48 76 | Get it running again | l
text 48 94 | last version back, restart, switch a part off | l m
dot 24 128 | 3
text 48 126 | Find the cause | l
text 48 144 | logs, graphs, what has changed lately? | l m
dot 24 178 | 4
text 48 176 | Repeat it | l
text 48 194 | can I cause it in the test system? | l m
dot 24 228 | 5
text 48 226 | Fix it, and add a test | l
text 48 244 | the test must fail before and pass after | l m
dot 24 278 | 6
text 48 276 | Write it down | l
text 48 294 | what, why, how to prevent it. No blame | l m
line 24 40 24 66
line 24 90 24 116
line 24 140 24 166
line 24 190 24 216
line 24 240 24 266
::

Two details that make you sound experienced:

- **Look for the first error, not the last.** One failure causes a hundred others, and the log is full of them. The first one is the cause.
- **Ask “what has changed?”** Most failures come after a change: a new version, a setting, a certificate that expired, a sudden rise in traffic.

::mine
My project has about 240 automated tests. Unit tests check, for example, that each ID survives Base58 and back. **Contract tests** run the same checks against every version of an interface. Integration tests use real PostgreSQL, Redis and Kafka in Docker. And a failure test kills parts of the system while traffic is running.
::

::care
“I test my code by running it and looking” is an honest answer, but it isn’t enough for this job. Say that you write a test for each bug, so that it can never come back without being noticed.
::

::try Write the test cases
A shop has a field for a discount code. The code has exactly 8 characters, letters and digits, and it’s valid until a certain day. Each customer may use it once. Write at least eight test cases.
---
- **Normal:** a valid code gives the discount.
- **Boundaries of the length:** 7, 8 and 9 characters.
- **Boundaries of the date:** the last valid day, and the day after it.
- **Wrong characters:** `AB-12?XY`.
- **Empty,** and only spaces.
- **Small letters:** is `ab12cd34` the same as `AB12CD34`? The requirement doesn’t say it. **Ask.**
- **Used twice** by the same customer.
- **Two clicks at the same moment.** Does he get the discount twice?

The last two find the expensive bugs. And asking about unclear requirements is part of testing.
::

::recap
- Unit, integration, system, acceptance.
- Pyramid: many small ones, few big ones.
- Arrange, act, assert.
- Boundary values: test 17, 18, 60, 61.
- Verification: built right? Validation: the right thing?
- Production: size, restore, cause, repeat, fix with a test, write it down.
::

? b25* What are the levels of testing?
= Unit tests check one small piece. Integration tests check pieces working together. System tests check the whole application. In acceptance testing, the client checks that it does what they asked for.
**Unit test:** one class or method alone, without a database or a network. It takes milliseconds, so I can have hundreds. If it fails, I know exactly where the mistake is.

**Integration test:** several parts together, for example my repository with a real PostgreSQL. It finds mistakes at the connections: a wrong column name, a wrong format.

**System test:** the complete application in an environment like production, from the view of a user.

**Acceptance test:** the client or real users decide if it’s what they need. Alpha tests happen inside the company, beta tests with real users outside.

I want many unit tests and only a few tests of the whole system, because those are slow. That’s the test pyramid.

My project has unit tests and also integration tests with real PostgreSQL, Redis and Kafka.
+ What is regression testing? :: Running the old tests again after a change, to make sure that nothing else has broken. That’s why tests should be automatic.
+ What is a mock? :: A fake object that replaces a real one in a test, for example a mail sender that only remembers what it was told to send.
~ unit, integration, system, acceptance, pyramid
% 75

? b26* An application crashes in production. What do you do?
= First I check how many users are affected and get the service back, often by rolling back the last release. Then I look for the cause in the logs and in recent changes. I fix it, add a test, and write down what happened.
1. **How big is it?** Is it down for everyone or only for some users? I tell the team and the people who must know.
2. **Restore the service first.** If it began after a release, I go back to the last good version. Otherwise I restart it or switch off the broken part. The users don’t care about the cause. They want it to work.
3. **Find the cause.** I read the logs around the time of the crash and look for the *first* error, because the later ones are often only consequences. I check the graphs for memory, processor and traffic, and I ask what has changed.
4. **Repeat it** in a test environment.
5. **Fix it**, with a test that fails before the fix and passes after it.
6. **Write it down** without blaming anybody: what happened, why, and how we’ll notice it earlier next time.
+ What if you can’t find the cause? :: Then I add more logging and an alarm at the right places, so that I know more next time. And I ask a colleague early and don’t search alone for hours.
~ affected, roll back, logs, first error, what changed, reproduce, test
% 90

? d03 What is the difference between verification and validation?
= Verification asks: are we building the product right? Validation asks: are we building the right product?
**Verification** checks the work against the plan. Does the design fit the requirements? Does the code fit the design? Reviews and unit tests belong here. Often nothing has to run.

**Validation** checks the finished thing against the real need of the user. Acceptance tests belong here.

A product can pass the first and fail the second. The attendance app works exactly as written in the document, but teachers don’t use it, because marking a class takes five minutes. It was built right, but it wasn’t the right thing.
~ built right, right product, plan, user
% 45

? d04 What is the difference between severity and priority of a bug?
= Severity says how much harm the bug does. Priority says how soon it must be fixed. They’re often different.
A tester usually sets the severity, because it’s technical. The product owner sets the priority, because it’s about the business.

- **High severity, low priority:** the app crashes in a report that is used once a year, and it’s January.
- **Low severity, high priority:** the name of the company is spelled wrong on the home page. Nothing is broken, but it must be corrected today.
- **Both high:** nobody can log in.
~ harm, how soon, tester, product owner
% 40

? d05 How would you test a login page?
= I test the normal case first, then wrong input, the edges, security, and how it looks and feels.
**Normal:** a right user name and password lead to the start page.

**Wrong input:** a wrong password, an unknown user, empty fields, only spaces. The message must not say *which* part was wrong, because that helps an attacker.

**Edges:** a very long password, special characters, capital letters, spaces at the end.

**Security:** is it HTTPS? Is the password hidden? What happens after ten wrong attempts? Does `' OR '1'='1` break it? Can I use the back button after logging out?

**Use:** does the Enter key work? Does it work on a phone? Is there “forgot password”? What if the network is slow and I click twice?

I’d write the first three groups as automatic tests.
~ normal, wrong input, edges, security, automatic
% 75
