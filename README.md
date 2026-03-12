# context-futures

`context-futures` is a small Java library for teams that want better `CompletableFuture` ergonomics without pulling in Reactor or RxJava. It focuses on the two pain points that keep surfacing in Java discussions: typed async fan-out/fan-in and request context propagation across thread hops.

## Why this exists

Recurring Reddit complaints show the same pattern:

- `CompletableFuture` fan-in is awkward, especially around `allOf(...)`, varargs, and typed result collection.
- "first useful result wins" flows are harder than they should be.
- MDC and `ThreadLocal`-backed request context get lost when work moves onto pools.

This repo packages those missing pieces into a narrow API:

- `Futures.all(...)` for typed list aggregation
- `Futures.allSettled(...)` for partial success/failure collection
- `Futures.firstSuccess(...)` for "ignore failures until one succeeds"
- `Deadline` for explicit timeout boundaries
- `ContextSnapshot` and `ContextAwareExecutor` for request-context propagation
- `MdcPropagator` for SLF4J MDC support

## Modules

- `context-futures-core`: async combinators, deadlines, and generic context propagation primitives
- `context-futures-slf4j`: SLF4J MDC integration built on top of the core module

## Requirements

- Java 17+
- Maven 3.9+

## Install

```xml
<dependency>
    <groupId>io.github.oleksandrkovalchuk</groupId>
    <artifactId>context-futures-core</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

For MDC support:

```xml
<dependency>
    <groupId>io.github.oleksandrkovalchuk</groupId>
    <artifactId>context-futures-slf4j</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## Usage

### Typed fan-out with `all`

```java
List<CompletableFuture<String>> calls = List.of(
        CompletableFuture.completedFuture("catalog"),
        CompletableFuture.completedFuture("pricing")
);

List<String> values = Futures.all(calls).join();
```

### First successful response wins

```java
CompletableFuture<String> primary = new CompletableFuture<>();
CompletableFuture<String> fallback = CompletableFuture.completedFuture("fallback");

String value = Futures.firstSuccess(
        List.of(primary, fallback),
        Deadline.after(Duration.ofMillis(250))
).join();
```

### Propagate a custom `ThreadLocal`

```java
ThreadLocal<String> requestId = new ThreadLocal<>();
requestId.set("req-123");

ContextPropagator<String> requestIdPropagator = new ContextPropagator<>() {
    @Override
    public String capture() {
        return requestId.get();
    }

    @Override
    public ContextScope install(String capturedContext) {
        String previous = requestId.get();
        if (capturedContext == null) {
            requestId.remove();
        } else {
            requestId.set(capturedContext);
        }
        return () -> {
            if (previous == null) {
                requestId.remove();
            } else {
                requestId.set(previous);
            }
        };
    }
};

Executor executor = ContextAwareExecutor.wrap(Executors.newFixedThreadPool(4), requestIdPropagator);
String current = CompletableFuture.supplyAsync(requestId::get, executor).join();
```

### Propagate SLF4J MDC

```java
MDC.put("requestId", "req-123");

Executor executor = ContextAwareExecutor.wrap(
        Executors.newFixedThreadPool(4),
        new MdcPropagator()
);

String requestId = CompletableFuture.supplyAsync(() -> MDC.get("requestId"), executor).join();
```

## Design rules

- Core stays free of logging dependencies.
- Context is captured at task submission time, not when the executor wrapper is created.
- Deadline expiry cancels unfinished work on a best-effort basis.
- `firstSuccess(...)` prefers the first successful completion, not the first completion of any kind.

## Build

```bash
mvn -B verify
```

If your environment cannot write to `~/.m2`, use:

```bash
mvn -B -Dmaven.repo.local=/tmp/context-futures-m2 verify
```

## Roadmap

- Java 21 structured-concurrency adapter
- Additional integrations for Micrometer/context registries
- Maven Central publishing automation

## References

The project idea was selected after reviewing recurring Java pain points on Reddit:

- https://www.reddit.com/r/java/comments/rsa40l
- https://www.reddit.com/r/java/comments/1h1iol7
- https://www.reddit.com/r/javahelp/comments/1j5l913
- https://www.reddit.com/r/java/comments/101c4tk
- https://www.reddit.com/r/java/comments/1j4johd
