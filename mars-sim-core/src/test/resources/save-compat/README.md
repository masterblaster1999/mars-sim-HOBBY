# Save Compatibility Fixtures

This directory stores versioned `.sim` fixtures used by
`SaveFileCompatibilityRegressionTest` to enforce backward-compatible loading.

## Fixture Layout

- Put fixtures under a version folder, for example: `v3.11.0/`.
- Register each fixture in [`fixtures.txt`](./fixtures.txt) using:

```
id|resourcePath|sourceVersion|expectedSettlements|expectedPeople|expectedRobots
```

Example:

```
single-settlement-mid-seed-640111|v3.11.0/single-settlement-mid-seed-640111.sim|3.11.0|1|24|12
```

## How To Add A New Prior-Release Fixture

1. Export a deterministic `.sim` fixture from the release you want to preserve.
2. Copy it into a new version folder in this directory.
3. Append an entry in `fixtures.txt`.
4. Run:

```
mvn --file pom.xml -pl mars-sim-core -Dtest=SaveFileCompatibilityRegressionTest -B test
```

By default, the test also performs a round-trip save/reload to catch data-loss regressions.
