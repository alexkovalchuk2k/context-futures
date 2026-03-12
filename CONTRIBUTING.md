# Contributing

Thanks for contributing to `context-futures`.

## Development baseline

- Java 17 is the minimum supported runtime.
- CI validates Java 17 and Java 21.
- Maven is the build tool for all modules.

## Local workflow

1. Create a focused branch for one coherent change.
2. Run:

```bash
mvn -B verify
```

If your environment cannot write to `~/.m2`, use:

```bash
mvn -B -Dmaven.repo.local=/tmp/context-futures-m2 verify
```

3. Update tests and documentation with the code change.
4. Keep public APIs backward compatible unless the change is explicitly documented as breaking.

## Pull requests

- Prefer small, reviewable PRs over bundled changes.
- Include at least one test for bug fixes or public API additions.
- Update `CHANGELOG.md` when module structure, behavior, or release notes need to change.
- Call out deadline, cancellation, and context-restoration behavior when relevant.
