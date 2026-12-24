import airhacks.zears.Ears;

/// Stands for the generated `Requirement.Rn`: the constant is the id, `toString()` is what the report shows.
enum Rn {
    R1_1;

    @Override
    public String toString() {
        return "R1.1";
    }
}

/// Specifies what [Ears] promises to the reader of a failing test: a verdict for every statement with enough
/// context to fix it, and a failure where a test would otherwise pass by accident.
///
/// Plain asserts on purpose: a broken Ears must not judge itself.
void main() {
    passingStatementsStaySilent();
    everyStatementGetsAVerdict();
    failedStatementIsQuoted();
    multilineReasonsAreIndented();
    missingMessageIsNamed();
    failuresInsideTheJDKPointToTheCaller();
    falseConditionFails();
    trueConditionPasses();
    verifyWithoutStatementsFails();
    failuresAreKeptWithTheirLine();
    stackTracesEndAtTheStatement();
    cyclicCausesAreReported();
    failingSetupKeepsEarlierVerdicts();
    missingLabelsAreNamed();
    unwrittenAssertionsAreRed();
    disabledAssertionsAreRefused();
    rejectionIsReturned();
    acceptedTriggerFails();
    differentExceptionFailsAndIsKept();
}

/// A green run needs no attention: no exception and therefore no report.
void passingStatementsStaySilent() {
    Ears.verify(ears -> ears.shall("R1.1", () -> {}));
}

/// The core feature: one failure never hides the next. Failed and passed statements are listed
/// in the order they ran, whether the id is a string or an enum constant.
void everyStatementGetsAVerdict() {
    expectReport(this::twoOfThreeFail, """
            2 of 3 checks failed
            ✗ R1.1 — wrong total
                at EarsTest.wrongTotal(EarsTest.java)
            ✗ R1.2 — java.io.IOException: disk full
                at EarsTest.diskFull(EarsTest.java)
            ✓ R1.3""");
}

void twoOfThreeFail(Ears ears) {
    ears.shall(Rn.R1_1, this::wrongTotal);
    ears.shall("R1.2", this::diskFull);
    ears.shall("R1.3", "The BC shall pass.", () -> {});
}

/// An id alone does not say what the system has to do. The quoted requirement saves the lookup in the spec.
void failedStatementIsQuoted() {
    expectReport(ears -> ears.shall("R1.1", "The BC shall add the prices.", this::wrongTotal), """
            1 of 1 checks failed
            ✗ R1.1 — wrong total
                The BC shall add the prices.
                at EarsTest.wrongTotal(EarsTest.java)""");
}

/// Lines of a long message must not be mistaken for verdicts of their own.
void multilineReasonsAreIndented() {
    expectReport(ears -> ears.shall("R1.1", this::twoLines), """
            1 of 1 checks failed
            ✗ R1.1 — expected 3
                but got 2
                at EarsTest.twoLines(EarsTest.java)""");
}

/// A bare `assert` carries no reason. The report names the omission instead of printing `java.lang.AssertionError`.
void missingMessageIsNamed() {
    expectReport(ears -> ears.shall("R1.1", this::silent), """
            1 of 1 checks failed
            ✗ R1.1 — assertion without a message
                at EarsTest.silent(EarsTest.java)""");
}

/// Nobody fixes `Integer.parseInt`. The location is the first line outside the JDK.
void failuresInsideTheJDKPointToTheCaller() {
    expectReport(ears -> ears.shall("R1.1", this::notANumber), """
            1 of 1 checks failed
            ✗ R1.1 — java.lang.NumberFormatException: For input string: "three"
                at EarsTest.notANumber(EarsTest.java)""");
}

/// `() -> order.confirmed()` reads like an assertion, so its result must not be ignored.
void falseConditionFails() {
    expectReport(this::falseConditions, """
            2 of 2 checks failed
            ✗ R1.1 — the check returned false
                at EarsTest.falseConditions(EarsTest.java)
            ✗ R1.2 — the check returned false
                The BC shall confirm the order.
                at EarsTest.falseConditions(EarsTest.java)""");
}

void falseConditions(Ears ears) {
    ears.shall("R1.1", this::unconfirmed);
    ears.shall("R1.2", "The BC shall confirm the order.", this::unconfirmed);
}

