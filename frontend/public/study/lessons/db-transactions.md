> A transaction is a group of changes that belong together. ACID is its promise: all or nothing, the rules always hold, transactions don’t disturb each other, and saved data stays saved. The isolation level decides how strictly transactions are kept apart.

## All or nothing, seen live

Asha sends 500 to Ravi. That’s two updates. Watch what happens when the second one fails.

```sql run
CREATE TEMP TABLE account (
    name    TEXT PRIMARY KEY,
    balance INT CHECK (balance >= 0)
);
INSERT INTO account VALUES ('Asha', 300), ('Ravi', 100);

BEGIN;
UPDATE account SET balance = balance + 500 WHERE name = 'Ravi';
UPDATE account SET balance = balance - 500 WHERE name = 'Asha';
ROLLBACK;

SELECT * FROM account;
```
```out
ERROR:  new row for relation "account" violates check constraint "account_balance_check"
DETAIL:  Failing row contains (Asha, -200).
 name | balance
------+---------
 Asha |     300
 Ravi |     100
```

Ravi’s update worked. Asha’s failed, because her balance would be negative. After the rollback, both accounts are as before. Without a transaction, Ravi would now be richer by 500 rupees that came from nowhere.

- `BEGIN` opens the transaction.
- `COMMIT` saves everything for ever.
- `ROLLBACK` undoes everything since `BEGIN`.

## ACID

| Letter | Promise | In the bank |
|---|---|---|
| **A**tomicity | All steps or none | Money never leaves one account without arriving on the other |
| **C**onsistency | The rules of the database hold before and after | No balance is below zero |
| **I**solation | Transactions running at the same time don’t see each other’s half-finished work | Nobody sees the moment when the money is “in the air” |
| **D**urability | After COMMIT, the data survives a crash | A power cut doesn’t undo the transfer |

How does a database keep the **D**? Before it changes the real table, it writes the change into a log on the disk, the **write-ahead log**. After a crash it reads the log and repeats what was missing.

## Isolation: how much may they see of each other?

If transactions ran one after another, there would be no problem, but it would be slow. So they run at the same time, and three strange things can happen.

::dia 360x222 Dirty read: transaction B reads a value that A has not committed, and A rolls back, so B worked with a value that never existed | A dirty read. B used a number that never really existed.
text 88 16 | Transaction A
text 272 16 | Transaction B
box 14 28 148 34 | balance = 0
box 198 74 148 34 | reads 0 | | no
box 14 120 148 34 | ROLLBACK
box 198 166 148 34 | works with 0 | | no
arrow 162 45 196 88
arrow 88 62 88 117
arrow 272 108 272 163
::

- **Dirty read:** you read a value that another transaction hasn’t committed yet. It may be undone.
- **Non-repeatable read:** you read the same row twice and get different values, because someone committed a change in between.
- **Phantom read:** you run the same search twice, and the second time there are new rows.

The four **isolation levels** decide which of them can happen:

| Level | Dirty read | Non-repeatable read | Phantom |
|---|---|---|---|
| Read uncommitted | possible | possible | possible |
| Read committed | no | possible | possible |
| Repeatable read | no | no | possible |
| Serializable | no | no | no |

From top to bottom it gets safer and slower. PostgreSQL and Oracle use **read committed** by default, and MySQL (InnoDB) uses **repeatable read**.

This table is the rule of the SQL standard. Real databases may be stricter. PostgreSQL never allows dirty reads, and its repeatable read also stops phantoms.

## Locks, and the lost update

Two people book the last seat at the same moment. Both read “1 seat left”, both write “0 left”. One seat was sold twice. This is a **lost update**, and there are two ways to stop it.

**Pessimistic locking:** expect trouble. Lock the row when you read it: `SELECT … FOR UPDATE`. The other one waits.

**Optimistic locking:** hope for the best. Each row has a version number. When you save, you say: `UPDATE … WHERE id = 7 AND version = 3`. If someone was faster, no row matches, and you try again.

Optimistic is better when conflicts are rare. Pessimistic is better when many people really want the same row.

Often there’s an even simpler way: one single statement. `UPDATE seats SET left = left - 1 WHERE id = 7 AND left > 0`. The database does it in one step.

::mine
Counting a click is a small transaction: insert the event ID and add one to the counter. Both or neither. And the counter changes with `clicks = clicks + 1` in one statement, so no update can be lost.
::

::care
“Consistency” has two meanings. In ACID it means that the rules of the database hold, such as “no negative balance”. In distributed systems (the CAP theorem) it means that all copies show the same value. Say which one you mean.
::

::try Which problem is it?
Give each story its name, and say which isolation level is the weakest that prevents 1, 2 and 3.

