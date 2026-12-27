> A large language model has learned from huge amounts of text to predict the next token. That’s how it writes. It doesn’t look things up, so it can sound sure and be wrong, which is called a hallucination. RAG gives it real documents to answer from, and an agent lets it use tools step by step.

## The words, from big to small

::dia 360x258 Circles inside circles: AI contains machine learning, which contains deep learning, which contains generative AI with large language models | Each one is a part of the one around it.
box 6 6 348 244 | |
text 180 28 | Artificial intelligence
text 180 46 | machines do tasks that need intelligence | m
box 34 58 292 184 | |
text 180 80 | Machine learning
text 180 98 | learns rules from data | m
box 62 110 236 124 | | | on
text 180 132 | Deep learning
text 180 150 | networks with many layers | m
box 92 162 176 62 | Generative AI, LLMs | creates text, images, code | ok
::

- **AI** is the goal. A chess program with fixed rules is AI too.
- **Machine learning** is one way to get there. You don’t write the rule. You show a thousand spam mails and a thousand good ones, and the program finds the rule by itself.
- **Deep learning** uses neural networks with many layers. It’s good with images, sound and language.
- **Generative AI** creates something new. A large language model, **LLM**, is generative AI for text.

### Three ways of learning

| | How | Example |
|---|---|---|
| Supervised | With the right answers | “This mail is spam, this one isn’t” |
| Unsupervised | Without answers, it finds groups | Which customers are similar? |
| Reinforcement | By trying, with reward and punishment | A robot learns to walk |

**Overfitting** is a word you should know. The model has learned its examples by heart and fails with new ones, like a student who memorises last year’s paper. You notice it because it’s perfect on the training data and bad on new data.

## How an LLM writes

It does one thing, again and again: **predict the next token**. A token is a piece of text, often a part of a word. In English, 100 tokens are about 75 words.

You write “The capital of France is”. The model calculates a probability for every possible next token. “Paris” gets 97 percent. It writes “Paris” and starts again with the longer text.

Four words that belong to it:

- **Context window:** how much text it can look at at once. What’s outside doesn’t exist for it.
- **Temperature:** how adventurous it is. At 0 it nearly always takes the most likely token, which is good for code. Higher values make it more varied.
- **Prompt:** your input.
- **Transformer:** the kind of network behind it. Its trick is **attention**. For each word, it calculates which other words matter. In “The cat didn’t drink the milk because *it* was sour”, attention connects “it” with “milk”.

## Why it invents things

The model was trained to write text that is **likely**, not text that is **true**. If you ask for a book about a rare topic, it writes a title that *looks* like such a book. It has no feeling of “I don’t know this”. That’s a **hallucination**.

What helps:

1. Give it the facts in the prompt, or use RAG.
2. Ask for sources, and check them.
3. Allow it to say “I don’t know”.
4. Test the result. Code can be run.

## RAG: an exam with open books

**RAG** means retrieval-augmented generation. Without it, the model answers from memory. With it, the model may look into the books first.

A company wants a chatbot for its 10,000 internal documents. The model has never seen them.

::dia 360x330 Documents are cut into chunks, turned into embeddings and stored in a vector index. A question is embedded too, the closest chunks are found and given to the LLM, which answers with sources | Left once, in advance. Right for each question.
text 88 16 | In advance
text 272 16 | For each question
box 14 28 148 42 | documents | 10,000 files
arrow 88 70 88 92
box 14 96 148 42 | cut into chunks | a few paragraphs
arrow 88 138 88 160
box 14 164 148 42 | embeddings | meaning as numbers | on
arrow 88 206 88 228
box 14 232 148 42 | vector index | | on
box 198 28 148 42 | question
arrow 272 70 272 92
box 198 96 148 42 | embedding | on the same map | on
arrow 236 138 150 229 | 
text 238 186 | find the closest | m l
arrow 162 253 195 253
box 198 232 148 42 | LLM | question + chunks | ok
arrow 272 274 272 296
text 272 316 | answer with sources
::

An **embedding** turns a text into a long list of numbers that describes its meaning. Texts with a similar meaning get similar numbers. “How do I get my money back?” is close to “refund policy”, although they share no word.

### “Which data structure for millions of documents?”

This was asked in a real interview. Comparing the question with every document would be O(n), and with millions that’s too slow. You use a **vector index**, for example **HNSW**. It’s a graph in which similar points are connected, on several levels. The search starts at the top with big jumps and gets finer on the way down, like a trip: first the motorway, then the main road, then the street. It finds *nearly always* the closest ones, in a few milliseconds. The word for this is **approximate nearest neighbour**.

If the question had been about exact words, the answer would be different: an **inverted index**. For each word it lists the documents that contain it. Search engines work like that.

### RAG or fine-tuning?

**Fine-tuning** means to train a model further with your own examples. It changes *how* it answers: style, format, a special skill. RAG changes *what it knows* right now. For facts that change, take RAG. You only replace a document, and you can show the source.

## Agents

A chatbot answers. An **agent** acts. It gets a goal, chooses a tool, looks at the result, and decides on the next step, until it’s finished.

Example: “Find out why the build fails and fix it.” The agent reads the log, opens the file, changes a line, runs the tests, sees another error, and tries again.

It needs limits: which tools it may use, how many steps, and for which actions a person must say yes.

::care
Don’t say “the AI knows” or “the AI thinks”. Say “the model predicts” or “the model was trained on”. It shows that you understand the machine behind the magic.
::

