package airhacks.zears;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/// Assertions that report per requirement id. Does not parse EARS.
///
/// Copied unchanged from [zears](https://github.com/AdamBien/zears) — update by overwriting this file.
///
/// [#verify(Consumer)] is the only way to obtain an instance, so the verdicts are always reported.
/// ```java
/// Ears.verify(ears -> {
///     ears.shall("R1.1", () -> { assert Checkout.placeOrder(cart).confirmed() : "not confirmed"; });
///     ears.shall("R1.2", () -> Ears.rejects(EmptyCart.class, () -> Checkout.placeOrder(empty)));
///     ears.unwritten("R1.3");
/// });
/// ```
/// [#shall(Object, Check)] covers all six [EARS styles](https://github.com/AdamBien/zears#ears-styles);
/// [#rejects(Class, Check)] helps where an unwanted behaviour is answered with an exception.
public class Ears {

    /// A check for [#shall(Object, Check)] or a trigger for [#rejects(Class, Check)]; may throw anything.
    @FunctionalInterface
    public interface Check {
        void run() throws Throwable;
    }

    record Verdict(Object id, Optional<Throwable> failure) {

        @Override
        public String toString() {
            return failure
                    .map(reason -> "✗ %s — %s".formatted(id, reasonOf(reason)))
                    .orElseGet(() -> "✓ %s".formatted(id));
        }

        static String reasonOf(Throwable failure) {
            return failure instanceof AssertionError && failure.getMessage() != null
                    ? failure.getMessage()
                    : failure.toString();
        }
    }

    static final String OUTSIDE_SHALL = "outside shall";

    List<Verdict> verdicts = new ArrayList<>();

    /// Private on purpose: an instance created elsewhere would never report its verdicts.
    private Ears() {
    }

    /// Runs the statements, then fails with every verdict in the order they ran, if at least one of them failed.
    /// An exception thrown between the statements ends the run and is reported after the verdicts collected so far.
    public static void verify(Consumer<Ears> statements) {
        var ears = new Ears();
        failureOf(() -> statements.accept(ears))
                .map(failure -> new Verdict(OUTSIDE_SHALL, Optional.of(failure)))
                .ifPresent(ears.verdicts::add);
        ears.report();
    }

    /// Runs the check at once and keeps its verdict, so a failure does not stop the next statement.
    /// The id is anything whose `toString()` starts with the requirement id. When several rows cover
    /// one statement, append what tells them apart: `R4.1 — a blank instruction`.
    public void shall(Object id, Check check) {
        verdicts.add(new Verdict(id, failureOf(check)));
    }

    /// Keeps a statement red until its assertion is written and [#shall(Object, Check)] replaces it.
    public void unwritten(Object id) {
        verdicts.add(new Verdict(id, Optional.of(new AssertionError("assertion not written"))));
    }

    /// Fails unless the trigger throws the expected type; returns the exception for further checks.
    /// Call it within [#shall(Object, Check)], otherwise its failure ends the run.
    public static <T extends Throwable> T rejects(Class<T> rejection, Check trigger) {
        var expected = rejection.getSimpleName();
        var thrown = failureOf(trigger)
                .orElseThrow(() -> new AssertionError("expected %s but the trigger was accepted".formatted(expected)));
        if (rejection.isInstance(thrown))
            return rejection.cast(thrown);
        throw new AssertionError("expected %s but got %s".formatted(expected, thrown), thrown);
    }

    void report() {
        var failures = verdicts.stream()
                .map(Verdict::failure)
                .flatMap(Optional::stream)
                .toList();
        if (failures.isEmpty())
            return;
        var report = verdicts.stream()
                .map(Verdict::toString)
                .collect(Collectors.joining("\n"));
        var failed = new AssertionError("%d of %d checks failed\n%s".formatted(failures.size(), verdicts.size(), report));
        failures.forEach(failed::addSuppressed);
        throw failed;
    }

    static Optional<Throwable> failureOf(Check check) {
        try {
            check.run();
            return Optional.empty();
        } catch (Throwable failure) {
            return Optional.of(failure);
        }
    }
}
