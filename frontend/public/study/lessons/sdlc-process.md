> The software development life cycle is the path of a product from an idea to daily use: requirements, design, development, testing, deployment and maintenance. Waterfall goes this path once. Agile goes it again and again in small pieces, so feedback comes early.

## Why companies ask this

You write a program alone, and you know what you want. A service company builds software for a **client**, with twenty people, for a fixed price. If one person misunderstands the client at the start, the team builds the wrong thing for six months. The life cycle is there to find mistakes early, when they’re still cheap.

A mistake in the requirements that is found at once costs one conversation. The same mistake found after the release can cost weeks.

## The six phases, with one example

A college wants an app for attendance.

| Phase | The question | In the example | The result |
|---|---|---|---|
| 1. Requirements | What does the client really need? | Teachers mark attendance on the phone, parents get a message below 75 percent | A list of requirements |
| 2. Design | How will we build it? | Tables, screens, which services | Design documents |
| 3. Development | Write it | The app and the server | Code |
| 4. Testing | Does it do what it should? | What if two teachers mark the same class? | A test report |
| 5. Deployment | Bring it to the users | First one department, then all | A running system |
| 6. Maintenance | Keep it alive | Bugs, updates, a new report | New versions |

Requirements come in two kinds. **Functional**: what it does, such as “a teacher can correct a mistake”. **Non-functional**: how well it does it, such as “it opens in two seconds, also with 5,000 students”.

## Waterfall

One phase after another, like water that falls down steps. It can’t go back up.

**Good for** projects with clear, fixed requirements, such as software for a medical device with strict rules.

**The problem:** the client sees the result for the first time at the end. If something was misunderstood, it’s too late and expensive.

## Agile

Agile cuts the project into small pieces. Every two weeks or so, there’s a piece that really works. The client looks at it and says, “the button is good, but I need a filter”. The next piece takes that into account.

::dia 360x238 Waterfall has one long line with the client at the start and at the end. Agile has four short cycles and the client sees a result after each | The dots show when the client sees something that works.
text 6 20 | Waterfall | l
box 6 32 80 38 | require
box 90 32 80 38 | design
box 174 32 80 38 | code
box 258 32 62 38 | test
dot 340 51 | 1
text 6 112 | Agile | l
box 6 124 66 52 | a bit;of all | | on
dot 84 150 | 1
box 98 124 60 52 | again | | on
dot 170 150 | 2
box 184 124 60 52 | again | | on
dot 256 150 | 3
box 270 124 60 52 | again | | on
dot 344 150 | 4
text 180 206 | two weeks each | m
text 180 226 | a wrong idea costs two weeks, not a year | m
::

The Agile Manifesto in four short lines: people over processes, working software over thick documents, working with the client over arguing about the contract, reacting to change over following a plan. The right side also has value. The left side has more.

| | Waterfall | Agile |
|---|---|---|
| Requirements | Fixed at the start | May change |
| Delivery | Once, at the end | Every few weeks |
| The client | At the start and the end | All the time |
| Testing | A phase near the end | In every cycle |
| Risk | Seen late | Seen early |

## Scrum: the usual way to do Agile

::dia 360x212 The product backlog feeds sprint planning, then a two-week sprint with a daily meeting, then review and retrospective, and back to the backlog | One sprint. Then it starts again.
box 6 44 92 62 | Product;backlog | all wishes
arrow 98 75 121 75
box 124 44 92 62 | Sprint;planning | what now?
arrow 216 75 239 75
box 242 32 112 86 | Sprint | 2 weeks;daily stand-up | on
arrow 298 118 298 150
box 242 154 112 48 | Review | show it | ok
arrow 242 178 195 178
box 78 154 114 48 | Retrospective | how to improve
arrow 78 178 52 109
text 298 18 | 15 min a day | m
text 52 26 | sorted by value | m
::

**Three roles**

- **Product owner:** decides *what* is built and in which order. Speaks for the client.
- **Scrum master:** makes sure that the team can work. Removes obstacles. Isn’t the boss.
- **Developers:** decide *how* it’s built.

**The meetings**

- **Sprint planning:** which items do we take for the next two weeks?
- **Daily stand-up:** 15 minutes. What did I do, what will I do, what stops me?
- **Review:** show the result to the client.
- **Retrospective:** only the team. What went well, what will we change?

**Words you’ll hear at work:** a **user story** is a requirement from the user’s view: “As a parent, I want a message if my child is absent, so that I can react.” **Story points** say how much effort something is. The **velocity** is the number of points that the team finishes per sprint. The **definition of done** says when something is really finished: tested, reviewed, documented.

**Kanban** is another agile method. There are no sprints. Cards move over a board, from “to do” to “doing” to “done”, and there’s a limit on how many may be in “doing”. It fits support teams well.

## Git, because every team uses it

- `git clone` copies a repository. `git commit` saves a step on your computer. `git push` sends it to the server.
- A **branch** is your own line of work. You don’t disturb anyone.
- A **pull request** asks: “please look at my changes”. After a **code review**, it’s merged.
- `git fetch` only downloads what’s new. `git pull` is `fetch` plus `merge`.
- A **merge conflict** happens when two people changed the same lines. Git doesn’t guess. You decide which version is right.
- **Merge or rebase?** Merge keeps the history as it was. Rebase puts your commits on top, so that the history is a straight line. Never rebase a branch that others are using.

