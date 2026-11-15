package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.Objects;

final class BudgetedStream extends FilterInputStream {

    private final ReadBudget budget;
    private final Instant deadline;
    private long read;
    private boolean exhausted;

    BudgetedStream(InputStream in, ReadBudget budget) {
        super(Objects.requireNonNull(in, "in"));
        this.budget = Objects.requireNonNull(budget, "budget");
        this.deadline = Instant.now().plus(budget.time());
    }

    boolean exhausted() {
        return exhausted;
    }

    @Override
    public int read() throws IOException {
        requireBudgetLeft();
        int value = super.read();
        if (value >= 0) {
            read++;
        }
        return value;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        requireBudgetLeft();
        int count = super.read(buffer, offset, length);
        if (count > 0) {
            read += count;
        }
        return count;
    }

    @Override
    public long skip(long count) throws IOException {
        byte[] discarded = new byte[8192];
        long skipped = 0;
        while (skipped < count) {
            int chunk = read(discarded, 0, (int) Math.min(discarded.length, count - skipped));
            if (chunk < 0) {
                break;
            }
            skipped += chunk;
        }
        return skipped;
    }

    @Override
    public void close() {
    }

    private void requireBudgetLeft() throws IOException {
        if (read >= budget.bytes() || Instant.now().isAfter(deadline)) {
            exhausted = true;
            throw new IOException("Read budget exhausted after " + read + " bytes");
        }
    }
}
