> A join puts rows of two tables side by side when a condition is true. INNER JOIN keeps only the pairs that match. LEFT JOIN keeps every row of the left table and fills the missing side with NULL.

## Why data is split at all

You could keep the department name inside every employee row. Then “Engineering” is written a thousand times, and when it changes its name you must update a thousand rows. So good tables store each fact once, and `emp` keeps only the number of the department. The price is that you must put the pieces together again when you read. That is the job of a join.

::dia 360x236 Lines connect Asha and Ravi with Engineering, Neha and Karan with Sales. Meera and HR have no line | Follow the lines. Meera has no department, and HR has no employees. Those two decide what each join returns.
text 66 16 | emp | m
text 294 16 | dept | m
box 6 26 120 34 | Asha, 10
box 6 68 120 34 | Ravi, 10
box 6 110 120 34 | Neha, 20
box 6 152 120 34 | Karan, 20
box 6 194 120 34 | Meera, NULL | | no
box 228 46 126 34 | 10, Engineering
box 228 130 126 34 | 20, Sales
box 228 194 126 34 | 30, HR | | no
line 126 43 228 60
line 126 85 228 66
line 126 127 228 144
line 126 169 228 150
::

## INNER JOIN: only the pairs

```sql run
SELECT e.name, d.name AS department
FROM emp e
JOIN dept d ON e.dept_id = d.id
ORDER BY e.id;
```
```out
 name  | department
-------+-------------
 Asha  | Engineering
 Ravi  | Engineering
 Neha  | Sales
 Karan | Sales
```

Four rows. Meera isn’t there, because `NULL = d.id` is never true. HR isn’t there, because no employee points to it.

Think of it like this: the database takes each employee, compares it with each department, and keeps the pair if the condition after `ON` is true. In reality it works faster, but the result is the same.

## LEFT JOIN: keep the whole left side

```sql run
SELECT e.name, d.name AS department
FROM emp e
LEFT JOIN dept d ON e.dept_id = d.id
ORDER BY e.id;
```
```out
 name  | department
-------+-------------
 Asha  | Engineering
 Ravi  | Engineering
 Neha  | Sales
 Karan | Sales
 Meera | NULL
```

Now Meera stays, with NULL as her department. “Left” simply means the table written first, before the word JOIN.

| Join | What you get | In our tables |
|---|---|---|
| INNER JOIN | Only matching pairs | 4 rows |
| LEFT JOIN | All left rows, NULL where nothing matches | 5 rows, Meera with NULL |
| RIGHT JOIN | All right rows, NULL where nothing matches | 5 rows, HR with NULL |
| FULL JOIN | Everything from both sides | 6 rows, Meera and HR |
| CROSS JOIN | Every combination, no condition | 5 × 3 = 15 rows |

RIGHT JOIN is only a LEFT JOIN with the tables in the other order, so most people write LEFT JOIN. MySQL has no FULL JOIN. There you write a LEFT JOIN and a RIGHT JOIN and connect them with UNION.

## The trap: a condition in WHERE or in ON

You want all departments, with the employees who earn more than 55000. Look at the two versions.

```sql run
-- version 1: condition in WHERE
SELECT d.name AS department, e.name
FROM dept d
LEFT JOIN emp e ON e.dept_id = d.id
WHERE e.salary > 55000;

-- version 2: condition in ON
SELECT d.name AS department, e.name
FROM dept d
LEFT JOIN emp e ON e.dept_id = d.id AND e.salary > 55000;
```
```out
 department  | name
-------------+------
 Engineering | Ravi
 Sales       | Neha

 department  | name
-------------+------
 Engineering | Ravi
 Sales       | Neha
 HR          | NULL
```

In version 1 HR has disappeared. Remember the running order. The LEFT JOIN first creates the row “HR, NULL”. Then WHERE asks “is NULL > 55000?”. The answer is unknown, so HR is thrown away. The LEFT JOIN became an INNER JOIN without telling you.

In version 2 the condition is part of the matching. No employee of HR matches, but LEFT JOIN keeps HR anyway.

The rule: **a condition on the right table belongs in ON. A condition on the left table belongs in WHERE.**

## Counting after a LEFT JOIN

::use s05
::peek

## Finding what is missing

A LEFT JOIN with `IS NULL` finds rows that have no partner. This pattern is asked very often: customers without orders, students without marks, departments without employees.

```sql run
SELECT d.name
FROM dept d
LEFT JOIN emp e ON e.dept_id = d.id
WHERE e.id IS NULL;
```
```out
 name
------
 HR
```

Check the NULL on the primary key of the right table (`e.id`). It can never be NULL in a real row, so NULL there means “no match”.

## Self join: a table with itself

An employee’s manager is also an employee. So you use the same table twice, with two nicknames. Read `e` as “the employee” and `m` as “the manager”.

::use s10

## UNION is not a join

A join adds **columns**, side by side. UNION adds **rows**, one result under the other. Both queries need the same number of columns, with matching types.

- `UNION` removes duplicates, so it has to compare rows. That costs time.
- `UNION ALL` keeps everything and is faster. Use it when you know there are no duplicates, or when you want them.

