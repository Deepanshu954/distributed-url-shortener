> GROUP BY puts rows with the same value into one group and gives back one row for each group. WHERE filters rows before the grouping. HAVING filters whole groups after it.

## The picture to keep in mind

Imagine that you write each employee on a small card. `GROUP BY dept_id` means: make one pile for each department. After that you can’t see single cards any more. You can only say something about a whole pile: how many cards, which salary is the highest, what the sum is.

::dia 360x214 Five employee cards are sorted into three piles: department 10 with Asha and Ravi, department 20 with Neha and Karan, and a pile for NULL with Meera | One pile for each value. NULL gets a pile of its own.
box 8 8 64 34 | Asha
box 78 8 64 34 | Ravi
box 148 8 64 34 | Neha
box 218 8 64 34 | Karan
box 288 8 64 34 | Meera
arrow 40 42 56 84
arrow 110 42 74 84
arrow 180 42 174 84
arrow 250 42 194 84
arrow 320 42 304 84
box 8 88 112 60 | dept 10 | Asha, Ravi | on
box 128 88 112 60 | dept 20 | Neha, Karan | on
box 248 88 104 60 | NULL | Meera | on
arrow 64 148 64 172
arrow 184 148 184 172
arrow 300 148 300 172
text 64 192 | 2 people | m
text 184 192 | 2 people | m
text 300 192 | 1 person | m
text 64 209 | sum 110000 | m
text 184 209 | sum 60000 | m
text 300 209 | sum 45000 | m
::

```sql run
SELECT dept_id,
       COUNT(*)    AS people,
       SUM(salary) AS total,
       MAX(salary) AS highest
FROM emp
GROUP BY dept_id
ORDER BY dept_id;
```
```out
 dept_id | people | total  | highest
---------+--------+--------+---------
      10 |      2 | 110000 |   60000
      20 |      2 |  60000 |   60000
    NULL |      1 |  45000 |   45000
```

Three rows, one for each pile. Department 20 has two people, but the total is only Neha’s salary, because SUM skips Karan’s NULL.

## The one rule everybody breaks

After grouping, a pile has many names in it. So what should `SELECT name` show? There is no answer, and the database says so.

```sql run
SELECT dept_id, name, COUNT(*)
FROM emp
GROUP BY dept_id;
```
```out
ERROR:  column "emp.name" must appear in the GROUP BY clause or be used in an aggregate function
LINE 1: SELECT dept_id, name, COUNT(*)
                        ^
```

The rule: **every column in SELECT must be in GROUP BY, or inside a function such as COUNT, SUM, MAX, MIN or AVG.** Old MySQL versions didn’t complain and showed a random name. That is worse than an error.

## WHERE or HAVING?

Ask yourself what you are filtering.

- “Only employees who earn more than 40000” is about a **row**. Use WHERE.
- “Only departments with more than one employee” is about a **pile**. Use HAVING.

You often need both in one query:

```sql run
SELECT dept_id, COUNT(*) AS well_paid
FROM emp
WHERE salary >= 50000
GROUP BY dept_id
HAVING COUNT(*) >= 2;
```
```out
 dept_id | well_paid
---------+-----------
      10 |         2
```

WHERE first keeps the people who earn 50000 or more. Then the piles are made. Then HAVING keeps only piles with at least two people.

| | WHERE | HAVING |
|---|---|---|
| Filters | Single rows | Whole groups |
| Runs | Before GROUP BY | After GROUP BY |
| Can use COUNT, SUM… | No | Yes |
| Works without GROUP BY? | Yes | Yes, but then all rows are one group |

If a condition can be written in WHERE, put it there. Fewer rows have to be grouped, so the query is faster.

::use s11 w03
::peek

## Grouping by more than one column

`GROUP BY dept_id, salary` makes one pile for each *combination*. Two employees are in the same pile only if both values are equal.

## Counting two things at once

A nice trick for interviews: count only some rows of a group with CASE.

```sql run
SELECT COUNT(*)                                         AS everyone,
       SUM(CASE WHEN salary >= 60000 THEN 1 ELSE 0 END) AS high_paid
FROM emp;
```
```out
 everyone | high_paid
----------+-----------
        5 |         2
```

The CASE gives 1 for the rows you want and 0 for the others. The sum of the ones is the count.

::care
“HAVING is WHERE for GROUP BY” is a common answer, but it hides the reason. Say that WHERE runs before the groups exist, and HAVING runs after. Then the interviewer knows that you understand it.
::

::recap
- GROUP BY gives one row for each group.
- A column in SELECT must be grouped or inside a function.
- WHERE filters rows before grouping, HAVING filters groups after.
- NULL gets a group of its own.
- Duplicates: `GROUP BY column HAVING COUNT(*) > 1`.
::

? b06* What is the difference between WHERE and HAVING?
= WHERE filters single rows before grouping. HAVING filters whole groups after GROUP BY, so it can use COUNT or SUM.
The difference comes from the running order. WHERE runs right after FROM, when no groups exist yet. So it can only look at one row at a time, and it can’t use COUNT or SUM. HAVING runs after GROUP BY, so it sees finished groups and can use these functions.

An example: show the departments that have at least two employees with a salary of 50000 or more.

```sql
SELECT dept_id, COUNT(*)
FROM emp
WHERE salary >= 50000
GROUP BY dept_id
HAVING COUNT(*) >= 2;
```

The salary is a fact about one row, so it goes into WHERE. The number of employees is a fact about the group, so it goes into HAVING.

If a condition could stand in both places, I put it into WHERE, because then fewer rows have to be grouped.
+ Can HAVING be used without GROUP BY? :: Yes. Then all rows are one single group.
~ rows, groups, before grouping, after, COUNT
% 60

? q12* Which columns can you select when you use GROUP BY?
= Only the columns in GROUP BY, and other columns inside an aggregate function such as COUNT, SUM, AVG, MIN or MAX.
After grouping there is one row for each group. If I group by department, a department has many names. `SELECT name` would be unclear, because the database wouldn’t know which name to show. So it gives an error.

If I need a name, I must say which one. `MAX(name)` gives the last one in the alphabet. If I want the person with the highest salary in each department, GROUP BY alone isn’t enough. I use a window function such as `RANK() OVER (PARTITION BY dept_id ORDER BY salary DESC)`.
+ MySQL let me do it without an error. Why? :: Old versions allowed it and returned any value from the group. Since version 5.7 the setting `ONLY_FULL_GROUP_BY` is on by default, and it gives an error.
~ aggregate function, one row for each group, error
% 50

? q13* How do you find duplicate values in a table?
= Group by the column and keep the groups with more than one row: `GROUP BY email HAVING COUNT(*) > 1`.
```sql
SELECT email, COUNT(*)
FROM users
GROUP BY email
HAVING COUNT(*) > 1;
```

Rows with the same email go into one group. HAVING keeps only groups with more than one row. So the result shows each repeated email and how often it appears.

To delete the extra rows, I number the rows inside each group with `ROW_NUMBER() OVER (PARTITION BY email ORDER BY id)`. The first row of each group has number 1, and I delete the rows with a number greater than 1.

And so that it doesn’t happen again, I add a unique constraint on the column.
~ GROUP BY, HAVING, COUNT, ROW_NUMBER, unique constraint
% 55
