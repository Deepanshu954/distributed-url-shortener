> Virtual memory gives each process the illusion of its own large memory. The system cuts this memory into pages and keeps a table that says where each page really is. Pages that nobody needs right now can stay on the disk. If a missing page is used, a page fault happens and the system loads it.

## Three problems, one idea

Imagine that programs used the real memory directly.

1. Two programs might write to the same address and destroy each other’s data.
2. A program that needs 10 GB couldn’t run on a computer with 8 GB.
3. A program would need one big free block, although there may be only many small gaps.

The solution is a translator in the middle. The program uses **virtual** addresses. The hardware translates each one into a **physical** address. The program doesn’t notice any of this.

::dia 360x262 Pages of a process are mapped by the page table to frames in physical memory in a different order, and one page is on the disk | The program sees a neat row. The real memory is a puzzle.
text 60 16 | what it sees | m
text 180 16 | page table | m
text 302 16 | real memory | m
box 10 26 100 36 | page 0 | | on
box 10 68 100 36 | page 1 | | on
box 10 110 100 36 | page 2 | | on
box 10 152 100 36 | page 3 | | no
box 252 26 100 36 | frame 0 | other process
box 252 68 100 36 | frame 1 | | on
box 252 110 100 36 | frame 2 | | on
box 252 152 100 36 | frame 3 | | on
box 252 208 100 40 | disk | swap | no
arrow 110 44 249 124
arrow 110 86 249 168
arrow 110 128 249 90
arrow 110 174 249 224 | 
::

- A **page** is a block of virtual memory, usually 4 KB.
- A **frame** is a block of real memory of the same size.
- The **page table** says which page is in which frame. Each process has its own table. That’s why no process can reach the memory of another one.

Because every access needs a translation, the processor keeps the last ones in a small, very fast cache, the **TLB**.

## Page fault

Page 3 in the picture isn’t in memory. What happens when the program reads it?

1. The hardware looks into the page table and sees “not here”. It stops the program. That’s the **page fault**.
2. The operating system finds the page on the disk.
3. It takes a free frame. If none is free, another page must leave.
4. It loads the page and corrects the table.
5. The program goes on, as if nothing had happened.

The word “fault” sounds bad, but it’s normal. When a program starts, its pages are loaded only when they’re needed. This is **demand paging**.

But it’s slow. Real memory needs about 100 nanoseconds. A fast disk needs about 100 microseconds, a thousand times longer.

## Which page must leave?

| Method | Who leaves? | Remark |
|---|---|---|
| FIFO | The oldest one | Simple, but the oldest may be used all the time |
| LRU, least recently used | The one that nobody has used for the longest time | Works well, because what was used lately will probably be used again |
| Optimal | The one that will be needed latest | Impossible, since nobody knows the future. A measure to compare with |

You know LRU from caches. It’s the same idea.

```java run
class LruCache extends LinkedHashMap<String, String> {
    private final int limit;

    LruCache(int limit) {
        // true = order by last use
        super(16, 0.75f, true);
        this.limit = limit;
    }

    @Override
    protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
        return size() > limit;
    }
}

LruCache cache = new LruCache(2);
cache.put("a", "first");
cache.put("b", "second");
cache.get("a");                      // a was used just now
cache.put("c", "third");             // so b must leave

System.out.println(cache.keySet());
```
```out
[a, c]
```

“Write an LRU cache” is a popular question in better interviews. This short version is allowed in most of them. If they want it by hand, use a `HashMap` for finding and a doubly linked list for the order. Both operations are then O(1).

## Thrashing

If too many programs share too little memory, each one constantly needs pages that were just thrown out. The computer spends its time loading and saving, and hardly works any more. The disk is busy, the processor is nearly idle, and everything is slow. That’s **thrashing**.

The cure: fewer programs, or more memory.

## Paging and segmentation, inner and outer waste

**Paging** cuts memory into blocks of equal size, without looking at the meaning. **Segmentation** cuts it by meaning: code, stack, heap. The pieces have different sizes.

