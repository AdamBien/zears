import airhacks.zears.Ears;

/// Plain asserts on purpose: a broken Ears must not judge itself.

enum Rn {
    R1_1;

    @Override
    public String toString() {
        return "R1.1";
    }
}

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
    failingSetupKeepsEarlierVerdicts();
    unwrittenAssertionsAreRed();
    disabledAssertionsAreRefused();
    rejectionIsReturned();
    acceptedTriggerFails();
    differentExceptionFailsAndIsKept();
}

void passingStatementsStaySilent() {
    Ears.verify(ears -> ears.shall("R1.1", () -> {}));
}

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

void failedStatementIsQuoted() {
    expectReport(ears -> ears.shall("R1.1", "The BC shall add the prices.", this::wrongTotal), """
            1 of 1 checks failed
            ✗ R1.1 — wrong total
                The BC shall add the prices.
                at EarsTest.wrongTotal(EarsTest.java)""");
}

void multilineReasonsAreIndented() {
    expectReport(ears -> ears.shall("R1.1", this::twoLines), """
            1 of 1 checks failed
            ✗ R1.1 — expected 3
                but got 2
                at EarsTest.twoLines(EarsTest.java)""");
}

void missingMessageIsNamed() {
    expectReport(ears -> ears.shall("R1.1", this::silent), """
            1 of 1 checks failed
            ✗ R1.1 — assertion without a message
                at EarsTest.silent(EarsTest.java)""");
}

void failuresInsideTheJDKPointToTheCaller() {
    expectReport(ears -> ears.shall("R1.1", this::notANumber), """
            1 of 1 checks failed
            ✗ R1.1 — java.lang.NumberFormatException: For input string: "three"
                at EarsTest.notANumber(EarsTest.java)""");
}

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

void trueConditionPasses() {
    Ears.verify(ears -> ears.shall("R1.1", () -> !unconfirmed()));
}

void verifyWithoutStatementsFails() {
    expectReport(_ -> {}, "nothing was checked — verify needs at least one shall or unwritten");
}

void failuresAreKeptWithTheirLine() {
    var failure = new AssertionError("wrong total");
    var verdict = failing(ears -> ears.shall("R1.1", () -> { throw failure; }));
    var suppressed = List.of(verdict.getSuppressed());
    assert List.of(failure).equals(suppressed) : "expected the original failure but got " + suppressed;
    var location = "at " + failure.getStackTrace()[0];
    assert verdict.getMessage().endsWith(location) : "expected %s in %s".formatted(location, verdict.getMessage());
}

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

void rejectionIsReturned() {
    var thrown = new IllegalArgumentException("empty cart");
    var rejection = Ears.rejects(IllegalArgumentException.class, () -> { throw thrown; });
    assert rejection == thrown : "expected the thrown exception but got " + rejection;
}

void acceptedTriggerFails() {
    var message = failedRejection(() -> {}).getMessage();
    assert "expected IllegalArgumentException but the trigger was accepted".equals(message) : "got " + message;
}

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