/// The counterpart: a boolean check is judged by its result, not rejected for having one.
void trueConditionPasses() {
    Ears.verify(ears -> ears.shall("R1.1", () -> !unconfirmed()));
}

/// An accidentally empty list of cases would leave its requirements unchecked and still be green.
void verifyWithoutStatementsFails() {
    expectReport(_ -> {}, "nothing was checked — verify needs at least one shall or unwritten");
}

/// The report summarizes, it does not replace: the original exception stays available as suppressed,
/// and the reported location is its first frame, line number included.
void failuresAreKeptWithTheirLine() {
    var failure = new AssertionError("wrong total");
    var verdict = failing(ears -> ears.shall("R1.1", () -> { throw failure; }));
    var suppressed = List.of(verdict.getSuppressed());
    assert List.of(failure).equals(suppressed) : "expected the original failure but got " + suppressed;
    var location = "at " + failure.getStackTrace()[0];
    assert verdict.getMessage().endsWith(location) : "expected %s in %s".formatted(location, verdict.getMessage());
}

/// Frames of [Ears] and the launcher bury the useful lines. What remains leads from the failure
/// to the `shall` that ran it, for the exception and for its cause.
void stackTracesEndAtTheStatement() {
    var failure = failing(this::rejectsTheWrongType).getSuppressed()[0];
    var frames = methodsOf(failure);
    assert List.of("wrongType", "rejectsTheWrongType").equals(frames) : "got " + frames;
    var causeFrames = methodsOf(failure.getCause());
    assert List.of("diskFull", "wrongType", "rejectsTheWrongType").equals(causeFrames) : "got " + causeFrames;
}

void rejectsTheWrongType(Ears ears) {
    ears.shall("R1.1", this::wrongType);
}

/// Two exceptions can name each other as cause. Following them forever would hang the test without any verdict,
/// so the timeout turns a regression into a failure.
void cyclicCausesAreReported() {
    CompletableFuture.runAsync(this::reportCyclicCause)
            .orTimeout(5, TimeUnit.SECONDS)
            .join();
}

void reportCyclicCause() {
    expectReport(ears -> ears.shall("R1.1", this::cyclicCause), """
            1 of 1 checks failed
            ✗ R1.1 — java.lang.IllegalStateException: outer
                at EarsTest.cyclicCause(EarsTest.java)""");
}

/// Setup code between the statements can fail as well. It ends the run, but the verdicts collected so far survive.
void failingSetupKeepsEarlierVerdicts() {
    expectReport(this::setupFailsAfterTheFirstStatement, """
            2 of 2 checks failed
            ✗ R1.1 — wrong total
                at EarsTest.wrongTotal(EarsTest.java)
            ✗ outside shall — java.lang.IllegalStateException: no database
                at EarsTest.setupFailsAfterTheFirstStatement(EarsTest.java)""");
}

void setupFailsAfterTheFirstStatement(Ears ears) {
    ears.shall("R1.1", this::wrongTotal);
    throw new IllegalStateException("no database");
}

/// A missing id or statement is a mistake in the test. It must neither pass unnoticed nor destroy the report
/// with the verdicts collected so far.
void missingLabelsAreNamed() {
    expectReport(this::missingStatement, """
            2 of 2 checks failed
            ✗ R1.1 — wrong total
                at EarsTest.wrongTotal(EarsTest.java)
            ✗ outside shall — java.lang.NullPointerException: the statement of R1.2 is null
                at EarsTest.missingStatement(EarsTest.java)""");
    expectReport(this::missingId, """
            1 of 1 checks failed
            ✗ outside shall — java.lang.NullPointerException: the requirement id is null
                at EarsTest.missingId(EarsTest.java)""");
    expectReport(this::missingUnwrittenStatement, """
            1 of 1 checks failed
            ✗ outside shall — java.lang.NullPointerException: the statement of R1.3 is null
                at EarsTest.missingUnwrittenStatement(EarsTest.java)""");
}

void missingStatement(Ears ears) {
    ears.shall("R1.1", this::wrongTotal);
    ears.shall("R1.2", null, () -> {});
}

