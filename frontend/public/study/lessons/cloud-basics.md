> Cloud computing means renting computers, storage and services over the internet, and paying only for what you use. IaaS rents you machines, PaaS runs your code, and SaaS gives you a finished product. When traffic grows, you scale up with a bigger machine or scale out with more machines.

## Why not buy your own servers?

A shop buys ten servers for the big sale in October. During the other eleven months, eight of them stand around, use electricity and get old. If the sale is even bigger than expected, ten aren’t enough, and new ones need weeks to arrive.

With the cloud, the shop rents two servers normally and fifty for three days. It pays by the hour. That’s called **elasticity**.

The advantages in one line each:

- **No big purchase** at the start. You pay as you go.
- **Fast:** a new server in a minute.
- **Elastic:** more when you need it, less when you don’t.
- **All over the world:** you can run your app near your users.

And the disadvantages, which good candidates also mention: the bill can surprise you, you depend on one provider (**vendor lock-in**), and some data must by law stay in the country.

## IaaS, PaaS, SaaS: who does the work?

Think of pizza. You can buy the ingredients and use your own oven at home. You can order it and eat it at your own table. Or you go to a restaurant and do nothing at all.

::dia 360x262 For each model, which layers you manage: with IaaS the app, runtime and system, with PaaS only the app, with SaaS nothing | Blue is your work. The rest is done by the provider.
text 66 16 | IaaS
text 180 16 | PaaS
text 294 16 | SaaS
box 14 26 104 38 | app | | on
box 14 68 104 38 | runtime | | on
box 14 110 104 38 | system | | on
box 14 152 104 38 | hardware
box 128 26 104 38 | app | | on
box 128 68 104 38 | runtime
box 128 110 104 38 | system
box 128 152 104 38 | hardware
box 242 26 104 38 | app
box 242 68 104 38 | runtime
box 242 110 104 38 | system
box 242 152 104 38 | hardware
text 66 214 | EC2 | c
text 180 214 | Render | c
text 294 214 | Gmail | c
text 66 236 | rent a machine | m
text 180 236 | bring your code | m
text 294 236 | just use it | m
text 180 256 | less freedom, less work → | m
::

| | You manage | Example |
|---|---|---|
| IaaS, infrastructure as a service | The system, the runtime, the app | AWS EC2, Google Compute Engine |
| PaaS, platform as a service | Only the app and its data | Render, Heroku, AWS Elastic Beanstalk |
| SaaS, software as a service | Nothing, you’re a user | Gmail, Salesforce |

There’s a fourth word, **FaaS** or *serverless*: you upload a single function, and it runs only when something happens. AWS Lambda is an example. You pay for each call. There are still servers, but you never see them.

### Public, private, hybrid

**Public** cloud: you share the provider’s hardware with other customers. **Private**: the cloud belongs to one company alone. Banks like that. **Hybrid**: a mix, for example customer data at home and the website in the public cloud.

## AWS in ten names

These are the ones to know first.

| Service | What it is | In my project it would be |
|---|---|---|
| EC2 | Virtual machines | A place for the app |
| S3 | Storage for files | The website’s files |
| RDS | Managed databases | PostgreSQL |
| ElastiCache | Managed Redis | The cache |
| Lambda | Functions without a server | – |
| ECS / EKS | Runs containers / Kubernetes | The app nodes |
| ELB | Load balancer | nginx |
| VPC | Your own private network | Around everything |
| IAM | Who may do what | Access rights |
| CloudWatch | Logs and metrics | Prometheus and Grafana |

**Region and availability zone.** A region is a place, such as Mumbai. Each region has several availability zones, which are separate data centres with their own power. If you run your app in two zones, a fire in one doesn’t stop you.

**Shared responsibility.** AWS is responsible for the security *of* the cloud: buildings, hardware. You’re responsible for security *in* the cloud: your data, passwords and settings. A public S3 bucket with customer data is the customer’s mistake, not Amazon’s.

## Scaling

**Vertical, scale up:** a bigger machine. Simple, no change in the code. But there’s a biggest machine, and if it breaks, everything stops.

**Horizontal, scale out:** more machines behind a **load balancer**. There’s almost no limit, and if one breaks, the others go on. But your app must be **stateless**. If a user’s shopping cart is in the memory of server 1, server 2 doesn’t know it.

::dia 360x196 A load balancer spreads requests over three app servers that share one database and one Redis | Each server can answer each request, because the data is somewhere else.
box 6 74 74 46 | Users
arrow 80 97 101 97
box 104 68 84 58 | Load;balancer | | on
arrow 188 84 217 36
arrow 188 97 217 97
arrow 188 110 217 158
box 220 14 62 42 | app 1
box 220 76 62 42 | app 2
box 220 138 62 42 | app 3
arrow 282 36 301 82
arrow 282 97 301 97
arrow 282 158 301 112
box 304 72 52 50 | data | | ok
::

A load balancer does two things. It spreads the requests, for example in turn (**round robin**) or to the server with the fewest connections. And it asks each server regularly “are you alive?”. That’s a **health check**. A server that doesn’t answer gets no more requests.

