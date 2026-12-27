> A subquery is a query inside another query. A window function calculates over a group of rows, but unlike GROUP BY it keeps every row. With these two you can solve the classic questions: second-highest salary, ranking, and the top earner of each department.

## Subqueries

Some questions need two steps. “Who earns the highest salary?” First find the highest salary, then find who has it.

```sql run
SELECT name
FROM emp
WHERE salary = (SELECT MAX(salary) FROM emp);
```
```out
 name
------
 Ravi
 Neha
```

The inner query runs first and gives 60000. Then the outer query uses that value. Notice that you get both Ravi and Neha. `ORDER BY salary DESC LIMIT 1` would show only one of them.

There are three kinds:

- **A subquery that gives one value**, as above. You can use it with `=`, `<` or `>`.
- **A subquery that gives a list.** You use it with `IN` or `EXISTS`.
- **A correlated subquery.** It uses a column of the outer query, so in theory it runs again for every outer row.

Here is a correlated one: who earns more than the average of **their own** department?

```sql run
SELECT e.name, e.salary
FROM emp e
WHERE e.salary > (
    SELECT AVG(x.salary)
    FROM emp x
    WHERE x.dept_id = e.dept_id
);
```
```out
 name | salary
------+--------
 Ravi |  60000
```

For Ravi, the inner query calculates the average of department 10, which is 55000. He earns 60000, so he stays.

## Second-highest salary, three ways

This is the most famous SQL question. Learn all three ways and be ready to compare them.

**Way 1: the highest value below the highest value.** Easy to remember.

::use w01

**Way 2: sort, skip one, take one.** `DISTINCT` is important. Without it, the two salaries of 60000 would be places 1 and 2.

```sql run
SELECT DISTINCT salary
FROM emp
WHERE salary IS NOT NULL
ORDER BY salary DESC
LIMIT 1 OFFSET 1;
```
```out
 salary
--------
  50000
```

**Way 3: rank the salaries.** This one also works for the third or the tenth place.

::use w02

What if there is no second salary, because everybody earns the same? Way 1 gives one row with NULL. Ways 2 and 3 give no row at all. If you mention this without being asked, you make a good impression.

## Window functions

GROUP BY makes one row out of many. Sometimes you want the calculation **and** all the rows. Think of a school report: each student sees her own marks *and* her rank in the class.

```sql run
SELECT name, dept_id, salary,
       SUM(salary) OVER (PARTITION BY dept_id) AS dept_total
FROM emp
WHERE dept_id IS NOT NULL
ORDER BY dept_id, name;
```
```out
 name  | dept_id | salary | dept_total
-------+---------+--------+------------
 Asha  |      10 |  50000 |     110000
 Ravi  |      10 |  60000 |     110000
 Karan |      20 |   NULL |      60000
 Neha  |      20 |  60000 |      60000
```

All four rows are still there, and each one knows the total of its department. Read `OVER (PARTITION BY dept_id)` as “look at the rows of the same department”.

| | GROUP BY | Window function |
|---|---|---|
| Rows in the result | One for each group | All rows stay |
| Word for the group | `GROUP BY dept_id` | `PARTITION BY dept_id` |
| Can show the name too? | No | Yes |
| Good for | Totals | Ranks, running totals, comparing with the row before |

### Three kinds of ranking

Two runners finish at the same time. What place does the next runner get? The three functions give three answers.

::dia 360x204 Four salaries and their numbers: ROW_NUMBER gives 1 2 3 4, RANK gives 1 1 3 4, DENSE_RANK gives 1 1 2 3 | RANK leaves a gap after a tie, like in sport. DENSE_RANK doesn’t. ROW_NUMBER ignores the tie.
text 46 22 | salary | m
text 146 22 | ROW_NUMBER | c
text 234 22 | RANK | c
text 312 22 | DENSE_RANK | c
box 8 34 76 34 | 60000 | | on
box 8 76 76 34 | 60000 | | on
box 8 118 76 34 | 50000
box 8 160 76 34 | 45000
text 146 56 | 1
text 146 98 | 2
text 146 140 | 3
text 146 182 | 4
text 234 56 | 1
text 234 98 | 1
text 234 140 | 3
text 234 182 | 4
text 312 56 | 1
text 312 98 | 1
text 312 140 | 2
text 312 182 | 3
::

::use s09
::peek

## The top of each group

“Show the best-paid employee of each department” can’t be done with GROUP BY alone, because you also want the name. Rank the rows inside each department, then keep place 1.

::use w05

You need the outer query, because a window function is calculated in the SELECT step. WHERE runs earlier, so it can’t use the rank. This is the same rule as for aliases.

A **CTE** (common table expression) makes the same query easier to read. You give the inner query a name with `WITH`.

```sql run
WITH ranked AS (
    SELECT dept_id, name, salary,
           RANK() OVER (PARTITION BY dept_id ORDER BY salary DESC) AS place
    FROM emp
    WHERE dept_id IS NOT NULL AND salary IS NOT NULL
)
SELECT dept_id, name, salary
FROM ranked
WHERE place = 1
ORDER BY dept_id;
```
```out
 dept_id | name | salary
---------+------+--------
      10 | Ravi |  60000
      20 | Neha |  60000
```