void missingId(Ears ears) {
    ears.shall(null, () -> {});
}

void missingUnwrittenStatement(Ears ears) {
    ears.unwritten("R1.3", null);
}

/// A generated test starts without assertions. Each missing one is an open task, not a passed check.
void unwrittenAssertionsAreRed() {
    expectReport(this::unwrittenStatements, """
            2 of 2 checks failed
            ✗ R1.4 — assertion not written
                at EarsTest.unwrittenStatements(EarsTest.java)
            ✗ R1.5 — assertion not written
                The BC shall send a receipt.
                at EarsTest.unwrittenStatements(EarsTest.java)""");
}

void unwrittenStatements(Ears ears) {
    ears.unwritten("R1.4");
    ears.unwritten("R1.5", "The BC shall send a receipt.");
}

/// Without `-ea` every `assert` passes. Refusing to run prevents the false green, and the message names the remedy.
void disabledAssertionsAreRefused() {
    var loader = Ears.class.getClassLoader();
    loader.setClassAssertionStatus(Ears.class.getName(), false);
    try {
        Ears.verify(ears -> ears.shall("R1.1", () -> {}));
    } catch (IllegalStateException refusal) {
        assert refusal.getMessage().contains("java -ea") : "remedy not named: " + refusal.getMessage();
        return;
    } finally {
        loader.setClassAssertionStatus(Ears.class.getName(), true);
    }
    throw new AssertionError("expected a refusal without -ea but the statements ran");
}

/// An expected exception is returned, so the test can check its message or cause.
void rejectionIsReturned() {
    var thrown = new IllegalArgumentException("empty cart");
    var rejection = Ears.rejects(IllegalArgumentException.class, () -> { throw thrown; });
    assert rejection == thrown : "expected the thrown exception but got " + rejection;
}

/// A missing rejection is the failure `rejects` exists for: the system accepted what it had to refuse.
void acceptedTriggerFails() {
    var message = failedRejection(() -> {}).getMessage();
    assert "expected IllegalArgumentException but the trigger was accepted".equals(message) : "got " + message;
}

/// The wrong exception is not a rejection. It is kept as the cause, because it shows what went wrong instead.
void differentExceptionFailsAndIsKept() {
    var thrown = new IllegalStateException("closed");
    var failure = failedRejection(() -> { throw thrown; });
    assert "expected IllegalArgumentException but got java.lang.IllegalStateException: closed".equals(failure.getMessage())
            : "got " + failure.getMessage();
    assert failure.getCause() == thrown : "expected the thrown exception as cause but got " + failure.getCause();
}

boolean unconfirmed() {
    return false;
}

void wrongTotal() {
    throw new AssertionError("wrong total");
}

void diskFull() throws IOException {
    throw new IOException("disk full");
}

void twoLines() {
    throw new AssertionError("expected 3\nbut got 2");
}

void silent() {
    assert false;
}

void notANumber() {
    Integer.parseInt("three");
}

void cyclicCause() {
    var outer = new IllegalStateException("outer");
    outer.initCause(new IllegalStateException("inner", outer));
    throw outer;
}

void wrongType() {
    Ears.rejects(IllegalArgumentException.class, this::diskFull);
}

/// Line numbers are dropped, so editing this file does not break the expectations.
static void expectReport(Consumer<Ears> statements, String expected) {
    var report = failing(statements).getMessage().replaceAll("\\.java:\\d+", ".java");
    assert expected.equals(report) : "expected\n%s\nbut got\n%s".formatted(expected, report);
}

static List<String> methodsOf(Throwable failure) {
    return Stream.of(failure.getStackTrace())
            .map(StackTraceElement::getMethodName)
            .toList();
}

static AssertionError failing(Consumer<Ears> statements) {
    try {
        Ears.verify(statements);
    } catch (AssertionError verdict) {
        return verdict;
    }
    throw new AssertionError("expected a failing verdict but everything passed");
}

static AssertionError failedRejection(Ears.Check trigger) {
    try {
        Ears.rejects(IllegalArgumentException.class, trigger);
    } catch (AssertionError failure) {
        return failure;
    }
    throw new AssertionError("expected rejects to fail but it passed");
}
