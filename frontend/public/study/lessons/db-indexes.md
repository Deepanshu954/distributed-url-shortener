> An index is an extra, sorted structure that lets the database find rows without reading the whole table, like the index at the end of a book. It makes reading much faster, but it needs space, and every insert and update becomes a little slower.

## Feel the difference

You want to find the word “deadlock” in a book with 800 pages. Without an index you read every page. With the index you look under D, read “page 412”, and go there.

A database does the same. Ask it for its plan with `EXPLAIN`:

```sql run
CREATE TEMP TABLE link (id INT, code TEXT);
INSERT INTO link SELECT n, 'c' || n FROM generate_series(1, 200000) n;
ANALYZE link;

EXPLAIN (COSTS OFF) SELECT * FROM link WHERE code = 'c777';

CREATE INDEX link_code ON link (code);

EXPLAIN (COSTS OFF) SELECT * FROM link WHERE code = 'c777';
```
```out
           QUERY PLAN
---------------------------------
 Seq Scan on link
   Filter: (code = 'c777'::text)

             QUERY PLAN
-------------------------------------
 Index Scan using link_code on link
   Index Cond: (code = 'c777'::text)
```

**Seq Scan** means “I read the whole table”, all 200,000 rows. **Index Scan** means “I go straight there”. The second needs only a few steps.

## Inside: the B-tree

Most indexes are B-trees. Think of a decision at each level.

::dia 360x232 A B-tree: the root says smaller than 500 goes left, larger goes right. The next level narrows it down, and the leaf holds the pointer to the row | Three steps to find one row out of a hundred thousand.
box 118 6 124 42 | 1 … 1000 | root | on
arrow 150 48 90 78
arrow 210 48 270 78
box 26 82 124 42 | 1 … 500
box 210 82 124 42 | 501 … 1000 | | on
arrow 250 124 200 154
arrow 294 124 312 154
box 120 158 118 44 | 501 … 750
box 246 158 108 44 | 777 → row | leaf | ok
line 238 180 246 180
text 180 224 | leaves are linked, so ranges are fast | m
::

Each step throws away most of the data. In a real B-tree, one node has hundreds of entries, so three or four levels are enough for millions of rows. Finding a value needs **O(log n)** steps.

The leaves are sorted and connected. That’s why a B-tree also helps with ranges (`price BETWEEN 100 AND 200`) and with `ORDER BY`. A **hash index** can only answer “equals”.

## What it costs

- **Space.** An index is a second structure with a copy of the column.
- **Slower writing.** Each INSERT, and each UPDATE of the column, must also change the index. With ten indexes, one insert is eleven writes.

So don’t put an index on everything. Good candidates are:

1. Columns you search by: `WHERE code = …`
2. Columns you join on, such as foreign keys.
3. Columns you sort by.

And only if the column has **many different values**. An index on “gender” is almost useless, because half of the table matches. Then reading everything is faster.

## When the index isn’t used

This is a favourite follow-up: “You have an index, and the query is still slow. Why?”

| The query | Why the index doesn’t help |
|---|---|
| `WHERE LOWER(email) = 'a@b.in'` | The index holds `email`, not `LOWER(email)`. Create an index on the expression |
| `WHERE name LIKE '%sha'` | You don’t know the first letter. It’s like searching a dictionary by the last letters |
| `WHERE salary * 12 > 600000` | A calculation on the column. Write `salary > 50000` |
| The table is small | Reading it completely is faster |
| Most rows match | Going back and forth is slower than reading all |

### Indexes on several columns

An index on `(city, name)` is sorted by city first, then by name, like a phone book. It helps for “city” and for “city and name”. It doesn’t help for “name” alone. This is the **leftmost prefix** rule.

### Clustered and non-clustered

In a **clustered index**, the table itself is stored in the order of the index. So there can be only one. In MySQL, the primary key is always clustered. A **non-clustered** index is separate and points to the rows. In PostgreSQL, all normal indexes are of this kind.

## SQL or NoSQL?

“NoSQL” is not one thing. It’s a name for databases that don’t use tables with a fixed structure.

| Type | Stores | Example | Good for |
|---|---|---|---|
| Key-value | A value for each key | Redis | Caches, sessions |
| Document | JSON-like documents | MongoDB | Data whose shape differs from item to item |
| Wide column | Rows with very many columns | Cassandra | Huge amounts of writes |
| Graph | Points and connections | Neo4j | Friends of friends |

| | SQL | NoSQL |
|---|---|---|
| Structure | Fixed, checked by the database | Flexible, the app must take care |
| Joins | Yes | Mostly not, you store related data together |
| Transactions | Strong, over many tables | Often only for one document |
| Growing | Mostly a bigger machine, sharding is work | Spread over many machines from the start |

How to choose? Ask three questions. Is the data connected, and do I need joins? Do I need transactions over several rows? Is the shape fixed? If you say yes, take SQL. For most applications, **SQL is the right start**.

### The CAP theorem in three sentences

When the network between the machines of a distributed database breaks, it must choose. Either it stays **consistent** and refuses some requests, or it stays **available** and may show old data. You can’t have both during the break.

