# context-futures

`context-futures` is a Java library for teams that want better `CompletableFuture` ergonomics and reliable context propagation without adopting a full reactive stack.

It focuses on the gaps that show up repeatedly in production code:

- typed async fan-in instead of `allOf(...).join()` boilerplate
- "first successful result wins" orchestration
- consistent deadline and cancellation behavior
- propagation of request-scoped context across executor hops

## Compatibility

| Concern | Status |
| --- | --- |
| Minimum Java version | 17 |
| CI compatibility targets | 17, 21 |
| Build tool | Maven 3.9+ |
| Current release version | `0.2.0` |
| Maven Central namespace target | `io.github.alexkovalchuk2k` |

## Modules

| Module | Purpose |
| --- | --- |
| `context-futures-core` | Typed `CompletableFuture` combinators, deadlines, and generic context propagation primitives |
| `context-futures-slf4j` | SLF4J MDC bridge for applications that store request metadata in MDC |
| `context-futures-micrometer` | Micrometer context-propagation bridge for applications using Micrometer thread-local accessors |

## Install

```xml
<dependency>
    <groupId>io.github.alexkovalchuk2k</groupId>
    <artifactId>context-futures-core</artifactId>
    <version>0.2.0</version>
</dependency>
```

Additional integrations are split into optional artifacts:

```xml
<dependency>
    <groupId>io.github.alexkovalchuk2k</groupId>
    <artifactId>context-futures-slf4j</artifactId>
    <version>0.2.0</version>
</dependency>

<dependency>
    <groupId>io.github.alexkovalchuk2k</groupId>
    <artifactId>context-futures-micrometer</artifactId>
    <version>0.2.0</version>
</dependency>
```

## Core APIs

- `Futures.all(...)` collects typed results while preserving input order.
- `Futures.allSettled(...)` returns `Outcome<T>` values for mixed success/failure flows.
- `Futures.firstSuccess(...)` resolves on the first successful completion and cancels losers on a best-effort basis.
- `Deadline` models explicit timeout boundaries instead of ad hoc timeout wiring.
- `ContextSnapshot` and `ContextAwareExecutor` propagate caller context at task submission time.

## Usage

### Typed fan-out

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

### Propagate Micrometer context

```java
ContextRegistry registry = new ContextRegistry();
registry.registerThreadLocalAccessor("requestId", requestId::get, requestId::set, requestId::remove);

ContextSnapshotFactory factory = ContextSnapshotFactory.builder()
        .contextRegistry(registry)
        .build();

Executor executor = ContextAwareExecutor.wrap(
        Executors.newFixedThreadPool(4),
        MicrometerPropagator.of(factory)
);

String current = CompletableFuture.supplyAsync(requestId::get, executor).join();
```

## Maintenance stance

- The library is maintained on a best-effort basis through GitHub issues and pull requests.
- New integrations should keep the core module dependency-light and Java 17 compatible.
- Public behavior changes should ship with tests and README updates.

See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution guidelines and [SECURITY.md](SECURITY.md) for vulnerability reporting.

## Design rules

- Core stays free of logging and metrics dependencies.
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

## Maven Central release

This project is configured for the Sonatype Central Portal Maven flow.

1. Log in to `https://central.sonatype.com` with the GitHub account `alexkovalchuk2k`.
2. Confirm that the namespace `io.github.alexkovalchuk2k` is available in the Portal.
3. Generate a Central user token and add it to `~/.m2/settings.xml` under server id `central`.
4. Provide a signing key through GPG agent or the Maven GPG plugin environment variables:
   `MAVEN_GPG_KEY`, `MAVEN_GPG_KEY_FINGERPRINT`, `MAVEN_GPG_PASSPHRASE`.
5. Run:

```bash
mvn -Pcentral-release -DskipTests deploy
```

For automatic publish after validation, override the defaults:

```bash
mvn -Pcentral-release -DskipTests -Dcentral.auto.publish=true -Dcentral.wait.until=published deploy
```

## Roadmap

- Java 21 structured-concurrency adapter
- Additional framework integrations that reuse the `ContextPropagator` model
- Maven Central publishing automation

## References

The project direction was selected after reviewing recurring Java pain points on Reddit:

- https://www.reddit.com/r/java/comments/rsa40l
- https://www.reddit.com/r/java/comments/1h1iol7
- https://www.reddit.com/r/javahelp/comments/1j5l913
- https://www.reddit.com/r/java/comments/101c4tk
- https://www.reddit.com/r/java/comments/1j4johd