::try Which tool fits?
Choose: RAG, fine-tuning, an agent, a small classifier, or no AI at all.

1. A chatbot must answer from the HR handbook, which changes every month.
2. Every answer should have exactly the style of your company, and prompts alone aren’t enough.
3. Read a bug report, look into the code, write a fix and run the tests.
4. Sort a million mails into “spam” and “not spam”.
5. Add up the amounts of all invoices.
---
1. **RAG.** The facts change, so you only replace the document.
2. **Fine-tuning.** It’s about *how* the model answers and not about new facts.
3. **An agent.** Many steps with tools, and the next step depends on the last result.
4. **A small classifier,** trained with marked examples. It’s much cheaper and faster than an LLM.
5. **No AI.** Normal code or one line of SQL is exact. A language model can make mistakes in calculations.

Number 5 is the most important one. Knowing when *not* to use AI shows good judgement.
::

::recap
- AI contains machine learning, which contains deep learning, which contains LLMs.
- An LLM predicts the next token.
- Hallucination: likely, but not true.
- RAG: find documents first, then answer from them.
- Embedding: meaning as numbers. Vector index: finds the closest quickly.
- Agent: goal, tool, result, next step. With limits.
::

? b28* What is the difference between AI, machine learning and generative AI?
= AI is the wide goal of making machines do intelligent tasks. Machine learning is one way to do it: learning patterns from data. Generative AI is a kind of machine learning that creates new text, images or code.
**AI** is the biggest word. Even a chess program with fixed rules belongs to it.

**Machine learning** means that nobody writes the rules. The program finds them in examples. For a spam filter, I show it thousands of mails that are marked as spam or not, and it learns the difference.

**Deep learning** is machine learning with neural networks that have many layers. It works well for images, speech and language.

**Generative AI** goes one step further. It doesn’t only decide “spam or not”. It creates something new: text, pictures, code. Large language models belong here.
+ What is the difference between supervised and unsupervised learning? :: Supervised learning gets the right answers with the examples. Unsupervised learning gets only the data and finds groups by itself.
+ What is overfitting? :: The model has learned the training data by heart. It’s perfect there and bad with new data. More data, a simpler model, or stopping earlier can help.
~ goal, patterns, data, creates, neural network
% 60

? b29* What is an LLM? What is a hallucination?
= A large language model learned from huge amounts of text, and it writes by predicting the next token. A hallucination is an answer that sounds sure but is wrong. It’s reduced by giving the model real sources and by checking the result.
An LLM is a very large neural network, usually a transformer. It was trained on an enormous amount of text. When I give it a prompt, it calculates which token is most likely to come next, adds it, and repeats this.

That explains the hallucination. The model writes what is *likely*, and not what is *true*. If it doesn’t know something, it still writes a sentence that sounds right. It may invent a book, a law or a function that doesn’t exist.

I reduce it in several ways. I put the facts into the prompt. I use RAG, so that it answers from real documents. I ask for sources and check them. And I allow it to say “I don’t know”. With code it’s easier, because I can run it.
+ What is a token? :: A piece of text, often a part of a word. Models count and calculate in tokens. 100 tokens are about 75 English words.
+ What is the context window? :: The amount of text that the model can look at in one go. What doesn’t fit is unknown to it.
~ predicts, next token, likely, sources, check
% 75

? b30* What is RAG? Which data structure would you use to search millions of documents?
= RAG means retrieval-augmented generation. The system first finds the relevant documents and gives them to the model to answer from. For millions of documents I’d store embeddings and search them with a vector index such as HNSW.
The model doesn’t know the internal documents of a company, and training it again for each change would be expensive. With RAG, it gets the right pages together with the question. It’s like an exam with open books.

**In advance**, I cut the documents into small chunks. For each chunk I calculate an embedding, a list of numbers that describes the meaning. I store them in a vector index.

**For each question**, I calculate its embedding too, find the closest chunks, and put them into the prompt. The model answers from them and can name the source.

Comparing with every chunk would be O(n), which is too slow for millions. A vector index such as **HNSW** is a graph with several levels. It finds nearly the best matches after looking at only a few points. It’s approximate, and that’s fine here.

If I needed exact words, I’d use an inverted index, as search engines do. Many systems combine both.
+ When would you use fine-tuning instead? :: To change the style or teach a special format. For facts that change, RAG is better, because I only replace a document.
+ What can go wrong with RAG? :: The search finds the wrong chunks. Then even a good model gives a bad answer. So I’d test the search separately.
~ retrieval, chunks, embeddings, vector index, HNSW, sources
% 90

? b32* What is an AI agent?
= A program in which a language model decides the next step, uses tools such as search or code, looks at the result, and repeats this until the task is done. It needs limits on what it may do.
A chatbot gives one answer. An agent gets a goal and works in a loop: think, act, look, think again.

For example: “Find out why the test fails, and fix it.” The agent reads the error, opens the file, changes the code, and runs the test again. If it still fails, it tries another way.

Agents are useful for tasks with many steps. But they can also do harm, because they act. So I’d set limits. It gets only the tools it needs. It may take only a certain number of steps. For dangerous actions, such as deleting data or sending mail, a person must agree. And I keep a log of what it did.
+ What is the difference between an agent and a normal program? :: In a normal program, I write the order of the steps. In an agent, the model chooses it at run time. So it’s more flexible, but less predictable.
~ goal, tools, loop, limits, a person agrees
% 60
