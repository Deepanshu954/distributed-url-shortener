> NULL means “unknown”. It isn’t zero and it isn’t empty text. Comparing anything with NULL gives neither true nor false, but unknown. WHERE keeps only rows that are true, so rows with unknown silently disappear.

## The idea

Karan’s salary is NULL. That doesn’t mean he earns nothing. It means **we don’t know**. Now ask: “Is Karan’s salary different from 60000?” You can’t say yes and you can’t say no. The only honest answer is “I don’t know”. SQL gives exactly this answer.

```sql run
SELECT NULL = NULL    AS equals,
       NULL <> 5      AS differs,
       NULL IS NULL   AS is_null,
       100 + NULL     AS added;
```
```out
 equals | differs | is_null | added
--------+---------+---------+-------
 NULL   | NULL    | t       |  NULL
```

Three of the four answers are NULL. Even `NULL = NULL` isn’t true, because two unknown values may or may not be the same. Only `IS NULL` gives a real answer.

## Three-valued logic

Most languages have two answers, true and false. SQL has three. You need only these lines:

| Expression | Result | Why |
|---|---|---|
| true AND unknown | unknown | The unknown part could still be false |
| false AND unknown | false | One false is enough |
| true OR unknown | true | One true is enough |
| false OR unknown | unknown | The unknown part could still be true |
| NOT unknown | unknown | The opposite of “I don’t know” is still “I don’t know” |

Then one last rule: **WHERE keeps a row only if the result is true.** False and unknown are both thrown away.

::dia 360x178 Three rows are tested with salary not equal to 60000: Asha is true and stays, Ravi is false and goes, Karan is unknown and also goes | WHERE salary <> 60000. Unknown is treated like false.
box 6 10 104 40 | Asha, 50000
box 6 68 104 40 | Ravi, 60000
box 6 126 104 40 | Karan, NULL
box 142 10 92 40 | true | | ok
box 142 68 92 40 | false | | no
box 142 126 92 40 | unknown | | no
arrow 110 30 139 30
arrow 110 88 139 88
arrow 110 146 139 146
text 250 35 | stays | l
text 250 93 | goes | l
text 250 151 | goes too | l
::

Try these two before you open them.

::use s03 s04
::peek

## The worst trap: NOT IN

This query looks for departments without employees. HR has none, so you expect “HR”. The result is empty.

```sql run
SELECT name FROM dept
WHERE id NOT IN (SELECT dept_id FROM emp);
```
```out
 name
------
```

Write out what the database does for HR, whose id is 30. The inner list is 10, 10, 20, 20, NULL.

`30 <> 10 AND 30 <> 20 AND 30 <> NULL`

`true AND true AND unknown`, and that is **unknown**. So HR goes, and every other department goes too. One single NULL in the list empties the whole result.

There are two safe ways. `NOT EXISTS` asks “is there no matching row?”, and that question always has a clear answer.

```sql run
SELECT d.name FROM dept d
WHERE NOT EXISTS (
    SELECT 1 FROM emp e WHERE e.dept_id = d.id
);
```
```out
 name
------
 HR
```

The other way is a LEFT JOIN with `IS NULL`. You’ll see it in the next lesson.

## NULL in COUNT, SUM and AVG

Functions such as SUM and AVG **skip** NULL. They don’t treat it as zero. The only exception is `COUNT(*)`, because it counts rows and doesn’t look at any column.

::use s01 s02

Look at AVG again. If your boss wants Karan counted as zero, you must say so, with COALESCE:

```sql run
SELECT ROUND(AVG(salary), 2)              AS skips_null,
       ROUND(AVG(COALESCE(salary, 0)), 2) AS null_as_zero
FROM emp;
```
```out
 skips_null | null_as_zero
------------+--------------
   53750.00 |     43000.00
```

`COALESCE` returns the first value that isn’t NULL. So `COALESCE(salary, 0)` means “the salary, or 0 if it’s unknown”.

## Where NULLs count as equal

`GROUP BY`, `DISTINCT` and `UNION` do put all NULLs together, as if they were the same value. So “NULL never equals NULL” is a rule for comparisons, not for grouping.

