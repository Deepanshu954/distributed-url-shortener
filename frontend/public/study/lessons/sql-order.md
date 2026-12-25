> You write SELECT first, but the database runs FROM first. The real order is FROM and JOIN, WHERE, GROUP BY, HAVING, SELECT, DISTINCT, ORDER BY, LIMIT. If you know this order, you can predict the result of almost any query.

## The two tables

All SQL lessons use these two small tables. Learn them, so that you can work out every answer in your head. Look at the three NULLs. They cause most of the traps.

::tables

## The real order, step by step

Take this query. Before you read on, try to say its result.

```sql run
SELECT dept_id, COUNT(*) AS people
FROM emp
WHERE salary IS NOT NULL
GROUP BY dept_id
HAVING COUNT(*) > 1
ORDER BY people DESC
LIMIT 5;
```
```out
 dept_id | people
---------+--------
      10 |      2
```

Now follow the rows through the steps, as the database does.

::dia 360x392 Five rows come from FROM, four are left after WHERE, three groups after GROUP BY, one group after HAVING, then SELECT, ORDER BY and LIMIT | Read it from top to bottom. Each step gets only what the step above left over.
box 4 8 112 44 | 1. FROM | | on
text 130 27 | all 5 rows of emp | l
text 130 45 | Asha, Ravi, Neha, Karan, Meera | l m
arrow 60 52 60 66
box 4 68 112 44 | 2. WHERE | | on
text 130 87 | 4 rows are left | l
text 130 105 | Karan’s salary is NULL, so he goes | l m
arrow 60 112 60 126
box 4 128 112 44 | 3. GROUP BY | | on
text 130 147 | 3 groups | l
text 130 165 | 10 has 2, 20 has 1, NULL has 1 | l m
arrow 60 172 60 186
box 4 188 112 44 | 4. HAVING | | on
text 130 207 | 1 group is left | l
text 130 225 | only department 10 has more than 1 | l m
arrow 60 232 60 246
box 4 248 112 44 | 5. SELECT | | on
text 130 267 | the columns are made now | l
text 130 285 | the name “people” is born here | l m
arrow 60 292 60 306
box 4 308 112 44 | 6. ORDER BY | | on
text 130 327 | sort what is left | l
text 130 345 | it may use the name “people” | l m
text 4 374 | 7. LIMIT cuts the list at the end | l m
::

## Four things you can now explain

**1. WHERE can’t use a column alias.** The alias is made in SELECT, and WHERE runs earlier. The name doesn’t exist yet.

```sql run
SELECT name, salary * 12 AS yearly
FROM emp
WHERE yearly > 600000;
```
```out
ERROR:  column "yearly" does not exist
LINE 3: WHERE yearly > 600000;
              ^
```

Write the expression again: `WHERE salary * 12 > 600000`.

**2. WHERE can’t use COUNT or SUM.** Groups don’t exist yet when WHERE runs. Use HAVING.

**3. ORDER BY can use an alias**, because it runs after SELECT.

**4. A condition in WHERE is cheaper than in HAVING.** WHERE throws rows away before the work of grouping. So filter as early as you can.

This is the *logical* order. Inside, the database may choose a faster way, for example with an index, but it must give the same result.

## The families of commands

Interviewers often ask for these short names.

| Family | Full name | What it does | Commands |
|---|---|---|---|
| DDL | Data definition language | Changes the structure | `CREATE`, `ALTER`, `DROP`, `TRUNCATE` |
| DML | Data manipulation language | Changes the rows | `INSERT`, `UPDATE`, `DELETE` |
| DQL | Data query language | Reads the rows | `SELECT` |
| DCL | Data control language | Gives or takes rights | `GRANT`, `REVOKE` |
| TCL | Transaction control language | Controls transactions | `COMMIT`, `ROLLBACK`, `SAVEPOINT` |

## DELETE, TRUNCATE and DROP

Think of a notebook. DELETE rubs out some lines. TRUNCATE tears out all pages and keeps the cover. DROP throws the notebook away.

| | DELETE | TRUNCATE | DROP |
|---|---|---|---|
| Removes | The rows you choose | All rows | The table itself |
| WHERE possible? | Yes | No | No |
| Speed on a big table | Slow, row by row | Very fast | Very fast |
| Structure stays? | Yes | Yes | No |
| Family | DML | DDL | DDL |