**Auto scaling** adds servers when the load rises and removes them when it falls.

::mine
The free demo runs on Render, which is a PaaS, and on Neon, a managed database.

The app is ready for scaling out. The nodes are stateless, nginx balances between two of them, and the failure test showed that one can die.
::

::care
“The cloud is cheaper” isn’t always true. For a constant, high load, own machines can cost less. The cloud is strong when the load changes or when you need to start quickly.
::

::try Which model? And is it ready to grow?
First: IaaS, PaaS, SaaS or FaaS?

1. You write a text in Google Docs.
2. You rent a virtual machine and install Java on it.
3. You push your code, and the platform builds and runs it.
4. A small function runs each time someone uploads a photo.

Second: an app stores logins in its own memory and uploaded photos on its own disk. Now it should run on three servers. What must change?
---
1. SaaS. 2. IaaS. 3. PaaS. 4. FaaS, also called serverless.

The app isn’t stateless, so two things go wrong. A user logs in on server 1, the next request goes to server 2, and he’s logged out. And a photo that was uploaded to server 1 can’t be found on server 3.

The repair: put the sessions into Redis and the photos into a shared store such as S3. Then every server can answer every request.
::

::recap
- Cloud: rent, pay for what you use, grow and shrink.
- IaaS: a machine. PaaS: a place for your code. SaaS: a finished product.
- Region: a place. Availability zone: a separate data centre in it.
- Scale up: bigger. Scale out: more, and the app must be stateless.
- Load balancer: spreads requests and checks health.
::

? b18* What is cloud computing? What are IaaS, PaaS and SaaS?
= Renting computing power, storage and services over the internet, and paying for what I use. With IaaS I rent machines, with PaaS I bring only the code, and with SaaS I use a finished product.
The cloud means that I don’t buy servers. I rent them from a provider such as AWS, get them within minutes, and give them back when I don’t need them. So I don’t have to guess today how much I’ll need next year.

The three models differ in who does the work.

- **IaaS:** I get a virtual machine, for example EC2. I install and update the system and my software.
- **PaaS:** I bring my code, and the platform runs it. Render is an example, and my project’s demo runs there.
- **SaaS:** I use a finished program in the browser, such as Gmail.

From IaaS to SaaS, I have less work, but also less control.
+ What is the difference between public, private and hybrid cloud? :: In the public cloud, many customers share the provider’s hardware. A private cloud belongs to one company. Hybrid mixes both, for example when sensitive data must stay at home.
+ What are the disadvantages? :: The costs are hard to predict, I depend on a provider, and there can be legal rules about where the data is stored.
~ rent, pay for use, machine, platform, finished product
% 75

? b21* What is the difference between horizontal and vertical scaling?
= Vertical means a bigger machine. Horizontal means more machines behind a load balancer. Horizontal has no hard limit, but the app must be stateless.
**Vertical scaling:** I give the server more processor and memory. The code doesn’t change. But there is a limit, it gets expensive, often I need a restart, and there’s still only one machine that can fail.

**Horizontal scaling:** I add more servers, and a load balancer spreads the requests. If one fails, the others go on. The condition is that a server doesn’t keep data about a user in its own memory. Sessions and caches must be in a shared place, such as Redis.

App servers are easy to scale horizontally. Databases are harder. There I use read replicas first, and sharding only if it’s really necessary.

My project scales out: two stateless app nodes behind nginx.
+ What is auto scaling? :: The platform adds servers when the load rises, for example above 70 percent CPU, and removes them later.
~ bigger, more machines, load balancer, stateless
% 60

? c01 What does a load balancer do?
= It spreads requests over several servers and checks whether they’re healthy. So no server is overloaded, and a broken one gets no more requests.
It stands in front of the servers, and the users see only its address.

It can choose in several ways. **Round robin** goes in turn. **Least connections** takes the server with the least work. **IP hash** always sends the same user to the same server.

With **health checks** it asks each server regularly. If one doesn’t answer, it’s taken out until it’s well again. So I can also update the servers one after another, without a break for the users.

In my project, nginx does this for two app nodes. In the failure test, one node was killed, and no redirect failed.
+ What is the difference between a load balancer on layer 4 and layer 7? :: Layer 4 looks only at IP address and port, and it’s very fast. Layer 7 understands HTTP, so it can send `/images` to other servers than `/api`.
~ spreads, round robin, health check, one address
% 60

? c02 What are a region and an availability zone in AWS?
= A region is a geographic place, such as Mumbai. An availability zone is a separate data centre, or a group of them, inside a region, with its own power and network.
I choose the region near my users, so that the way is short, and sometimes because the law says that the data must stay in the country.

Inside the region I use at least two availability zones. They’re connected by a very fast network, but they don’t share power or cooling. If one fails, my app goes on in the other.

A typical setup is a load balancer in front, app servers in two zones, and a database with a standby copy in the second zone.
~ place, data centre, two zones, failure
% 45