- With equal pages, the last page is often not full. The wasted rest is **internal fragmentation**.
- With pieces of different sizes, small gaps remain between them that nobody can use. That’s **external fragmentation**.

::mine
The app nodes run with a memory limit of 768 MB in Docker, and the JVM gets `-Xmx512m`, so at most 512 MB for the heap. The rest is for thread stacks, classes and the JVM itself. If a container needs more than its limit, the system kills it. So the heap must be clearly smaller than the container.
::

::care
Virtual memory is **not** “using the disk as extra RAM”. That’s only one thing it makes possible. The main point is that each process has its own address space, so programs are protected from each other.
::

::try Play LRU on paper
There are three frames, and all are empty. The program uses the pages 1, 2, 3, 1, 4, 2. How many page faults are there with LRU? And with FIFO?
---
| Page | LRU | FIFO |
|---|---|---|
| 1 | 1, **fault** | 1, **fault** |
| 2 | 1 2, **fault** | 1 2, **fault** |
| 3 | 1 2 3, **fault** | 1 2 3, **fault** |
| 1 | 1 2 3 | 1 2 3 |
| 4 | 2 leaves: 1 3 4, **fault** | 1 leaves: 2 3 4, **fault** |
| 2 | 3 leaves: 1 2 4, **fault** | 2 3 4 |

LRU has **5** faults, FIFO has **4**. Surprised? LRU is better on average with real programs, but not for every sequence. If you say that, you sound like somebody who has really tried it.
::

::recap
- Each process has its own virtual addresses. The page table translates them.
- Page: a virtual block of 4 KB. Frame: a real one.
- Page fault: the page isn’t in memory, so the system loads it.
- LRU: the page that hasn’t been used for the longest time leaves.
- Thrashing: more loading than working.
::

? b13* What is virtual memory? What is paging?
= Virtual memory gives each process its own large address space. Paging cuts it into blocks of equal size and maps them to real memory with a page table. Pages that aren’t needed can stay on the disk.
A program doesn’t use real addresses. It uses virtual ones, and the hardware translates them with a page table. Each process has its own table.

This has three advantages. Processes are protected, because one can’t even name an address of another one. A program can be larger than the real memory, because unused pages can be on the disk. And the memory of a program doesn’t have to be in one piece.

**Paging** means that virtual memory is cut into pages, usually 4 KB, and real memory into frames of the same size. Any page can go into any frame.

If a program uses a page that isn’t in memory, there is a page fault. The operating system loads the page from the disk, corrects the table, and the program goes on.
+ What is the TLB? :: A small, fast cache in the processor for the latest translations. Without it, every memory access would first need another one for the page table.
+ What is the difference between paging and segmentation? :: Pages have a fixed size and no meaning. Segments have different sizes and a meaning, such as code or stack.
~ own address space, pages, frames, page table, page fault
% 90

? s24 What is thrashing?
= The computer has too little memory for all running programs, so it constantly moves pages between memory and disk and hardly does any useful work.
Each program needs a certain set of pages to work well, its working set. If all these sets together don’t fit into memory, every program throws out the pages of the others. Soon each step causes a page fault.

I recognise it like this: the disk is very busy, the processor is almost idle, and the computer reacts slowly.

The solution is to run fewer programs at the same time or to add memory. For a Java server, I also check that the heap isn’t larger than the real memory.
~ page faults, working set, disk, idle
% 45

? s25 What is LRU? How would you build an LRU cache?
= LRU means least recently used. When the cache is full, the entry that hasn’t been used for the longest time is removed. I build it with a HashMap and a doubly linked list.
The idea is that something that was used lately will probably be used again soon.

I need two things to be fast: finding an entry, and moving it to the front. A **HashMap** finds the node in O(1). A **doubly linked list** keeps the order. When an entry is read or written, I cut it out and put it at the front. If the cache is too big, I remove the last node and its key from the map. All of that is O(1).

In Java there is a short way: a `LinkedHashMap` with access order, where I override `removeEldestEntry`.

Redis can do this too, when its memory is full.
~ least recently used, HashMap, doubly linked list, O(1)
% 75
