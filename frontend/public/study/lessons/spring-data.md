> JPA is Java’s standard for storing objects in a relational database, and Hibernate is the library that does the work. Spring Data writes the repository code for me. `@Transactional` runs a method as one unit: either everything is saved or nothing.

## From rows to objects

A database has tables with rows. Java has classes with objects. Without help, you write SQL and copy each column by hand into a field. **ORM**, object-relational mapping, does this for you.

Three names that students mix up:

| | What it is | Compare it with |
|---|---|---|
| JPA | A standard. Only interfaces and annotations | The rules of a game |
| Hibernate | A library that implements JPA | A team that plays |
| Spring Data JPA | Spring’s help on top. It creates the repositories | The coach who organises everything |

## An entity

This is your real class, shortened.

```java
@Entity
@Table(name = "links")
public class Url {

    @Id
    private Long id;

    @Column(name = "short_code", nullable = false, unique = true)
    private String shortCode;

    @Column(name = "long_url", nullable = false)
    private String longUrl;

    @Column(name = "expires_at")
    private Instant expiresAt;
}
```

`@Entity` says: objects of this class are rows. `@Id` marks the primary key. `@Column` gives the name and the rules of a column.

## A repository without code

```java
public interface UrlRepository extends JpaRepository<Url, Long> {
    Optional<Url> findByShortCode(String shortCode);
}
```

It’s only an interface. Who implements it? Spring Data does, at the start of the app. `JpaRepository` brings `save`, `findById`, `findAll` and `deleteById`. And from the **name** `findByShortCode`, Spring builds the query `SELECT … WHERE short_code = ?`.

If the query gets complicated, you write it yourself with `@Query`.

## @Transactional

Think of a bank transfer. Take 500 from Asha, give 500 to Ravi. If the program crashes in between, 500 rupees are gone. Both steps must belong together.

```java
@Transactional
public void transfer(Long from, Long to, int amount) {
    accounts.withdraw(from, amount);
    accounts.deposit(to, amount);
}
```

Spring starts a transaction before the method and saves everything at the end, with a **commit**. If a `RuntimeException` comes out of the method, it undoes everything, with a **rollback**.

### How does it work? The proxy

Spring doesn’t give you your own object. It gives you a **proxy**, a wrapper that looks the same.

::dia 360x196 The caller talks to a proxy. The proxy begins a transaction, calls your method, and commits or rolls back | The proxy stands in front of your object.
box 6 62 78 46 | Caller
arrow 84 85 111 85
group 114 10 240 176 | proxy made by Spring
box 130 40 208 30 | 1. begin transaction | | on
box 130 78 208 38 | 2. your transfer()
box 130 124 208 30 | 3. commit or roll back | | on
text 234 174 | same methods, a bit more work | m
::

If you know this picture, you can explain the three famous traps:

1. **A call inside the same class doesn’t start a transaction.** `this.transfer()` goes directly to your object and not through the proxy.
2. **A checked exception doesn’t roll back** by default. Only `RuntimeException` and `Error` do. You can change it with `rollbackFor = Exception.class`.
3. **It works on public methods.** A private method can’t be reached by the proxy.

And one more: if you **catch** the exception inside the method, Spring never sees it. It commits, although something went wrong.

## Lazy loading and the N+1 problem

Suppose an author has many books. When you load the author, should all the books come too? With **lazy** loading they come only when you ask for them. With **eager** loading they come at once.

Lazy is usually better, but it has a trap. You load 100 authors with one query. Then you print the books of each one. Hibernate now sends **one more query for each author**. In total that’s 101 queries: 1 + N.

The solution is to say in advance that you want both: `SELECT a FROM Author a JOIN FETCH a.books`. That’s one single query.

::mine
My click consumer has `@Transactional("analyticsTransactionManager")`. The name is there because there are several databases, and each one has its own transactions. Inside, the event ID and the count are saved together, or not at all.

The counters use a direct `UPDATE … SET clicks = clicks + 1`, written with `@Query`. If I loaded the object, added one and saved it, two consumers at the same time could lose a click.
::

