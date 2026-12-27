> A container packs an app together with everything it needs, so it runs the same everywhere. Unlike a virtual machine, it shares the kernel of the host, so it’s small and starts in a second. CI/CD is the automatic way from a code change to production: build, test, deploy.

## “But it works on my machine”

Your laptop has Java 21, the server has Java 17. Your laptop has the right time zone, the server doesn’t. So the program runs for you and breaks for others. A container solves this by shipping the whole environment together with the program.

Think of shipping containers. The crane doesn’t care if there are bananas or phones inside. Every box has the same shape. In the same way, a server can run any container without knowing what’s in it.

## Container or virtual machine?

::dia 360x250 With virtual machines each app brings a complete guest system on a hypervisor. Containers share the kernel of the host through Docker | The difference is what each app has to bring.
text 88 16 | Virtual machines
text 272 16 | Containers
box 10 26 76 34 | App A | | on
box 92 26 76 34 | App B | | on
box 10 64 76 52 | Guest OS | gigabytes | no
box 92 64 76 52 | Guest OS | gigabytes | no
box 10 122 158 34 | Hypervisor
box 10 162 158 34 | Hardware
box 194 26 76 34 | App A | | on
box 276 26 76 34 | App B | | on
box 194 64 158 52 | Docker | only libraries, no OS
box 194 122 158 34 | one shared kernel | | ok
box 194 162 158 34 | Hardware
text 88 220 | starts in minutes | m
text 272 220 | starts in a second | m
text 88 240 | strong walls | m
text 272 240 | light, hundreds on one host | m
::

| | Virtual machine | Container |
|---|---|---|
| Contains | A whole operating system | The app and its libraries |
| Size | Gigabytes | Megabytes |
| Start | A minute or more | About a second |
| Separation | Very strong | Good, but the kernel is shared |
| Use it for | Different operating systems, strict security | Shipping and scaling apps |

In practice both are used together: containers run inside virtual machines.

## Docker in five words

- **Dockerfile:** the recipe.
- **Image:** the finished, unchangeable package. Like a class.
- **Container:** a running image. Like an object. From one image you can start many.
- **Registry:** the shop for images, such as Docker Hub.
- **Volume:** a place outside the container for data that must survive. Without it, the data is gone when the container is removed.

This is the Dockerfile of my project, shortened. It has two stages:

```text
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn package -DskipTests

FROM eclipse-temurin:21-jre-alpine
COPY --from=build /workspace/target/url-shortener-*.jar app.jar
USER appuser
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
```

The first stage has Maven and the whole JDK. The second takes only the finished JAR and a small Java. So the final image is smaller, and there’s less in it that an attacker could use. This is called a **multi-stage build**.

Two more lines are worth mentioning. `USER appuser` means that the app doesn’t run as root, so a break-in does less harm. `-DskipTests` is there because the tests have already run in GitHub Actions.

**Docker Compose** starts several containers together from one file. Your `docker compose up` starts 13 of them.

## Kubernetes: when there are hundreds

Compose works on one machine. If you have 200 containers on 20 machines, who restarts a broken one at three in the morning? **Kubernetes** does. You describe what you want, for example “five copies of the app”, and it makes sure that it’s always true.

- **Pod:** the smallest unit, usually one container.
- **Deployment:** “I want five of these pods”. It also updates them one by one, without a break.
- **Service:** one fixed address in front of the pods.

You haven’t used it, so say that. But you can explain it in these three words.

## CI/CD: the conveyor belt

::dia 360x250 Push, build, test, package as an image, deploy. If a test fails, the belt stops | Each step is a gate. If one fails, nothing goes further.
box 10 10 150 44 | 1. Push | code goes to GitHub
arrow 160 32 197 32
box 200 10 150 44 | 2. Build | compile | on
arrow 275 54 275 82
box 200 86 150 44 | 3. Test | unit, integration | on
arrow 200 108 163 108
box 10 86 150 44 | stop | the author gets a mail | no
arrow 275 130 275 158
box 200 162 150 44 | 4. Package | a Docker image | on
arrow 200 184 163 184
box 10 162 150 44 | 5. Deploy | users get it | ok
text 182 100 | red | m
text 180 236 | from a push to production without handwork | m
::

- **CI, continuous integration:** everyone puts their changes together often, at least daily. For each change, a server builds the project and runs all tests. So a mistake is found after minutes and not after weeks.
- **CD, continuous delivery:** each change that passes is ready for release. A person presses the button.
- **CD, continuous deployment:** nobody presses the button. It goes live by itself.

