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
        ears.shall("R1.2", "If the cart is empty, then the BC shall reject the request.", this::rejectsAnEmptyCart);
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

A failing file lists every verdict with its location, followed by the stack traces without the frames of `Ears` and the launcher:

```
2 of 3 checks failed
✓ R1.1
✗ R1.2 — expected IllegalArgumentException but the trigger was accepted
    If the cart is empty, then the BC shall reject the request.
    at CheckoutTest.rejectsAnEmptyCart(CheckoutTest.java:17)
✗ R1.3 — assertion not written
    at CheckoutTest.lambda$main$0(CheckoutTest.java:7)
```

| Method | Purpose |
|---|---|
| `verify(statements)` | runs the statements, then reports all verdicts; the only way to obtain an `Ears` |
| `shall(id, check)` | runs the check and keeps its verdict; the next statement runs either way |
| `shall(id, statement, check)` | also quotes the requirement statement when the check fails |
| `rejects(type, trigger)` | fails unless the trigger throws the type; returns the exception |
| `unwritten(id)` | keeps a statement red until its assertion is written |
| `unwritten(id, statement)` | also quotes the requirement statement |

- A check that returns a `boolean` fails on `false`: `() -> order.confirmed()`. Prefer an `assert` with a message, it names the actual value.
- A reference to an overloaded method is ambiguous for `shall`. Use a lambda instead.
- `verify` fails without any statement, e.g. when the list of cases is empty.
- An exception thrown between the statements ends the run. It is listed as `outside shall`, after the verdicts collected so far.
- The id is a string or any object whose `toString()` starts with the id, such as an enum constant.
- When several rows cover one statement, append what tells them apart: `"R4.1 — a blank instruction"`.
- Give every `assert` a message with the expected and the actual value. `Ears` adds the location and the statement, but does not know the values.
- `assert` needs `-ea`, which zunit sets. `verify` refuses to run without it, because every `assert` would pass.

## EARS styles

Every style ends in a response, so `shall` covers all six. The style determines what the check does:

| Style | Statement | Check |
|---|---|---|
| Ubiquitous | `The <system> shall <response>` | assert the invariant |
| Event-driven | `When <trigger>, the <system> shall <response>` | trigger, assert the response |
| State-driven | `While <state>, the <system> shall <response>` | establish the state, assert the response |
| Optional feature | `Where <feature>, the <system> shall <response>` | enable the feature, trigger, assert the response |
| Unwanted behaviour | `If <trigger>, then the <system> shall <response>` | trigger, assert the rejection with `rejects` or the response |
| Complex | `While <state>, when <trigger>, the <system> shall <response>` | establish the state, trigger, assert the response |

- `If … then` does not always mean an exception. Use `rejects` where the statement says reject, refuse or fail and the code throws; otherwise assert the response.
- Ubiquitous and state-driven statements hold at all times, a check samples one moment. Cover them with several rows: `"R2.1 — after a restart"`.
- Enable an optional feature in the test. A `shall` skipped by an `if` is missing from the report.

## Tests

Run `zunit` in the project root.

## References

- [EARS](https://alistairmavin.com/ears/) — Easy Approach to Requirements Syntax, by Alistair Mavin
- [Kiro feature specs](https://kiro.dev/docs/specs/feature-specs/) — requirements in EARS notation
- [airails.dev](https://airails.dev) — AI-powered development with skills
- [sbce.dev](https://sbce.dev) — Spec-driven BCE, the source of the requirement ids
- [bce.design](https://bce.design) — Boundary-Control-Entity architecture
