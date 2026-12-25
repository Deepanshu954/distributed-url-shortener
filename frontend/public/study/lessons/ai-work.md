> I use AI like a fast junior colleague. I explain the task clearly, I let it work in small steps, and I check everything it gives me. I’m responsible for the code that I commit, no matter who wrote it. AI changes the job of a developer: less typing, more understanding, designing and checking.

## Why companies care

Some companies now include an AI-assisted coding task in the interview. They don’t test if you can use a chatbot. They test if you **stay in control** of it. In the interview, the same idea comes back as a question.

## A prompt is a work order

Imagine that you give a task to a new colleague who knows a lot but knows nothing about your project. “Fix the bug” isn’t enough.

| Part | The question it answers | Example |
|---|---|---|
| Role | As whom should it think? | You’re a senior Java developer |
| Context | What’s the situation? | A Spring Boot service creates short links. POST returns 500 if the URL is empty |
| Task | What exactly should it do? | Find the cause and fix it |
| Limits | What must it not do? | Change only `UrlValidator`. No new libraries |
| Output | What should come back? | First the cause in two sentences, then the changed method, then one test |

Compare the results. “Fix the bug” gives you two hundred lines that change five files. The second one gives you ten lines that you can check.

### Three techniques with names

- **Zero-shot:** you just ask.
- **Few-shot:** you show two or three examples of what you want. The model copies the pattern.
- **Chain of thought:** you ask it to think step by step before it answers. It helps with difficult tasks.

## How to work with it: six steps

::dia 360x262 A loop: understand, explain the plan, ask for one small step, read it, run it, and go on or back | The steps in blue are yours. Nobody can do them for you.
box 8 8 160 46 | 1. Understand | read the code yourself | on
arrow 168 31 189 31
box 192 8 160 46 | 2. Ask for a plan | not for code yet
arrow 272 54 272 78
box 192 82 160 46 | 3. One small step | “change only this”
arrow 192 105 171 105
box 8 82 160 46 | 4. Read every line | can I explain it? | on
arrow 88 128 88 152
box 8 156 160 46 | 5. Run and break it | tests, strange input | on
arrow 168 179 189 179
box 192 156 160 46 | 6. Keep it | commit | ok
arrow 40 156 40 131
text 180 230 | if something is wrong, go back one step | m
text 180 250 | and say exactly what is wrong | m
::

Small steps are the secret. If you ask for the whole feature at once, you get so much code that you won’t read it properly.

## How to check code from an AI

A list that you can say aloud:

1. **Can I explain each line?** If not, I ask or look it up. If I still can’t, I don’t use it.
2. **Does it do what was asked, and only that?** AI likes to change more than you want.
3. **Do the functions really exist?** It sometimes invents methods or libraries.
4. **What about the edges?** Empty, null, very large, two at the same time.
5. **Is it safe?** No password in the code, no SQL built from user input.
6. **Do the tests pass, and do they test the right thing?** A test written by the same AI can contain the same mistake.

::care
Never put secrets or client data into a public AI tool: no passwords, no customer names, no internal code. At a service company, this could break a contract. If you mention it without being asked, it shows that you’re ready for real work.
::

## “Will AI take our jobs?”

They ask this to see how you think. Both extremes are bad: “AI will replace everybody” and “AI can’t do anything”.

A balanced view has three parts. **What becomes less:** typing standard code, simple tests, looking up syntax. **What stays:** understanding what the client really needs, deciding between two designs, taking responsibility, finding a strange bug. **What’s new:** guiding the tools and checking their work.

A comparison helps. When calculators came, nobody needed people to add long columns any more. But accountants didn’t disappear. They do more important things now.

And say what *you* do about it: you learn the foundations well, because without them you can’t judge the answers. That is exactly what you’re doing right now.

::try Repair this prompt
“My login doesn’t work, fix it!!” Write a better one with the five parts. Invent the details.
---
One possible answer:

