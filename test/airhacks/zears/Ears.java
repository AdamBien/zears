package airhacks.zears;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// Assertions that report per requirement id. Does not parse EARS.
///
/// Copied unchanged from [zears](https://github.com/AdamBien/zears) — update by overwriting this file.
///
/// [#verify(Consumer)] is the only way to obtain an instance, so the verdicts are always reported.
/// ```java
/// Ears.verify(ears -> {
///     ears.shall("R1.1", () -> { assert Checkout.placeOrder(cart).confirmed() : "not confirmed"; });
///     ears.shall("R1.2", "If the cart is empty, then the BC shall reject the request.",
///             () -> Ears.rejects(EmptyCart.class, () -> Checkout.placeOrder(empty)));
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

    /// A check for [#shall(Object, Condition)] that answers with a verdict instead of asserting it.
    @FunctionalInterface
    public interface Condition {
        boolean holds() throws Throwable;
    }

    record Verdict(Object id, String statement, Optional<Throwable> failure) {

        static final String NEXT_LINE = "\n    ";

        @Override
        public String toString() {
            return failure
                    .map(reason -> "✗ %s — %s".formatted(id, explain(reason)))
                    .orElseGet(() -> "✓ %s".formatted(id));
        }

        String explain(Throwable failure) {
            return Stream.of(reasonOf(failure).lines(), statement.lines(), locationOf(failure).stream())
                    .flatMap(lines -> lines)
                    .collect(Collectors.joining(NEXT_LINE));
        }

        static String reasonOf(Throwable failure) {
            if (!(failure instanceof AssertionError))
                return failure.toString();
            var message = failure.getMessage();
            return message == null || message.isBlank()
                    ? "assertion without a message"
                    : message.strip();
        }

        static Optional<String> locationOf(Throwable failure) {
            return Stream.of(failure.getStackTrace())
                    .filter(frame -> !isJDK(frame))
                    .findFirst()
                    .map(frame -> "at " + frame);
        }

        static boolean isJDK(StackTraceElement frame) {
            var module = frame.getModuleName();
            return module != null && (module.startsWith("java.") || module.startsWith("jdk."));
        }
    }

    static final String OUTSIDE_SHALL = "outside shall";

    List<Verdict> verdicts = new ArrayList<>();

    /// Private on purpose: an instance created elsewhere would never report its verdicts.
    private Ears() {
    }

    /// Runs the statements, then fails with every verdict in the order they ran, if at least one of them failed.
    /// An exception thrown between the statements ends the run and is reported after the verdicts collected so far.
    /// Fails without any statement, because an empty list of cases would pass unnoticed.
    /// Refuses to run without `-ea`, because every `assert` would pass.
    public static void verify(Consumer<Ears> statements) {
        if (!Ears.class.desiredAssertionStatus())
            throw new IllegalStateException("assertions are disabled, every assert would pass — run with zunit or java -ea");
        var ears = new Ears();
        failureOf(() -> statements.accept(ears))
                .ifPresent(failure -> ears.failed(OUTSIDE_SHALL, "", failure));
        ears.report();
    }

    /// Runs the check at once and keeps its verdict, so a failure does not stop the next statement.
    /// The id is anything whose `toString()` starts with the requirement id. When several rows cover
    /// one statement, append what tells them apart: `R4.1 — a blank instruction`.
    public void shall(Object id, Check check) {
        shall(id, "", check);
    }

    /// Like [#shall(Object, Check)], and quotes the requirement statement when the check fails.
    public void shall(Object id, String statement, Check check) {
        requireLabel(id, statement);
        failureOf(check).ifPresentOrElse(
                failure -> failed(id, statement, failure),
                () -> verdicts.add(new Verdict(id, statement, Optional.empty())));
    }

    /// Fails if the condition is false. Without this method `() -> order.confirmed()` would be taken for a
    /// [Check] and its result ignored. Prefer an `assert` with a message: it names the actual value.
    public void shall(Object id, Condition condition) {
        shall(id, "", condition);
    }

    /// Like [#shall(Object, Condition)], and quotes the requirement statement when the condition is false.
    public void shall(Object id, String statement, Condition condition) {
        Check check = () -> require(condition);
        shall(id, statement, check);
    }

    /// Keeps a statement red until its assertion is written and [#shall(Object, Check)] replaces it.
    public void unwritten(Object id) {
        unwritten(id, "");
    }

    /// Like [#unwritten(Object)], and quotes the requirement statement the assertion has to cover.
    public void unwritten(Object id, String statement) {
        requireLabel(id, statement);
        failed(id, statement, new AssertionError("assertion not written"));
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

    static void requireLabel(Object id, String statement) {
        Objects.requireNonNull(id, "the requirement id is null");
        Objects.requireNonNull(statement, () -> "the statement of %s is null".formatted(id));
    }

    static void require(Condition condition) throws Throwable {
        if (!condition.holds())
            throw new AssertionError("the check returned false");
    }

    void failed(Object id, String statement, Throwable failure) {
        // causes can be cyclic: stop at the first one already seen
        Stream.iterate(failure, Objects::nonNull, Throwable::getCause)
                .takeWhile(new HashSet<>()::add)
                .forEach(Ears::keepTestFrames);
        verdicts.add(new Verdict(id, statement, Optional.of(failure)));
    }

    /// Drops the frames of Ears and everything that called [#verify(Consumer)], usually the launcher.
    static void keepTestFrames(Throwable failure) {
        var frames = Stream.of(failure.getStackTrace())
                .takeWhile(frame -> !(isEars(frame) && "verify".equals(frame.getMethodName())))
                .filter(frame -> !isEars(frame))
                .toArray(StackTraceElement[]::new);
        failure.setStackTrace(frames);
    }

    static boolean isEars(StackTraceElement frame) {
        return Ears.class.getName().equals(frame.getClassName());
    }

    void report() {
        if (verdicts.isEmpty())
            throw new AssertionError("nothing was checked — verify needs at least one shall or unwritten");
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