::care
“Agile means no documents and no plan” is wrong. In Agile you plan every two weeks. It’s *more* planning, only in smaller steps.
::

::try Who, or in which meeting?
Name the role or the Scrum meeting.

1. “The export is more important than the new logo.”
2. “The test server has been down for two days. I’ll talk to the other department.”
3. “We’ll use Redis for this.”
4. The client sees the new filter for the first time.
5. “Let’s make our pull requests smaller from now on.”
6. “I’m stuck on the login and need help.”
---
1. **Product owner.** He or she decides what comes first.
2. **Scrum master.** Removes obstacles.
3. **Developers.** They decide how it’s built.
4. **Review.** It’s about the product.
5. **Retrospective.** It’s about the way of working.
6. **Daily stand-up.** The third question: what stops me?
::

::recap
- Requirements, design, development, testing, deployment, maintenance.
- Waterfall: once, in order. Agile: small cycles with feedback.
- Scrum: product owner (what), scrum master (helps), developers (how).
- Planning, daily, review, retrospective.
- Functional: what it does. Non-functional: how well.
- Git: branch, commit, push, pull request, review, merge.
::

? b23* What is SDLC? What is the difference between Waterfall and Agile?
= SDLC is the path of a software product: requirements, design, development, testing, deployment and maintenance. Waterfall does the phases once, in order. Agile works in short cycles, so feedback comes early and the plan can change.
The software development life cycle gives a project a clear structure, so that mistakes are found early.

1. **Requirements:** understand what the client needs.
2. **Design:** decide on the architecture, the database and the screens.
3. **Development:** write the code.
4. **Testing:** check it against the requirements.
5. **Deployment:** bring it to the users.
6. **Maintenance:** fix bugs and add improvements.

In **Waterfall**, each phase must be finished before the next one starts. It’s good if everything is known and fixed. The risk is that the client sees the result only at the end.

In **Agile**, the team does a small part of everything in each cycle of about two weeks. The client sees working software early and can change direction. A wrong idea costs two weeks and not a year.

For most business software I’d choose Agile, because requirements nearly always change.
+ When is Waterfall the better choice? :: When the requirements are fixed and there are strict rules, for example in medical devices or some government projects.
+ What are functional and non-functional requirements? :: Functional ones say what the system does, such as “create a link”. Non-functional ones say how well, such as “a redirect takes less than 20 milliseconds”.
~ requirements, design, testing, deployment, maintenance, feedback, cycles
% 90

? b24* How does Scrum work?
= The team works in sprints of about two weeks. The product owner orders the backlog, and the scrum master removes blockers. There’s sprint planning, a short daily stand-up, a review of the result and a retrospective.
All wishes are in the **product backlog**, sorted by value. The **product owner** is responsible for it.

At the **sprint planning**, the team takes as many items as it can finish in one sprint. During the sprint there’s a **daily stand-up** of 15 minutes: what did I do, what will I do, what stops me.

At the end there are two meetings. In the **review**, the team shows the working result to the client and gets feedback. In the **retrospective**, the team talks about how it worked and what it wants to improve.

There are three roles. The product owner decides what is built. The scrum master helps the team and removes obstacles. The developers decide how to build it.
+ What is a user story? :: A requirement from the user’s view: “As a parent, I want a message when my child is absent, so that I can react.”
+ What if a story isn’t finished at the end of the sprint? :: It goes back to the backlog, and the product owner decides again. The sprint isn’t extended.
~ sprint, backlog, product owner, scrum master, stand-up, retrospective
% 75

? d01 What is a merge conflict, and how do you solve it?
= It happens when two branches changed the same lines. Git can’t decide which version is right, so I must do it.
Git can combine most changes by itself. If my colleague changed line 10 and I changed line 50, there’s no problem. If both of us changed line 10, Git stops and marks the place in the file with both versions.

I open the file and read both. If I don’t understand the other change, I ask my colleague. Then I write the right version, remove the marks, run the tests, and commit.

I can avoid many conflicts with small changes, by merging often, and by talking about who works on what.
+ What is the difference between merge and rebase? :: Merge joins two branches with an extra commit and keeps the history. Rebase moves my commits to the end of the other branch, so the history is a straight line. I don’t rebase a branch that others use.
+ What is the difference between fetch and pull? :: Fetch only downloads the new commits. Pull downloads and merges them.
~ same lines, both versions, decide, run the tests
% 60

? d02 What is the difference between functional and non-functional requirements?
= Functional requirements say what the system does. Non-functional requirements say how well it does it: speed, security, availability.
In my project, “a user can create a short link” and “a click is counted” are **functional**.

“A redirect takes less than 20 milliseconds”, “redirects still work when Redis is down”, and “one client can create only ten links per minute” are **non-functional**. They decided most of my design. Without them, one server and one table would be enough.

Clients often forget to mention them. So it’s a good habit to ask: How many users? How fast? What happens if it fails?
~ what, how well, speed, security, availability
% 50
