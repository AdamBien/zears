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
    failuresKeepTheirStackTraces();
    failingSetupKeepsEarlierVerdicts();
    unwrittenAssertionsAreRed();
    rejectionIsReturned();
    acceptedTriggerFails();
    differentExceptionFailsAndIsKept();
}

void passingStatementsStaySilent() {
    Ears.verify(ears -> ears.shall("R1.1", () -> {}));
}

void everyStatementGetsAVerdict() {
    var message = failing(ears -> {
        ears.shall(Rn.R1_1, () -> { throw new AssertionError("wrong total"); });
        ears.shall("R1.2", () -> { throw new IOException("disk full"); });
        ears.shall("R1.3", () -> {});
    }).getMessage();
    var expected = """
            2 of 3 checks failed
            ✗ R1.1 — wrong total
            ✗ R1.2 — java.io.IOException: disk full
            ✓ R1.3""";
    assert expected.equals(message) : "expected\n%s\nbut got\n%s".formatted(expected, message);
}

void failuresKeepTheirStackTraces() {
    var failure = new AssertionError("wrong total");
    var suppressed = List.of(failing(ears -> ears.shall("R1.1", () -> { throw failure; })).getSuppressed());
    assert List.of(failure).equals(suppressed) : "expected the original failure but got " + suppressed;
}

void failingSetupKeepsEarlierVerdicts() {
    var message = failing(this::setupFailsAfterTheFirstStatement).getMessage();
    var expected = """
            2 of 2 checks failed
            ✗ R1.1 — wrong total
            ✗ outside shall — java.lang.IllegalStateException: no database""";
    assert expected.equals(message) : "expected\n%s\nbut got\n%s".formatted(expected, message);
}

void setupFailsAfterTheFirstStatement(Ears ears) {
    ears.shall("R1.1", () -> { throw new AssertionError("wrong total"); });
    throw new IllegalStateException("no database");
}

void unwrittenAssertionsAreRed() {
    var message = failing(ears -> ears.unwritten("R1.4")).getMessage();
    assert "1 of 1 checks failed\n✗ R1.4 — assertion not written".equals(message) : "got " + message;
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
