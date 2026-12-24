# zears

Assertions that report per requirement id. Does not parse EARS.

Zero-dependency assertions for tests derived from EARS requirements. A single Java 25 source file, copied into your test tree: no JAR, no framework. Reports a verdict per requirement id (R1.2), so one failure never hides the next. Checks rejections, returns the exception, and keeps unwritten assertions red. Made for [zunit](https://github.com/AdamBien/zunit).

## Integration

Copy [Ears.java](test/airhacks/zears/Ears.java) unchanged into the test tree, never into `src/main/java`. Update by overwriting it.

```bash
# test/ — for Maven layouts use src/test/java/ instead
curl -sf https://raw.githubusercontent.com/AdamBien/zears/main/test/airhacks/zears/Ears.java -o test/airhacks/zears/Ears.java --create-dirs
```

Tests have to be placed directly in `test/` or `src/test/java/`. Java's source launcher resolves `airhacks.zears` relative to the test file, so a test without a `package` declaration in a subfolder does not find it.

## Usage

```java
import airhacks.zears.Ears;

void main() {
    Ears.verify(ears -> {
        ears.shall("R1.1", this::confirmsTheOrder);
        ears.shall("R1.2", this::rejectsAnEmptyCart);
        ears.unwritten("R1.3");
    });
}

void confirmsTheOrder() {
    var order = Checkout.placeOrder(Cart.of("duke-sticker"));
    assert order.confirmed() : "expected a confirmed order but got " + order;
}

void rejectsAnEmptyCart() {
    var rejection = Ears.rejects(IllegalArgumentException.class, () -> Checkout.placeOrder(Cart.empty()));
    assert rejection.getMessage().contains("empty") : "reason not named: " + rejection.getMessage();
}
```

A failing file lists every verdict, followed by the stack traces:

```
2 of 3 checks failed
✓ R1.1
✗ R1.2 — expected IllegalArgumentException but the trigger was accepted
✗ R1.3 — assertion not written
```

| Method | Purpose |
|---|---|
| `verify(statements)` | runs the statements, then reports all verdicts; the only way to obtain an `Ears` |
| `shall(id, check)` | runs the check and keeps its verdict; the next statement runs either way |
| `rejects(type, trigger)` | fails unless the trigger throws the type; returns the exception |
| `unwritten(id)` | keeps a statement red until its assertion is written |

- An exception thrown between the statements ends the run. It is listed as `outside shall`, after the verdicts collected so far.
- The id is a string or any object whose `toString()` starts with the id, such as an enum constant.
- When several rows cover one statement, append what tells them apart: `"R4.1 — a blank instruction"`.
- `If … then` does not always mean an exception. Use `rejects` where the statement says reject, refuse or fail and the code throws; otherwise assert the response.
- `assert` needs `-ea`, which zunit sets.

## Tests

Run `zunit` in the project root.