### How to release without fear

| Method | Idea |
|---|---|
| Rolling | Replace the servers one after another |
| Blue-green | The new version runs beside the old one. Then you switch all traffic, and you can switch back at once |
| Canary | First 5 percent of the users get the new version. If all is well, the others follow |

**DevOps** is the culture behind all this. The people who write the software are also responsible for running it. “You build it, you run it.”

::mine
GitHub Actions runs my tests on every pull request, some of them against real PostgreSQL, Redis and Kafka in containers. The website is deployed only if they pass. There’s also a workflow for the load test and a security check of the code with CodeQL. That is a complete CI pipeline.
::

::care
“Docker is a lightweight virtual machine” is a common sentence, but it’s wrong in the most important point. A container has no operating system of its own. It’s just a process that’s kept separate from others.
::

::try Improve this Dockerfile
It works. But there are at least three things that you’d change before production.

```text
FROM eclipse-temurin
COPY . .
RUN ./mvnw package
CMD java -jar target/app.jar
```
---
1. **No version.** `FROM eclipse-temurin` takes whatever is newest today. Write a fixed one, such as `eclipse-temurin:21`.
2. **One stage.** The final image contains the whole JDK, the source code and all of Maven’s files. Build in a first stage, and copy only the JAR into a small second one.
3. **It runs as root.** Create a user and switch to it with `USER`.
4. **`COPY . .` copies everything,** perhaps also a file with passwords. A `.dockerignore` file keeps such things out.

The Dockerfile at the top of this lesson already does the first three.
::

::recap
- Container: the app plus its libraries, on a shared kernel.
- Image is the class, container is the object.
- Data that must survive belongs in a volume.
- Kubernetes keeps many containers running on many machines.
- CI: build and test every change. CD: bring it to the users.
- Rolling, blue-green, canary.
::

? b19* What is the difference between a container and a virtual machine?
= A container packs the app with its libraries and shares the host’s kernel, so it’s small and starts fast. A virtual machine runs its own full operating system.
A **virtual machine** simulates a whole computer. On top of a hypervisor, each one has its own operating system. The separation is very strong, but each needs gigabytes and a minute or more to start.

A **container** is only a separated process on the host. It brings its own files and libraries but uses the kernel of the host. So it needs only megabytes and starts in about a second. I can run hundreds of them on one machine.

The big advantage is that it runs the same everywhere: on my laptop, in the test and in production.

I use a virtual machine when I need another operating system or very strict separation. In the cloud, containers usually run inside virtual machines.

My project starts 13 containers with one Docker Compose command.
+ What is the difference between an image and a container? :: The image is the finished package that doesn’t change. The container is a running copy of it. It’s like a class and an object.
+ What happens to the data when a container is removed? :: It’s gone, unless it’s stored in a volume.
~ shared kernel, libraries, own operating system, small, fast
% 75

? b20* What is CI/CD?
= Continuous integration builds and tests every change automatically. Continuous delivery then brings it to the users with little or no manual work.
With **CI**, everybody merges small changes often. For each one, a server compiles the project and runs the tests. If something breaks, we know within minutes which change did it. Without it, several people work for weeks, and putting everything together at the end is a nightmare.

With **continuous delivery**, each version that passes the tests is ready to go live, and a person decides when. With **continuous deployment**, it goes live automatically.

In my project, GitHub Actions does this. On every pull request it runs the tests, also with real PostgreSQL, Redis and Kafka in containers. The website is deployed only if everything is green.
+ How do you release without a break for the users? :: With a rolling update, one server after another, or with blue-green: the new version runs next to the old one, and I switch the traffic.
+ What do you do if a release is bad? :: Go back to the previous version first, and look for the cause afterwards.
~ automatic, build, test, every change, deploy
% 60

? c03 What is Kubernetes? Have you used it?
= Kubernetes runs containers on many machines. I say how many copies I want, and it starts, restarts and moves them.
Docker starts a container. But if there are hundreds of them on many machines, someone must decide where each one runs, restart the broken ones, and connect them. Kubernetes does this.

I describe the wanted state in a file, for example five copies of my app. If one dies, Kubernetes starts a new one. If there’s more load, it can add copies.

The basic words are: a **pod** is the smallest unit, usually with one container. A **deployment** keeps the right number of pods running and updates them step by step. A **service** gives them one stable address.

My project has 13 containers on one machine, and for that Docker Compose is enough.
~ many machines, wanted state, pod, deployment, service
% 60