::use s08

::care
A join can **multiply** rows. If one order has three items, joining orders with items gives three rows for that order. If you then write `SUM(order.total)`, you count the total three times. Always ask yourself: “how many rows on the right match one row on the left?”
::

::recap
- INNER keeps pairs. LEFT keeps the whole left table. FULL keeps both.
- The missing side is filled with NULL.
- A condition on the right table goes into ON, not into WHERE.
- LEFT JOIN with `IS NULL` finds rows without a partner.
- JOIN adds columns. UNION adds rows and removes duplicates. UNION ALL keeps them.
::

? b07* What are the types of joins?
= INNER JOIN returns only matching rows. LEFT JOIN returns all rows of the left table, with NULL where nothing matches. RIGHT JOIN is the opposite, FULL JOIN keeps both sides, and CROSS JOIN gives every combination.
I’ll use employees and departments. Five employees, one without a department. Three departments, and HR has no employees.

- **INNER JOIN** gives the four employees who have a department. The employee without a department and HR are both missing.
- **LEFT JOIN** from employees gives all five employees. The one without a department has NULL in the department column.
- **RIGHT JOIN** gives all departments, so HR appears with NULL as the employee. I normally write it as a LEFT JOIN with the tables swapped.
- **FULL JOIN** gives both the lonely employee and HR.
- **CROSS JOIN** has no condition and gives all combinations, 5 times 3, so 15 rows.

There is also the **self join**, where a table is joined with itself, for example to find each employee’s manager.
+ Which one is the default if I write only JOIN? :: INNER JOIN.
+ How do you do a FULL JOIN in MySQL? :: MySQL doesn’t have it. I combine a LEFT JOIN and a RIGHT JOIN with UNION.
~ matching rows, left table, NULL, both sides, self join
% 75

? q08* In a LEFT JOIN, does it matter if a condition is in ON or in WHERE?
= Yes. A condition in ON is part of the matching, so left rows stay. A condition on the right table in WHERE runs after the join and removes the rows with NULL, so the LEFT JOIN acts like an INNER JOIN.
The reason is the running order. The join runs first, and WHERE runs after it.

Suppose I want all departments with their employees who earn more than 55000. If I put `e.salary > 55000` into WHERE, a department without such an employee has NULL as the salary. `NULL > 55000` is unknown, so the row is removed. The department is lost, although I asked for a LEFT JOIN.

If I put the condition into ON, it only decides which employees match. If none matches, the department still appears, with NULL.

For an INNER JOIN there is no difference in the result.
+ What about a condition on the left table? :: That belongs in WHERE. In ON it wouldn’t remove left rows. It would only stop them from finding a partner.
~ after the join, NULL, unknown, acts like INNER JOIN
% 60

? q09 What is a self join? Give an example.
= A self join joins a table with itself, using two aliases. The usual example is finding each employee’s manager.
In the table `emp`, the column `manager_id` holds the id of another employee. To show the names of both, I need the table twice: once as the employee and once as the manager.

```sql
SELECT e.name AS employee, m.name AS manager
FROM emp e
JOIN emp m ON e.manager_id = m.id;
```

The aliases are necessary, because without them the database can’t know which `name` I mean. The top boss has no manager, so an inner join drops him. If I want to see him too, I use a LEFT JOIN.

The same idea finds employees who earn more than their manager. I add `WHERE e.salary > m.salary`.
~ same table, two aliases, manager_id
% 50

? q10 What is the difference between UNION and UNION ALL? And between UNION and JOIN?
= UNION removes duplicate rows, UNION ALL keeps them and is faster. UNION puts results under each other, while a JOIN puts columns side by side.
Both UNION forms need two queries with the same number of columns and matching types. The column names come from the first query.

`UNION` has to find duplicates, so the database sorts or hashes the rows. That costs time. `UNION ALL` just adds the second result to the first. If I know that there can’t be duplicates, I use `UNION ALL`.

A JOIN is something else. It connects two tables by a condition and makes the row wider. UNION makes the result longer.
+ Are two NULLs duplicates for UNION? :: Yes. For UNION, DISTINCT and GROUP BY, NULLs are treated as the same value.
~ removes duplicates, keeps, rows, columns
% 45

? q11* How do you find departments that have no employees?
= With a LEFT JOIN from departments to employees, and `WHERE e.id IS NULL`. `NOT EXISTS` works as well.
```sql
SELECT d.name
FROM dept d
LEFT JOIN emp e ON e.dept_id = d.id
WHERE e.id IS NULL;
```

The LEFT JOIN keeps every department. If a department has no employee, all columns of `e` are NULL. I check the primary key `e.id`, because it can never be NULL in a real row. So NULL there means that nothing matched.

The second way is `NOT EXISTS`, and it reads almost like English: give me the departments for which no employee exists.

I avoid `NOT IN` here. If one employee has NULL as the department, `NOT IN` returns nothing at all.
~ LEFT JOIN, IS NULL, primary key, NOT EXISTS
% 50