**Role:** You’re a senior Java developer.

**Context:** A Spring Boot app with Spring Security. `POST /login` returns 401, although the password is right. It worked until I changed the password encoder from MD5 to bcrypt yesterday. Here is the config class, and here is the log.

**Task:** Explain why the login fails for old users, and suggest a repair.

**Limits:** Don’t change the database table. No new libraries. Old users mustn’t have to reset their password.

**Output:** First the cause in two sentences. Then the changed method. Then one test for an old user and one for a new one.

The most valuable sentence is “It worked until I changed …”. The person who asks the question usually knows the most important hint already.
::

::recap
- A good prompt: role, context, task, limits, output.
- Few-shot: show examples. Chain of thought: let it think first.
- Small steps, and read every line.
- I’m responsible for what I commit.
- No secrets and no client data in public tools.
- Jobs: less typing, more understanding and checking.
::

? b31* How do you check code that AI wrote?
= I read it line by line and ask whether I can explain it. I run the tests, then try edge cases. I also check that it didn’t change anything I hadn’t asked for. If I can’t explain a part, I don’t keep it.
I treat it like the code of a new colleague. It may be good, but I’m responsible for it.

1. **Read.** Can I explain each line? If something is unclear, I ask or look it up.
2. **Compare with the task.** Does it do what I asked, and nothing more? AI tools often change things that I didn’t mention.
3. **Check that it’s real.** Sometimes a method or a library is invented.
4. **Run it.** First the existing tests, then the strange cases: empty input, null, very large values, two requests at the same time.
5. **Look at safety.** No secrets in the code, no SQL put together from user input.

To make this possible, I ask for small steps. Ten lines can be checked properly. Five hundred can’t.
~ explain each line, edge cases, tests, not asked for, responsible
% 75

? h15* What will AI do to software jobs?
= It will take over a lot of the typing and routine work, but not the responsibility. Developers will spend more time on understanding the problem, designing, and checking. So strong foundations become more important.
I think the job will change more than it will disappear.

AI is already good at standard code, simple tests and explanations. So a developer who only types what someone else has designed will have less to do.

But somebody has to understand what the client really needs. Somebody has to choose between two solutions and know the price of each. And somebody must notice when the answer of the AI looks good but is wrong. For that you need the foundations.

So I use these tools every day, and I also learn what is behind them.
+ Would you hire a developer who uses AI for everything? :: Yes, if he can explain the result and takes responsibility for it.
~ routine, understand, design, check, foundations, responsibility
% 60

? a01* What makes a good prompt?
= It has five parts: role, context, task, limits and the form of the output. Like a good work order for a colleague who doesn’t know the project.
“Fix the bug” forces the model to guess. A good prompt takes the guessing away.

- **Role:** “You’re a senior Java developer.”
- **Context:** what the system does, what happens now, and what should happen. The error message belongs here.
- **Task:** one clear thing.
- **Limits:** what must not change, which libraries are allowed.
- **Output:** first the cause in two sentences, then only the changed method, then a test.

For difficult tasks, I first ask for a plan and not for code. If the plan is wrong, I notice it early. If I want a certain style, I add an example or two. This is called few-shot prompting.

And if the answer isn’t good, I don’t just write “try again”. I say what exactly is wrong.
~ role, context, task, limits, output, example
% 60

? a02 What should you not share with an AI tool?
= Passwords and keys, personal data, and confidential code or documents of the company or the client, unless the company has approved the tool for this.
What I type into a public tool leaves the company. It may be stored, and I can’t take it back.

So I never share passwords, API keys, customer names, health data or internal documents. If I need help with a real problem, I make a small example with invented data that shows the same mistake.

Many companies have their own approved tools with a contract that protects the data. At a new job I’d ask first which tools are allowed and what the rules are.

This matters even more in a service company, because the data often belongs to the client.
~ passwords, personal data, client, approved tool, example
% 45