“Can you roll back TRUNCATE?” is a famous follow-up. The honest answer is that it depends on the database. In PostgreSQL and SQL Server you can, inside a transaction. In MySQL and Oracle you can’t, because TRUNCATE commits by itself.

## Try it

Without ORDER BY, the order of rows is never guaranteed. And LIMIT with equal values has its own surprise:

::use s12

::recap
- FROM, WHERE, GROUP BY, HAVING, SELECT, ORDER BY, LIMIT.
- WHERE sees rows. HAVING sees groups.
- An alias works in ORDER BY, but not in WHERE.
- DDL changes the structure, DML changes rows, TCL controls transactions.
- DELETE removes rows, TRUNCATE empties the table, DROP removes the table.
::

? q01* In what order does an SQL query run?
= FROM and JOIN first, then WHERE, GROUP BY, HAVING, SELECT, DISTINCT, ORDER BY, and LIMIT at the end.
The written order and the running order are different. I write SELECT first, but the database starts with FROM.

1. FROM and JOIN build the set of rows.
2. WHERE removes rows.
3. GROUP BY puts the remaining rows into groups.
4. HAVING removes groups.
5. SELECT calculates the columns and gives them their names.
6. DISTINCT removes duplicates.
7. ORDER BY sorts.
8. LIMIT cuts the list.

This explains several rules. I can’t use a SELECT alias in WHERE, because the alias doesn’t exist yet. I can’t use COUNT in WHERE, because the groups don’t exist yet. But I can use an alias in ORDER BY, because it runs later.

It’s the logical order. The optimiser may do the work differently inside, as long as the result is the same.
+ Can you use an alias in GROUP BY or HAVING? :: By the standard, no. MySQL allows it in both. PostgreSQL allows it in GROUP BY, but not in HAVING.
~ FROM first, WHERE, GROUP BY, HAVING, SELECT, ORDER BY, LIMIT
% 60

? b05* What is the difference between DELETE, TRUNCATE and DROP?
= DELETE removes the rows I choose. TRUNCATE removes all rows quickly and keeps the table. DROP removes the table itself.
**DELETE** is a DML command. It works row by row, and I can add a WHERE. It can be rolled back, and it runs the delete triggers. On a huge table it is slow.

**TRUNCATE** is a DDL command. It removes all rows at once without looking at each one, so it’s very fast. There is no WHERE. The structure, the columns and the constraints stay.

**DROP** is a DDL command too. It removes the table with its data, structure and indexes. After that, a SELECT on the table gives an error.

So if I want to remove some rows, I use DELETE. To empty a table quickly, I use TRUNCATE. If I don’t need the table any more, I use DROP.
+ Can TRUNCATE be rolled back? :: It depends on the database. In PostgreSQL and SQL Server yes, inside a transaction. In MySQL and Oracle no, because it commits by itself.
+ Why is TRUNCATE faster? :: It doesn’t delete row by row. It gives the storage of the whole table back at once.
~ rows, WHERE, all rows, structure, DDL, DML
% 60

? q02 What are DDL, DML, DCL and TCL?
= They’re families of SQL commands. DDL changes structure, DML changes data, DCL controls rights, and TCL controls transactions.
- **DDL**, data definition language: `CREATE`, `ALTER`, `DROP`, `TRUNCATE`. It works on tables and other objects.
- **DML**, data manipulation language: `INSERT`, `UPDATE`, `DELETE`. It works on rows.
- **DCL**, data control language: `GRANT` and `REVOKE`. It decides who may do what.
- **TCL**, transaction control language: `COMMIT`, `ROLLBACK`, `SAVEPOINT`.

`SELECT` is often called DQL, data query language. Some books count it as DML.
~ structure, rows, rights, transactions
% 40

? q03 What is the difference between CHAR and VARCHAR?
= CHAR has a fixed length and fills the rest with spaces. VARCHAR stores only the characters you give, up to a limit.
If a column is `CHAR(10)` and I store “Asha”, the database keeps ten characters and fills six with spaces. If it is `VARCHAR(10)`, it keeps only the four characters and a small note about the length.

I use CHAR only when the length is always the same, such as a two-letter country code. For names, emails and addresses I use VARCHAR.
~ fixed length, variable length, spaces
% 30