::care
Never write `= NULL`. It doesn’t give an error. It simply finds nothing, and that is worse, because you don’t notice. Write `IS NULL` or `IS NOT NULL`.
::

::recap
- NULL means unknown, not zero and not empty.
- A comparison with NULL gives unknown, and WHERE drops the row.
- `NOT IN` with a NULL in the list returns nothing. Use `NOT EXISTS`.
- `COUNT(*)` counts rows. `COUNT(column)`, SUM and AVG skip NULL.
- `COALESCE(value, 0)` replaces NULL.
::

? q04* What is NULL? Is it the same as 0 or an empty string?
= NULL means the value is unknown or missing. It isn’t 0 and it isn’t an empty string, because both of those are known values.
If a student has 0 marks, I know the result. If the marks are NULL, I don’t know the result. An empty string is also a known value: a text with no characters.

Because it’s unknown, comparing with it gives unknown. `salary = NULL` is never true, so I must write `salary IS NULL`. In a WHERE clause, a row with unknown is dropped. That is why `WHERE salary <> 60000` doesn’t return an employee whose salary is NULL.

In calculations, NULL spreads: `100 + NULL` is NULL. But SUM, AVG and `COUNT(column)` skip it. If I need a default, I use `COALESCE(salary, 0)`.
+ Is NULL = NULL true? :: No, it’s unknown. Two unknown values may be different. Only `IS NULL` works.
+ Is it the same in every database? :: Mostly. Oracle is a known exception: it stores an empty string as NULL.
~ unknown, IS NULL, three-valued logic, COALESCE
% 60

? q05* Why can NOT IN return no rows at all?
= Because the list contains a NULL. `NOT IN` checks “different from every value”, and “different from NULL” is unknown, so no row can ever be true.
`id NOT IN (10, 20, NULL)` means `id <> 10 AND id <> 20 AND id <> NULL`. The last part is always unknown. `true AND unknown` is unknown, and WHERE keeps only true. So the result is empty for every id.

It’s dangerous, because there’s no error. The query works for months, and one day somebody saves a row with NULL, and the report is empty.

I solve it with `NOT EXISTS`, which only asks whether a matching row exists, so NULL can’t disturb it. A LEFT JOIN with `WHERE e.id IS NULL` works too. I could also add `WHERE dept_id IS NOT NULL` inside the subquery.
+ Does IN have the same problem? :: No. `IN` needs only one match, so a NULL in the list doesn’t remove rows that match another value.
~ AND, unknown, NOT EXISTS, no error
% 60

? q06* What is the difference between COUNT(*), COUNT(column) and COUNT(DISTINCT column)?
= `COUNT(*)` counts rows. `COUNT(column)` counts rows where the column isn’t NULL. `COUNT(DISTINCT column)` counts the different values.
In our table there are 5 employees. Karan’s salary is NULL, and Ravi and Neha both earn 60000.

- `COUNT(*)` gives 5, because it counts rows and doesn’t care about columns.
- `COUNT(salary)` gives 4, because it skips Karan’s NULL.
- `COUNT(DISTINCT salary)` gives 3: 50000, 60000 and 45000.

This matters most after a LEFT JOIN. A department without employees still has one row, filled with NULLs. `COUNT(*)` would say 1. `COUNT(e.id)` correctly says 0.
+ Is COUNT(1) faster than COUNT(*)? :: No. Modern databases treat them the same.
~ rows, skips NULL, different values
% 45

? q07 What does COALESCE do?
= It returns the first value in its list that isn’t NULL. I use it to give a default value.
`COALESCE(salary, 0)` returns the salary, and 0 if it’s NULL. It accepts more than two values: `COALESCE(mobile, landline, 'no phone')` returns the first one that exists.

I must be careful with averages. `AVG(salary)` skips unknown salaries. `AVG(COALESCE(salary, 0))` counts them as zero, so the result is lower. Neither is wrong, but they answer different questions.

`COALESCE` is standard SQL. `IFNULL` in MySQL and `ISNULL` in SQL Server do almost the same with two values.
~ first value, not NULL, default
% 35
