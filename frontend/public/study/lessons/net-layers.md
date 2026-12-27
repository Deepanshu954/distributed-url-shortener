> Network software is built in layers. Each layer does one job, uses the layer below it, and doesn’t need to know how that one works. TCP makes a reliable connection that delivers everything in order. UDP only sends packets, without any promise, and is faster.

## Why layers?

You write a letter to a friend in another city. You care about the words. The post office cares about the address. The driver cares about the road. If the driver takes a train and not a truck, your letter doesn’t change.

Networks work in the same way. Your browser doesn’t know if you use Wi-Fi or a cable. Because each layer has one job, one of them can be replaced without touching the others.

## The OSI model

It has seven layers. The TCP/IP model, which the internet really uses, has four. Learn them from the top, with one example for each.

| OSI layer | Its job | Example | In TCP/IP |
|---|---|---|---|
| 7 Application | What the program wants | HTTP, DNS, SMTP | Application |
| 6 Presentation | Format, encryption | TLS, JPEG | Application |
| 5 Session | Opens and closes a conversation | – | Application |
| 4 Transport | From program to program, with ports | TCP, UDP | Transport |
| 3 Network | From computer to computer, across networks | IP, routers | Internet |
| 2 Data link | To the next device | Ethernet, Wi-Fi, switches | Network access |
| 1 Physical | Bits on the wire or in the air | Cable, radio | Network access |

A sentence to remember the order from 7 to 1: **A**ll **P**eople **S**eem **T**o **N**eed **D**ata **P**rocessing.

### What happens on the way down

Each layer puts the data into its own envelope. This is called **encapsulation** (the word is the same as in OOP, but the meaning is different).

::dia 360x214 HTTP data is wrapped by TCP with ports, then by IP with addresses, then by Ethernet with MAC addresses | An envelope in an envelope in an envelope. The receiver opens them in the opposite order.
box 224 8 130 38 | HTTP data | | on
box 150 58 70 38 | TCP | ports
box 224 58 130 38 | HTTP data | | on
box 76 108 70 38 | IP | addresses
box 150 108 70 38 | TCP
box 224 108 130 38 | HTTP data | | on
box 4 158 68 38 | Ethernet | MAC
box 76 158 70 38 | IP
box 150 158 70 38 | TCP
box 224 158 130 38 | HTTP data | | on
text 110 31 | application | m
text 70 81 | transport | m
text 34 131 | network | m
::

### Three kinds of address

| Address | Layer | Compare it with | Example |
|---|---|---|---|
| Port | 4 | The person in the house | 443 for HTTPS |
| IP address | 3 | The address of the house. It can change | 142.250.77.46 |
| MAC address | 2 | The serial number of the device. It’s built in | 3c:22:fb:a1:09:7e |

A **switch** works with MAC addresses inside one network. A **router** works with IP addresses and connects networks.

## TCP: a phone call

Before data flows, both sides agree that they can hear each other. That’s the **three-way handshake**.

::dia 360x226 The client sends SYN, the server answers SYN-ACK, the client sends ACK, then data flows and each part is confirmed | “Can you hear me?” “Yes, can you hear me?” “Yes.”
box 8 6 90 34 | Client
box 262 6 90 34 | Server
line 53 40 53 220
line 307 40 307 220
arrow 55 62 304 84 | SYN
arrow 305 98 56 120 | SYN + ACK
arrow 55 134 304 156 | ACK
arrow 55 176 304 194 | data, and each part is confirmed
::

Why three steps and not two? After two steps, the server wouldn’t know if its own answer has arrived. Only after the third message do **both** sides know that both directions work.

After that, TCP takes care of everything:

- Each part has a number, so the receiver can put them in **order**.
- The receiver confirms what it got. If a confirmation doesn’t come, the sender **sends again**.
- **Flow control:** the sender doesn’t send faster than the receiver can read.
- **Congestion control:** if the network is full, it slows down.

## UDP: a postcard

You write it and throw it into the box. No handshake, no confirmation, no order. It may get lost, and you’ll never know.

Why would anyone want this? In a video call, a picture that arrives two seconds late is useless. It’s better to skip it and go on. And a DNS question is so small that a handshake would be more work than the question itself.

| | TCP | UDP |
|---|---|---|
| Connection | Yes, with a handshake | No |
| Arrives for sure? | Yes, or you get an error | No promise |
| Order | Kept | Not kept |
| Speed | Slower to start, more overhead | Fast |
| Header | At least 20 bytes | 8 bytes |
| Used for | Web pages, email, files, databases | Video calls, games, DNS, live streams |

An interesting detail for 2026: HTTP/3 runs on **QUIC**, and QUIC uses UDP. It builds reliability itself, on top of it, and starts faster than TCP.

