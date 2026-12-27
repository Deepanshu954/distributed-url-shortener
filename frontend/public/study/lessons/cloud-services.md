> A monolith is one application that is built and deployed as a whole. With microservices, the application is split into small services that run and grow separately and talk over the network. You gain independence, and you pay for it with the problems of a distributed system.

## One shop, two ways to build it

An online shop has users, products, orders and payments.

::dia 360x284 In a monolith all modules are in one program with one database. With microservices each module is a program with its own database, connected by a network | The same functions. The difference is where the walls are.
text 88 16 | Monolith
group 10 26 156 170 |
box 22 38 132 32 | users
box 22 74 132 32 | products
box 22 110 132 32 | orders
box 22 146 132 32 | payments
arrow 88 196 88 220
box 34 224 108 38 | one database | | on
text 272 16 | Microservices
box 194 38 76 40 | users
box 278 38 76 40 | products
box 194 132 76 40 | orders
box 278 132 76 40 | payments
box 202 84 60 28 | DB | | on
box 286 84 60 28 | DB | | on
box 202 178 60 28 | DB | | on
box 286 178 60 28 | DB | | on
text 272 230 | they talk over the network | m
text 272 248 | with REST or events | m
::

In the monolith, “orders” calls “payments” with a normal method call. It takes nanoseconds and can’t get lost. With microservices, it’s a request over the network. It takes milliseconds, it may fail, and it may arrive twice.

## What you gain, and what you pay

| | Monolith | Microservices |
|---|---|---|
| Start | Quick and simple | A lot of setup |
| Deploying | Everything together | Each service alone |
| Scaling | The whole program | Only the part that needs it |
| A bug in one part | Can stop everything | The others may go on |
| Teams | Get in each other’s way | Each owns its service |
| Technology | One for all | Each team can choose |
| A transaction over two parts | Easy, one database | Hard |
| Finding a mistake | One log | Follow the request through ten services |

Read the last two lines again. They are the reason why many companies regret an early change.

## The hard parts of microservices

**1. Transactions.** An order must reserve the product *and* take the money. These are now two databases, and no transaction covers both. The usual answer is a **saga**: each step has a counter-step. If the payment fails, a second step cancels the reservation.

**2. One slow service slows down everybody.** If “payments” hangs, “orders” hangs, and then the website hangs. That’s where **timeouts** and **circuit breakers** come in.

**3. Who is where?** Servers come and go. A **service discovery** keeps the current addresses.

**4. One door for the outside.** The app on the phone shouldn’t know ten addresses. An **API gateway** takes all requests, checks the login, and passes them on.

**5. What happened to this request?** Each request gets an ID at the door, and every service writes it into its log. That’s **distributed tracing**.

### Talking to each other

- **Synchronous:** ask and wait, with REST or gRPC. Simple, but both must be alive.
- **Asynchronous:** send an event, with Kafka or RabbitMQ, and go on. The other one can be down for a moment. But the data is up to date only a little later: **eventual consistency**.

## Which one should you take?

Start with a monolith that has clear modules inside. Split a part off when there’s a real reason: it needs much more power than the rest, or a separate team works on it, or it must be released much more often.

::mine
My project is **one Spring Boot application**, so a monolith, and that’s right for its size. But it already uses ideas from the other world: events with Kafka, a separate database for statistics, circuit breakers, an ID for each request (`RequestIdFilter`), and two nodes behind a load balancer.

If I had to split it, the first service would be the click counter. It already gets its work only through events and has its own database.
::

::care
Don’t call a project “microservices” if it isn’t. The interviewer will ask how the services talk to each other, and you’d have to take it back. “A monolith with asynchronous processing” is correct, and it sounds like somebody who knows the difference.
::

::try What would you split off?
A shop is one big monolith. Which of these are good reasons to take a part out and make it a service of its own?

1. The search gets a hundred times more requests than everything else.
2. Creating an invoice as a PDF takes ten seconds, and the customer has to wait.
3. The payment team wants to release every day, and the others once a month.
4. Microservices are modern.
---
1. **Good reason.** Then you can add servers only for the search.
2. **Not necessarily.** The real problem is that the customer waits. A message in a queue and a worker in the background solve it. The worker can even be part of the same program.
3. **Good reason.** Teams with a different speed get in each other’s way in one program.
4. **No reason.** You’d pay the whole price and gain nothing.

With each split, say what you pay: network calls, no common transaction, harder debugging.
::

::recap
- Monolith: one program, one deployment. Good to start with.
- Microservices: small, independent, each with its own database.
- The price: network, no common transaction, harder to debug.
- Saga, circuit breaker, API gateway, service discovery, tracing.
- Split only for a real reason.
::

? b22* What is the difference between a monolith and microservices?
= A monolith is one application that I deploy as a whole. It’s simple to start with. Microservices are small services that deploy and scale separately, but I pay with network calls and harder debugging.
In a **monolith**, all parts run in one process and usually share one database. A call from one part to another is a normal method call. A transaction can cover everything. It’s easy to start, test and debug. When it gets very big, teams disturb each other, and a small change means deploying everything.

With **microservices**, each part is its own program with its own database. A team can release its service whenever it wants, and I can scale only the busy one.

The price is that the parts now talk over the network. Calls can be slow, fail or arrive twice. There’s no transaction over two services. And to find a mistake, I must follow a request through many logs.

I’d start with a monolith with clear modules, and split off a part only when there’s a real reason.

My own project is a monolith, one Spring Boot application, but it processes the clicks asynchronously through Kafka.
+ How do microservices keep their data consistent? :: Not with one transaction. They use events and a saga: each step has a step that undoes it. The data fits together after a short time.
+ Why should each service have its own database? :: Otherwise they depend on each other through the tables. Nobody could change a table without asking everyone.
~ one deployment, separate, network calls, own database, debugging
% 90

? c04 What is an API gateway?
= It’s the single entrance for all clients. It passes each request to the right service, and it does common jobs such as checking the login and limiting the rate.
Without it, the phone app would have to know the address of every service, and each service would have to check the login by itself.

With a gateway, the client knows one address. The gateway looks at the path and sends `/orders` to the order service and `/products` to the product service. It can also end HTTPS, limit the number of requests, write logs, and join several answers into one.

The danger is that it becomes a bottleneck or a single point of failure. So I run more than one.
~ one entrance, routes, login, rate limit
% 45

? c05 How would you design a system so that one failing service doesn’t stop everything?
= With timeouts, circuit breakers, more than one copy of each part, and asynchronous messages for everything that doesn’t have to happen immediately.
1. **No waiting without a limit.** Each call has a short timeout.
2. **Circuit breaker.** If a service fails again and again, I stop calling it for some seconds.
3. **A plan B.** Without the recommendation service, the shop shows bestsellers. In my project, without Redis the app reads the database.
4. **More than one copy** of each part, best in two availability zones, behind a load balancer.
5. **Asynchronous where possible.** Sending an email or counting a click can wait. An event in Kafka is kept until the service is back.
6. **Test it.** I switch parts off on purpose. In my project, I stopped the replicas, Redis, Kafka and one app node under load, and no redirect failed.
~ timeout, circuit breaker, plan B, copies, events, test
% 90