## Two more to write yourself

::use w04 w06

::care
When someone asks for the second-highest salary, ask back: “Should equal salaries count as one place?” Usually yes, so you use `DISTINCT` or `DENSE_RANK`. With `ROW_NUMBER` you would return 60000 as the second-highest, and that is wrong.
::

::recap
- A subquery can give one value, a list, or depend on the outer row.
- Second-highest: `MAX` below `MAX`, or `DISTINCT` with `OFFSET 1`, or `DENSE_RANK`.
- A window function keeps all rows. GROUP BY doesn’t.
- ROW_NUMBER: 1 2 3 4. RANK: 1 1 3 4. DENSE_RANK: 1 1 2 3.
- Top of each group: rank with PARTITION BY, then filter outside.
::

? q14* How do you find the second-highest salary?
= The simplest way is the maximum salary that is below the maximum. For any place N, I use `DENSE_RANK`.
```sql
SELECT MAX(salary)
FROM emp
WHERE salary < (SELECT MAX(salary) FROM emp);
```

The inner query finds the highest salary. The outer query finds the highest one that is smaller. If two people share the top salary, it still works, because I look for a smaller value.

If the interviewer asks for the Nth salary, I rank them:

```sql
SELECT DISTINCT salary
FROM (
    SELECT salary,
           DENSE_RANK() OVER (ORDER BY salary DESC) AS place
    FROM emp
) ranked
WHERE place = 2;
```

I use `DENSE_RANK`, because equal salaries must share one place and there must be no gap after them. If NULLs are possible, I add `WHERE salary IS NOT NULL`, because PostgreSQL would sort NULL to the top.

A third way is `SELECT DISTINCT salary ... ORDER BY salary DESC LIMIT 1 OFFSET 1`.
+ What if there is no second salary? :: The MAX version returns one row with NULL. The other two return no row.
+ Why not ROW_NUMBER? :: It gives different numbers to equal salaries, so place 2 could be the same salary as place 1.
~ MAX, subquery, DENSE_RANK, DISTINCT, OFFSET
% 90

? q15* What is the difference between ROW_NUMBER, RANK and DENSE_RANK?
= ROW_NUMBER gives every row a different number. RANK gives equal rows the same number and leaves a gap after them. DENSE_RANK does the same without a gap.
Take the salaries 60000, 60000, 50000 and 45000, sorted from high to low.

- `ROW_NUMBER` gives 1, 2, 3, 4. It ignores that the first two are equal. Which of them gets 1 is not guaranteed.
- `RANK` gives 1, 1, 3, 4. Place 2 is missing, like in sport when two people share the gold medal.
- `DENSE_RANK` gives 1, 1, 2, 3. There is no gap.

I use `DENSE_RANK` for “the second-highest value”, `RANK` for a real ranking, and `ROW_NUMBER` when I need exactly one row for each group, for example to remove duplicates.

All three need `OVER (ORDER BY ...)`. With `PARTITION BY` the counting starts again for each group.
~ equal rows, gap, no gap, OVER, PARTITION BY
% 60

? q16 What is a correlated subquery?
= It’s a subquery that uses a column of the outer query. So it depends on the current outer row, and logically it runs once for each row.
A normal subquery is independent. I can run it alone, and its result is the same for all outer rows. A correlated one can’t run alone.

An example is: who earns more than the average of their own department?

```sql
SELECT e.name
FROM emp e
WHERE e.salary > (
    SELECT AVG(x.salary) FROM emp x
    WHERE x.dept_id = e.dept_id
);
```

The inner query uses `e.dept_id`, which comes from outside. For each employee it calculates the average of that employee’s department.

On a big table this can be slow. Often a join with a grouped query, or a window function such as `AVG(salary) OVER (PARTITION BY dept_id)`, does the same work in one pass.
~ outer query, each row, depends, slow
% 60

? q17 What is the difference between GROUP BY and PARTITION BY?
= GROUP BY joins the rows of a group into one row. PARTITION BY is used in a window function, and it keeps all the rows.
With `GROUP BY dept_id` I get one row for each department, and I can’t see single employees any more. I use it for totals.

With `SUM(salary) OVER (PARTITION BY dept_id)` each employee keeps an own row, and next to it I see the total of the department. I use it when I need both the detail and the group value, for example the share of one salary in the department’s total, or a rank inside the department.
~ one row, keeps all rows, window function, OVER
% 45

? q18 What is the difference between IN and EXISTS?
= IN compares a value with a list. EXISTS only asks if the subquery returns at least one row. For NOT, EXISTS is safer, because `NOT IN` breaks when the list has a NULL.
`WHERE dept_id IN (SELECT id FROM dept)` builds a list and looks for the value in it.

`WHERE EXISTS (SELECT 1 FROM dept d WHERE d.id = e.dept_id)` checks for each row whether a partner exists. It can stop at the first match. What I write after SELECT there doesn’t matter, so people write 1.

Modern databases often run both in the same way, so speed is rarely the reason to choose. The important difference is with NOT. `NOT IN` returns nothing if the list contains a NULL. `NOT EXISTS` works correctly.
~ list, at least one row, NOT EXISTS, NULL
% 50