::mine
In my project, everything that must not get lost uses TCP: the browser to nginx, the app to PostgreSQL, Redis and Kafka. A lost byte in a database command would be a disaster.
::

::care
“TCP is reliable, so it’s better” is too simple. Reliable means waiting for lost parts. For live video, waiting is worse than a missing picture. Always say for **what** it’s better.
::

::try Which layer, which protocol?
For 1 to 5, name the layer. For 6 to 9, choose TCP or UDP.

1. The cable is broken.
2. A switch sends the data to the right MAC address.
3. A router chooses the way to another network.
4. A lost part is sent again.
5. The server answers with 404.
6. A bank transfer.
7. The position of a player in an online game.
8. Downloading a file.
9. A video call.
---
1. Physical, layer 1.
2. Data link, layer 2.
3. Network, layer 3.
4. Transport, layer 4. That’s the work of TCP.
5. Application, layer 7.
6. **TCP.** Nothing may be missing.
7. **UDP.** The next position comes in a moment, so an old one is worthless.
8. **TCP.** One missing byte destroys the file.
9. **UDP.** A short disturbance is better than a delay.
::

::recap
- Layers from the top: application, presentation, session, transport, network, data link, physical.
- Port: the program. IP: the computer. MAC: the device.
- TCP: handshake, order, confirmation, sending again.
- SYN, SYN-ACK, ACK: after three steps both know that both directions work.
- UDP: no promise, but fast. For calls, games and DNS.
::

? b14* What is the difference between TCP and UDP?
= TCP makes a connection and delivers everything in order. UDP just sends packets, with no guarantee, so it’s faster. Web pages use TCP. Live calls and games often use UDP.
**TCP** is like a phone call. First there is a three-way handshake. Then every part of the data has a number, and the receiver confirms it. If something gets lost, TCP sends it again. It also slows down when the receiver or the network can’t keep up. So the program gets exactly the bytes that were sent, in the right order.

**UDP** is like a postcard. There is no connection and no confirmation. A packet may get lost, arrive twice, or arrive in the wrong order. In return, it starts at once and has very little overhead.

I use TCP where every byte matters: web pages, files, databases. I use UDP where late data is worthless: video calls, online games, or for a tiny question such as DNS.
+ Why does TCP need three steps in the handshake? :: After two, the server doesn’t know if its answer has arrived. After the third, both sides know that both directions work.
+ Does the web always use TCP? :: Not any more. HTTP/3 uses QUIC, which is built on UDP and does the reliability itself.
~ connection, handshake, order, confirmed, sent again, no guarantee
% 75

? n01* What are the layers of the OSI model?
= Seven, from top to bottom: application, presentation, session, transport, network, data link and physical. Each one has one job and uses the one below.
7. **Application:** what the program speaks, such as HTTP or DNS.
6. **Presentation:** the format of the data and encryption.
5. **Session:** opens and closes a conversation.
4. **Transport:** from program to program, with ports. TCP and UDP are here.
3. **Network:** finds the way across networks with IP addresses. Routers work here.
2. **Data link:** brings the data to the next device, with MAC addresses. Switches work here.
1. **Physical:** the bits on the cable or in the air.

The internet itself uses the TCP/IP model with four layers. There, the top three are one application layer, and the bottom two are one layer as well.

The advantage of layers is that I can change one without touching the others. My browser works with a cable and with Wi-Fi.
+ On which layer does HTTPS work? :: HTTP is on the application layer. The encryption, TLS, sits between HTTP and TCP.
~ application, transport, network, data link, physical
% 75

? n02 What is the difference between an IP address, a MAC address and a port?
= The IP address finds the computer in the network, the MAC address identifies the network device, and the port finds the program on that computer.
I compare it with a house. The **IP address** is the postal address. It can change when I move to another network. Routers use it to find the way.

The **MAC address** belongs to the network card, like a serial number. It’s used only inside the local network, from one device to the next.

The **port** is the person in the house. On one server, a web server listens on 443 and a database on 5432. So the same IP address can serve many programs.

If a computer knows an IP address and needs the MAC address, it asks with a protocol called ARP.
+ What is the difference between a public and a private IP address? :: A private one, such as 192.168.1.5, works only inside my own network. The router replaces it with its public address when I go to the internet. That is called NAT.
~ computer, device, program, router, switch
% 60

? n03 What is the difference between a hub, a switch and a router?
= A hub sends everything to everyone. A switch sends data only to the right device in the same network. A router connects different networks.
A **hub** is an old, simple device on layer 1. It repeats each signal on every cable. That wastes speed, and everyone can listen.

A **switch** works on layer 2. It learns which MAC address is on which cable and sends the data only there.

A **router** works on layer 3. It looks at the IP address and decides to which network the packet goes next. At home, one box is often a router, a switch and a Wi-Fi station in one.
~ everyone, MAC address, IP address, networks
% 40