::mine
`short_code` has a unique index. Every cache miss searches by it, so without the index each miss would read the whole table. I use PostgreSQL for the links, because I need uniqueness and transactions, and Redis, a NoSQL store, as the cache. Using both is normal. Each one does what it does best.
::

::care
“I’d add an index” is not a complete answer. Say **on which column**, and say **what it costs**. Then you sound like somebody who has done it.
::

::try Does the index help?
The table `student` has an index on `(city, name)` and one on `email`. For which queries can the database use an index well?

1. `WHERE city = 'Delhi'`
2. `WHERE name = 'Asha'`
3. `WHERE city = 'Delhi' AND name = 'Asha'`
4. `WHERE email LIKE '%gmail.com'`
5. `WHERE UPPER(email) = 'A@B.IN'`
6. `WHERE email = 'a@b.in'`
---
1. **Yes.** City is the first column of the index.
2. **No.** The index is sorted by city first. It’s like searching a phone book by first name.
3. **Yes,** and this is the best case, because both columns are used.
4. **No.** The beginning is unknown.
5. **No.** The index contains `email` and not `UPPER(email)`. An index on the expression would help.
6. **Yes.**
::

::recap
- An index avoids reading the whole table. Usually it’s a B-tree, O(log n).
- It costs space and makes writing slower.
- Good for columns in WHERE, JOIN and ORDER BY with many different values.
- Not used with functions on the column or `LIKE '%…'`.
- SQL: fixed structure, joins, transactions. NoSQL: flexible, easy to spread.
::

? b03* What is an index, and what does it cost?
= An index is a sorted structure, usually a B-tree, that finds rows without reading the whole table. It makes reads faster, but it uses space and slows down writes.
Without an index, the database reads every row to find the ones I want. That is a full table scan. With an index it walks down a tree. Each step excludes most of the rows, so even with millions of rows three or four steps are enough. The search is O(log n).

A B-tree is sorted, so it also helps with ranges and with sorting.

The costs are space and slower writes, because each insert must also update every index. So I create one only on columns that I really search, join or sort by, and only if they have many different values.

In my project the short code has a unique index. Every cache miss searches by it, and the index also guarantees that no code exists twice.
+ When does the database not use an index? :: When there is a function on the column, when a LIKE starts with a percent sign, when the table is small, or when most rows match anyway.
+ How do you find out? :: With `EXPLAIN`. It shows whether the database plans a sequential scan or an index scan.
+ What is a clustered index? :: The table itself is stored in the order of this index, so there can be only one. In MySQL it’s the primary key.
~ B-tree, whole table, O(log n), space, slower writes
% 90

? b08* What is the difference between SQL and NoSQL databases? When do you use which?
= SQL databases have a fixed structure, joins and strong transactions. NoSQL databases have a flexible structure and spread easily over many machines. I choose by the shape of the data and by how it is read.
In a **SQL** database, the tables and their columns are defined first, and the database checks every row. Data is connected with keys and joins. Transactions can cover many tables. PostgreSQL and MySQL are examples.

**NoSQL** is a group of different types: key-value stores such as Redis, document stores such as MongoDB, wide-column stores such as Cassandra, and graph databases. The structure is flexible, and related data is stored together, so there are few or no joins. Many are built to run on a lot of machines.

I take SQL when the data is connected and correctness matters, such as orders and payments. I take NoSQL for a clear reason: a cache, very high write load, or data whose shape changes all the time.

My project uses both. Links are in PostgreSQL, because I need uniqueness and transactions. Redis is the cache.
+ Is NoSQL faster? :: Not in general. It’s fast for the one kind of access it was built for. A join on indexed columns in PostgreSQL is also fast.
+ What is the CAP theorem? :: If the network between the machines breaks, a distributed database must choose between showing consistent data and answering every request.
~ fixed structure, joins, transactions, flexible, many machines
% 90

? q23 A query is slow. What do you do?
= I look at the plan with EXPLAIN first. Then I fix what it shows: a missing index, a function on an indexed column, too many rows, or too many queries.
1. **Measure.** I run `EXPLAIN ANALYZE` and look for a sequential scan on a big table, and for steps where many more rows appear than I expect.
2. **Index.** If the WHERE or JOIN column has no index, I add one. If there is one that isn’t used, I check whether a function or a calculation on the column blocks it.
3. **Read less.** I select only the columns I need, filter early, and use pages and not a list with a million rows.
4. **Count the queries.** Sometimes each query is fast, but the app sends hundreds of them. That is the N+1 problem.
5. **Cache.** If the same result is needed again and again, I keep it in Redis.

After each change I measure again.
~ EXPLAIN, index, fewer rows, N+1, measure
% 75

? q24 What is a view? What is a stored procedure?
= A view is a saved query that I can use like a table. A stored procedure is a program that is saved in the database and runs there.
A **view** doesn’t store data itself. Each time I read it, the query runs. It hides complicated joins, and it can protect data: users see a view without the salary column. A *materialized* view does store the result, so it’s fast, but it must be refreshed.

A **stored procedure** contains several SQL statements with variables and conditions. It saves network trips, because everything runs inside the database. The disadvantage is that the logic is in two places, and it’s harder to test and to keep under version control.

A **trigger** is similar, but the database starts it by itself, for example after each insert.
~ saved query, no data, runs in the database, trigger
% 50
