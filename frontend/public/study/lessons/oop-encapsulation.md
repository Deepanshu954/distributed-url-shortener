> Encapsulation means keeping an object’s data private and letting other code use it only through methods. So the object controls its own state, and it can refuse a change that breaks its rules.

## The problem it solves

Look at a class whose field is open to everyone.

```java
class Account {
    int balance;
}

account.balance = -5000;      // nothing stops this
```

Any code, in any file, can make the balance negative. You can write “balance must not be negative” in a document, but the program doesn’t enforce it.

Now close the field and open two methods.

```java run
class Account {
    private int balance;

    void deposit(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Deposit must be positive");
        }
        balance += amount;
    }

    void withdraw(int amount) {
        if (amount > balance) {
            throw new IllegalStateException("Not enough money");
        }
        balance -= amount;
    }

    int getBalance() {
        return balance;
    }
}

Account account = new Account();
account.deposit(500);

try {
    account.withdraw(900);
} catch (IllegalStateException error) {
    System.out.println(error.getMessage());
}

System.out.println(account.getBalance());
```
```out
Not enough money
500
```

The rule “the balance is never negative” is now true everywhere, because there is only one way in. A rule like this, which must always hold for an object, is called an **invariant**. Protecting invariants is the real purpose of encapsulation.

::dia 360x196 Other classes reach the private balance only through deposit, withdraw and getBalance | Every change passes through a method, so the check can’t be skipped.
box 6 66 92 56 | Other;classes
group 146 8 208 176 | Account
box 156 36 118 34 | deposit() | | ok
box 158 80 116 34 | withdraw() | | ok
box 158 124 116 34 | getBalance() | | ok
box 284 74 66 46 | balance | private | no
arrow 98 88 156 54
arrow 98 94 156 97
arrow 98 100 156 140
::

## Three things you gain

1. **Control.** Wrong values are rejected at the door.
2. **Freedom to change the inside.** Suppose you later store the balance in paise, not rupees. You change `getBalance()` to divide by 100. No other class notices.
3. **Easier debugging.** If the balance is wrong, only the methods of `Account` could have done it.

## Getters and setters are not enough

This is the part most students miss. If you make a field private and then add a plain setter, you have changed nothing.

```java
private int balance;

public void setBalance(int balance) {
    // anyone can still set -5000
    this.balance = balance;
}
```

The field is private, but the object has no control. Good encapsulation gives methods with a meaning, such as `deposit` and `withdraw`, and adds a setter only when changing the value freely is really allowed.

There is a second leak. If a getter returns a list, the caller gets the *same* list and can change it.

```java run
class Team {
    private final List<String> members = new ArrayList<>(List.of("Asha", "Ravi"));

    List<String> getMembersUnsafe() {
        return members;
    }

    List<String> getMembers() {
        return List.copyOf(members);
    }
}

Team team = new Team();
team.getMembersUnsafe().clear();

System.out.println(team.getMembers());
```
```out
[]
```

The team lost its members, although the field is `private final`. Return a copy, as `getMembers()` does.

## The four access levels

| Modifier | Same class | Same package | Subclass elsewhere | Everywhere |
|---|---|---|---|---|
| `private` | yes | no | no | no |
| none (default) | yes | yes | no | no |
| `protected` | yes | yes | yes | no |
| `public` | yes | yes | yes | yes |

Start with `private` and open only what others need. Making something public later is easy. Making it private later breaks everyone who used it.

::mine
`SnowflakeIdGenerator` keeps its last timestamp and its sequence number private. Other classes can only call `nextId()`. If another class could set the sequence back to zero, the app could create the same ID twice, and two links would get the same short code. The invariant here is “never give the same ID twice”.
::

::care
“Encapsulation means getters and setters” is a weak answer. Say that it means the object **controls** its data. Getters and setters are only one tool for it.
::

::try Protect the marks
In this class, anyone can write `student.marks = 900`. Change it so that marks are always between 0 and 100. A wrong value must be refused, and the old one must stay.

```java
class Student {
    public int marks;
}
```
---
```java run
class Student {
    private int marks;

    void setMarks(int newMarks) {
        if (newMarks < 0 || newMarks > 100) {
            throw new IllegalArgumentException("Marks must be 0 to 100: " + newMarks);
        }
        marks = newMarks;
    }

    int getMarks() {
        return marks;
    }
}

Student student = new Student();
student.setMarks(72);

try {
    student.setMarks(900);
} catch (IllegalArgumentException error) {
    System.out.println(error.getMessage());
}

System.out.println(student.getMarks());
```
```out
Marks must be 0 to 100: 900
72
```

The check comes **before** the assignment. If you assigned first and checked afterwards, the wrong value would already be in the object. The invariant is “marks are between 0 and 100”. Say this word in the interview.
::

::recap
- Fields are private, and methods are the only way in.
- The purpose is to protect a rule that must always hold, called an invariant.
- A setter without a check gives no protection.
- Return a copy of a list, not the list itself.
- `private`, default, `protected`, `public`: from most closed to most open.
::

? j02* What is encapsulation?
= Encapsulation is keeping data private inside an object and allowing changes only through its methods, so the object can protect its own rules.
Encapsulation means that an object’s fields are private, and other classes work with them only through methods. The purpose is control.

Take a bank account. If `balance` is public, any code can make it negative. If it is private, the only ways to change it are `deposit()` and `withdraw()`, and `withdraw()` refuses when the money isn’t there. So the rule “balance is never negative” holds in the whole program. Such a rule is called an invariant.

It also lets me change the inside later. If I store the balance in another way, only this class changes, because others call the methods.

In my URL shortener, `SnowflakeIdGenerator` keeps its last timestamp and its sequence private. Other classes can only call `nextId()`. If they could reset the sequence, two links might get the same ID.
+ How do you achieve it in Java? :: Private fields, methods that check their input, and no unnecessary setters. For lists, I return a copy.
+ Is a class with private fields and public setters encapsulated? :: Only weakly. If the setter accepts everything, anyone can still break the object. The method must protect the rule.
~ private, methods, control, invariant
% 60

? j52 What are the access modifiers in Java?
= There are four. From closed to open: `private`, default, `protected` and `public`.
- `private`: only the same class can use it. I use this for fields.
- Default, when I write no modifier: any class in the same package can use it.
- `protected`: the same package, and also subclasses in other packages.
- `public`: every class can use it.

My rule is to start with `private` and open a member only when another class needs it. That way I can change the inside freely. If something is public, other code may depend on it, and then changing it is expensive.

One detail is often asked. A top-level class can only be `public` or default. `private` and `protected` are allowed only for a class written inside another class.
+ What is the difference between default and protected? :: Both allow the same package. `protected` also allows subclasses in other packages.
~ private, default, protected, public, package, subclass
% 45

? j53 Is encapsulation the same as data hiding?
= They’re close, but not the same. Data hiding means others can’t reach the field. Encapsulation is wider: data and the methods for it are kept together, with controlled access.
Data hiding is one part of encapsulation. It means making the field private, so that nobody outside can touch it.

Encapsulation is the bigger idea. It joins the data and the methods that work on it in one unit, the class, and it decides how others may use them. Hiding the balance is data hiding. Hiding the balance *and* giving `deposit()` and `withdraw()` that protect the rule is encapsulation.

A class could have private fields and careless setters. Then the data is hidden, but the object still has no control, so the encapsulation is weak.
~ private, one unit, controlled access
% 45
