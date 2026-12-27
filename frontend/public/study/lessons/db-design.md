> Good table design stores each fact exactly once. Keys identify the rows and connect the tables. Normalization is the step-by-step way to split a table until no fact is repeated, so that an update can never leave two different answers.

## What goes wrong with one big table

A college keeps everything in one table.

| roll | student | course | teacher | teacher_phone |
|---|---|---|---|---|
| 1 | Asha | DBMS | Dr Rao | 98-111 |
| 1 | Asha | Java | Dr Sen | 98-222 |
| 2 | Ravi | DBMS | Dr Rao | 98-111 |

It looks simple. Now try to work with it.

- **Update problem.** Dr Rao gets a new phone number. You must change every row with her name. If you miss one, the table has two different numbers, and nobody knows which is right.
- **Insert problem.** A new teacher has no student yet. You can’t save her, because the student columns would be empty.
- **Delete problem.** Ravi leaves, and he was the last student in a course. If you delete his row, the teacher disappears as well.

These are called **anomalies**. All three have one cause: facts about a teacher are stored inside rows about something else.

## Keys first

To split a table, you must be able to connect the parts again. That’s what keys are for.

| Key | Meaning | Example |
|---|---|---|
| Super key | Any set of columns that is unique | (roll), (roll, name), (email, name) |
| Candidate key | A super key with nothing unnecessary in it | (roll), (email) |
| Primary key | The candidate key that you choose | roll |
| Alternate key | A candidate key that you didn’t choose | email |
| Composite key | A key of two or more columns together | (roll, course) |
| Foreign key | A column that points to the key of another table | course_id in the table enrolments |

### Primary key and unique key

Both forbid duplicates. The differences are:

- A table has only **one** primary key, but it can have several unique keys.
- A primary key can’t be NULL. A unique column can.
- The primary key is the official identity of a row, and other tables point to it.

### What a foreign key protects

```sql run
CREATE TEMP TABLE course (id INT PRIMARY KEY, title TEXT);
CREATE TEMP TABLE enrolment (roll INT, course_id INT REFERENCES course(id));

INSERT INTO course VALUES (1, 'DBMS');
INSERT INTO enrolment VALUES (7, 1);

-- there is no course 99
INSERT INTO enrolment VALUES (7, 99);

-- course 1 is still in use
DELETE FROM course WHERE id = 1;
```
```out
ERROR:  insert or update on table "enrolment" violates foreign key constraint "enrolment_course_id_fkey"
DETAIL:  Key (course_id)=(99) is not present in table "course".
ERROR:  update or delete on table "course" violates foreign key constraint "enrolment_course_id_fkey" on table "enrolment"
DETAIL:  Key (id)=(1) is still referenced from table "enrolment".
```

The database refuses both. This is called **referential integrity**: a reference never points to nothing. If you want the enrolments to disappear together with the course, you say so with `ON DELETE CASCADE`.

## Normalization, step by step

::dia 360x300 One big table is split into students, courses, teachers and an enrolment table that connects students and courses | After third normal form: each fact lives in one place.
box 90 6 180 42 | one big table | everything repeated | no
arrow 180 48 180 78 | split
box 6 84 160 66 | student | roll (key);name | on
box 194 84 160 66 | teacher | id (key);name, phone | on
box 6 210 160 66 | enrolment | roll + course_id (key);marks | ok
box 194 210 160 66 | course | id (key);title, teacher_id | on
arrow 86 210 86 153 | roll
arrow 166 243 191 243
arrow 274 210 274 153 | teacher_id
::

**First normal form (1NF): one value in each cell.** A cell with “DBMS, Java” is not allowed. You couldn’t search it or join on it properly. Each course gets its own row.

**Second normal form (2NF): every column depends on the whole key.** This matters only if the key has several columns. In a table with the key (roll, course_id), the student’s name depends only on `roll`. That’s half of the key. So the name moves to a student table.

**Third normal form (3NF): no column depends on another non-key column.** In the course table, the teacher’s phone depends on the teacher, not on the course. So the teacher gets an own table.

There is an old sentence that helps: each column must depend on **the key, the whole key, and nothing but the key**.

**BCNF** is a stricter 3NF: whatever decides another column must itself be a key. In most tables, 3NF is already BCNF.

## When to break the rules

Normalized tables need joins. If a page is opened very often and joins six tables each time, you may store a copy of a value on purpose. That’s **denormalization**. You get faster reads, and you pay with extra work on each change.

First normalize. Denormalize later, only where you’ve measured a problem.

::mine
In my project, the click total is stored as a number, `click_count`, although I could count the click events each time. That’s denormalization on purpose. Counting millions of rows for each page view would be slow, and the consumer keeps the number correct.
::

::care
Students often recite “1NF, 2NF, 3NF” and can’t give an example. Learn **one** table, such as the college table above, and show all three steps on it.
::