1. A report adds up all accounts. It includes a transfer that is undone one second later.
2. You read a price: 100. You read it again in the same transaction: 120.
3. You count the free rooms: 3. You count again: 4, because somebody has added a room.
4. Two sellers read “10 in stock”. Both sell one, and both write 9.
---
1. **Dirty read.** Read committed prevents it.
2. **Non-repeatable read.** Repeatable read prevents it.
3. **Phantom read.** By the standard, only serializable prevents it.
4. **Lost update.** Use `stock = stock - 1` in one statement, a lock with `FOR UPDATE`, or a version number.

A way to remember 2 and 3: in 2, the **same row** has changed. In 3, there is a **new row**.
::

::recap
- Transaction: BEGIN, then COMMIT or ROLLBACK.
- ACID: all or nothing, rules hold, no disturbing, survives a crash.
- Dirty read, non-repeatable read, phantom.
- Read uncommitted, read committed, repeatable read, serializable.
- Lost update: lock the row, use a version number, or use one single UPDATE.
::

? b02* What is ACID? Explain with an example.
= ACID stands for atomicity, consistency, isolation and durability, the four promises of a transaction. In a bank transfer: both accounts change or none, the rules hold, nobody sees the half-finished state, and a crash doesn’t lose it.
I’ll use a transfer of 500 rupees from Asha to Ravi.

- **Atomicity:** taking the money and adding it are one unit. If the second step fails, the first is undone.
- **Consistency:** the rules of the database hold before and after. If a balance must not be negative, a transfer that breaks this rule is refused.
- **Isolation:** while the transfer is running, no other transaction sees that the money has left Asha but hasn’t reached Ravi.
- **Durability:** after the commit, the transfer is saved. Even if the power goes off one second later, it’s still there after the restart.

My project uses this for counting. The event ID and the click are saved in one transaction. So a click is counted once, even if the app crashes in the middle.
+ How does a database guarantee durability? :: It writes each change into a log on the disk before it changes the table. After a crash it reads the log again. This is the write-ahead log.
+ Do NoSQL databases have ACID? :: Many have it only for one document or one key. Some, such as MongoDB, now have transactions over several documents too.
~ all or nothing, rules, isolation, commit, crash
% 90

? b09* What are isolation levels?
= They set how much one transaction can see of another one that is running at the same time. From weak to strong: read uncommitted, read committed, repeatable read and serializable.
Three problems can happen when transactions run at the same time.

- **Dirty read:** I read data that hasn’t been committed.
- **Non-repeatable read:** I read a row twice and get different values.
- **Phantom read:** I repeat a search and find new rows.

**Read uncommitted** allows all three. **Read committed** stops dirty reads. **Repeatable read** also makes sure that a row I’ve read stays the same for me. **Serializable** behaves as if the transactions ran one after another.

A stronger level is safer, but there is more waiting, or transactions fail and must be repeated. So I take the default and choose a stronger one only where it’s necessary.

The default in PostgreSQL is read committed. In MySQL it is repeatable read.
+ When would you use serializable? :: For rules that need several rows, such as “at least one doctor must always be on duty”. Then I must be ready to repeat a transaction that fails.
~ dirty read, non-repeatable read, phantom, read committed, serializable
% 90

? q21* What is the difference between optimistic and pessimistic locking?
= Pessimistic locking locks the row when I read it, so others must wait. Optimistic locking doesn’t lock. It checks a version number when saving, and tries again if someone else was faster.
**Pessimistic:** `SELECT ... FOR UPDATE` locks the row until my transaction ends. It’s safe, but others stand in a queue, and two transactions can block each other. I use it when many people really want the same row, for example the last seats of a concert.

**Optimistic:** each row has a version. I read version 3 and later save with `WHERE id = 7 AND version = 3`. If someone else has changed it, the version is now 4, no row is updated, and I know that I must read again. In JPA, the annotation `@Version` does this for me.

Optimistic is faster when conflicts are rare, because nobody waits.
~ lock, wait, version number, try again
% 60

? q22 What do COMMIT, ROLLBACK and SAVEPOINT do?
= COMMIT saves all changes of a transaction for ever. ROLLBACK undoes them. A SAVEPOINT is a mark inside a transaction to which I can go back.
A transaction starts with `BEGIN`. After that, my changes are visible only to me. `COMMIT` makes them permanent and visible to all. `ROLLBACK` removes everything since `BEGIN`.

With `SAVEPOINT step1` I set a mark. If something later goes wrong, `ROLLBACK TO step1` undoes only the part after the mark. The transaction goes on, and I can still commit the first part.

If I don’t write `BEGIN`, most databases treat each statement as its own small transaction. This is called autocommit.
~ permanent, undo, mark, autocommit
% 40