::care
Don’t say “JPA and Hibernate are the same”. JPA is the standard, and Hibernate is one implementation of it. Your code uses JPA’s annotations, so in theory you could change the implementation.
::

::try Why is nothing rolled back?
The payment fails, but the order is still saved. `PaymentException` is a checked exception. Find **two** reasons why the transaction isn’t undone.

```java
@Transactional
public void placeOrder(Order order) {
    orders.save(order);

    try {
        payments.charge(order);
    } catch (PaymentException error) {
        log.warn("Payment failed");
    }
}
```
---
1. The method **catches** the exception and ends normally. Spring never sees a problem, so it commits.
2. Even without the `catch`, Spring wouldn’t roll back, because `PaymentException` is **checked**. By default, only `RuntimeException` and `Error` cause a rollback.

The repair: remove the `catch`, and either make it an unchecked exception or write `@Transactional(rollbackFor = PaymentException.class)`.

There is a third problem, and good candidates mention it. If `charge()` calls another company over the network, no rollback of your database can undo that.
::

::recap
- JPA is the standard, Hibernate does the work, Spring Data creates the repositories.
- `@Entity` is a table, `@Id` is the primary key.
- A query can be made from a method name.
- `@Transactional`: commit at the end, rollback after a RuntimeException.
- It works through a proxy, so a call inside the same class doesn’t count.
- N+1: one query for the list and one more for each element. Solve it with JOIN FETCH.
::

? j34* What does @Transactional do?
= It runs a method in one database transaction. If the method ends normally, everything is saved. If a RuntimeException is thrown, everything is rolled back.
A transaction means all or nothing. The example is a bank transfer: the money must leave one account and arrive on the other, or nothing may happen.

Spring puts a proxy around my object. When someone calls the method, the proxy starts a transaction, calls my code, and then commits. If a runtime exception comes out, it rolls back.

This explains some traps. If I call the method from inside the same class, the call doesn’t go through the proxy, so there is no transaction. A checked exception doesn’t cause a rollback by default. And if I catch the exception myself, Spring doesn’t see it and commits.

In my project, the consumer saves the event ID and adds the click in one transaction. So a click can’t be counted twice, and it can’t be lost between the two steps.
+ What is propagation? :: It says what happens if there is already a transaction. The default, `REQUIRED`, joins the existing one. `REQUIRES_NEW` starts its own.
+ What does readOnly = true do? :: It tells Hibernate that nothing will change. That saves work and prevents mistakes.
~ all or nothing, commit, rollback, proxy, RuntimeException
% 90

? j78* What is the difference between JPA and Hibernate?
= JPA is a standard that defines annotations and interfaces. Hibernate is a library that implements it and does the real work.
JPA, the Jakarta Persistence API, says how Java objects are mapped to tables: `@Entity`, `@Id`, the `EntityManager`. But it has no code that talks to a database.

Hibernate is the most popular implementation. It creates the SQL, turns rows into objects, and remembers which objects have changed. There are others, such as EclipseLink.

Spring Data JPA is one more layer on top. I write only an interface, such as `UrlRepository`, and Spring creates the class. It even builds queries from method names.

So my code uses Spring Data, which uses JPA, which is done by Hibernate, which uses JDBC to talk to PostgreSQL.
+ What is JDBC? :: The basic Java interface for databases. I write SQL and read the columns myself. Hibernate uses it underneath.
~ standard, implementation, @Entity, repository
% 60

? j79 What is the N+1 problem?
= I load a list with one query, and then the ORM sends one more query for each element to get its related data. For 100 elements that is 101 queries.
It comes from lazy loading. I load 100 authors with one query. In a loop I read `author.getBooks()`. The books aren’t there yet, so Hibernate asks the database for each author separately.

It’s easy to miss, because with three authors on my laptop everything is fast. With real data the page takes seconds.

I find it by turning on the SQL log and counting the queries. I fix it with a `JOIN FETCH`, which loads authors and books in one query, or with an `@EntityGraph`.
+ Why not simply use eager loading? :: Then the books are always loaded, even when nobody needs them. And with some queries, the extra queries still happen.
~ lazy loading, one query for each, JOIN FETCH
% 60