::try Split this table
A shop keeps all orders in one table. Find the repeated facts and split it. Which keys do you need?

| order_id | customer | city | product | price | quantity |
|---|---|---|---|---|---|
| 1 | Asha | Delhi | Pen | 10 | 5 |
| 1 | Asha | Delhi | Book | 200 | 1 |
| 2 | Ravi | Pune | Pen | 10 | 2 |
---
- `customer` (**id**, name, city): the city belongs to the customer and not to the order.
- `product` (**id**, name, price): the price belongs to the product.
- `orders` (**id**, customer_id, ordered_at)
- `order_item` (**order_id, product_id**, quantity): the key has two columns, because one order has many products, and one product is in many orders.

Now one clever thought: when the price of a pen changes tomorrow, the old order must still show 10. So you also store the price in `order_item`. That isn’t a repeated fact. It’s a different one: “the price **at that time**”.
::

::recap
- Three anomalies: update, insert, delete. The cause is repeated facts.
- Primary key: one for each table, never NULL. Unique key: several, may be NULL.
- A foreign key makes sure that a reference points to something real.
- 1NF: one value in a cell. 2NF: the whole key. 3NF: nothing but the key.
- Denormalization: a copy on purpose, for faster reading.
::

? b01* What is normalization? Explain 1NF, 2NF and 3NF.
= Normalization means splitting tables so that each fact is stored only once. 1NF: one value in each cell. 2NF: every column depends on the whole key. 3NF: no column depends on another non-key column.
Without it, the same fact is written in many rows. If a teacher’s phone number changes, I must change all of them. If I miss one, the data contradicts itself.

I’ll use a table with roll number, student, course, teacher and the teacher’s phone.

- **1NF:** each cell has one value. A student with two courses gets two rows, and not a cell with “DBMS, Java”.
- **2NF:** the key is now roll number plus course. The student’s name depends only on the roll number, which is only a part of the key. So it moves to a student table.
- **3NF:** the phone depends on the teacher, and the teacher isn’t the key of the course table. So teachers get their own table.

At the end I have students, courses, teachers, and a table for enrolments that connects students and courses.

The price is more joins when I read. So sometimes I store a copy on purpose. That is denormalization.
+ What is BCNF? :: A stricter version of 3NF. Whatever decides another column must be a key itself.
+ When would you denormalize? :: When a query is used very often, the joins are measurably slow, and the value rarely changes. My project stores the click total as a number for this reason.
~ each fact once, whole key, non-key column, anomalies
% 90

? b04* What is the difference between a primary key, a unique key and a foreign key?
= A primary key identifies each row, can’t be NULL, and there is one for each table. A unique key also forbids duplicates, but there can be several, and they may allow NULL. A foreign key points to a key in another table.
The **primary key** is the identity of a row, such as a roll number. Other tables point to it. The database creates an index for it.

A **unique key** protects other columns that must not repeat, such as an email address. A table can have many of them. NULL is allowed, because an unknown value isn’t a duplicate of another unknown value.

A **foreign key** connects tables. The column `course_id` in `enrolment` points to `id` in `course`. The database refuses a course that doesn’t exist, and it also refuses to delete a course that is still used. This is called referential integrity.

In my project, `links` has the ID as the primary key and a unique constraint on the short code.
+ Can a table have no primary key? :: Yes, but it’s a bad idea. You couldn’t identify a row safely.
+ What does ON DELETE CASCADE do? :: When a row is deleted, the rows that point to it are deleted too.
~ identifies, not NULL, duplicates, another table, referential integrity
% 75

? q19 What are candidate key, super key and composite key?
= A super key is any set of columns that is unique. A candidate key is a super key without unnecessary columns. A composite key consists of two or more columns.
In a student table, the roll number is unique, and so is the email address.

`(roll)`, `(email)` and `(roll, name)` are all **super keys**, because each of them identifies a student. In `(roll, name)`, the name isn’t needed. So only `(roll)` and `(email)` are **candidate keys**. I choose one of them as the primary key. The other one is then an alternate key.

A **composite key** has several columns. In an enrolment table, the roll number alone repeats, and so does the course. Only both together are unique.
~ unique, unnecessary, primary key, two columns
% 50

? q20 What are insert, update and delete anomalies?
= They’re problems caused by repeated facts. An update must change many rows, an insert isn’t possible without unrelated data, and a delete removes facts that should stay.
Think of one table with students, courses and teachers in it.

- **Update anomaly:** a teacher’s phone number is in fifty rows. If I change only forty-nine, the table contradicts itself.
- **Insert anomaly:** I can’t save a new teacher who has no students yet, because the row needs a student.
- **Delete anomaly:** when I delete the last student of a course, the teacher’s data disappears too.

Normalization solves all three, because each fact then has one place. (Don’t mix this up with ACID. ACID is about transactions, and anomalies are about how the tables are built.)
~ repeated facts, update, insert, delete
% 50
