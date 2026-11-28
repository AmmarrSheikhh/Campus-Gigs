package com.campusgigs.test;

import com.campusgigs.dao.DisputeRepository;
import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.model.*;
import com.campusgigs.service.SnapshotService;
import com.campusgigs.util.SnapshotSerializer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.StreamCorruptedException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SnapshotServiceTest {
    @Test
    void snapshotRoundTripAndCorruptionRecovery() throws Exception {
        DisputeRepository disputes = new EmptyDisputes();
        LedgerReadRepository ledger = new LedgerRead();
        SnapshotService service = new SnapshotService(disputes, ledger, new SnapshotSerializer());

        ActivitySnapshot created = service.createSnapshot();
        byte[] bytes = service.exportBytes();
        ActivitySnapshot restored = service.restore(new ByteArrayInputStream(bytes));

        assertEquals(created.getDisputes().size(), restored.getDisputes().size());
        assertEquals(created.getTransactions().size(), restored.getTransactions().size());
        assertThrows(StreamCorruptedException.class,
                () -> service.restore(new ByteArrayInputStream(new byte[]{1, 2, 3, 4})));
    }

    @Test
    void thousandRecordSnapshotRoundTripIsFast() throws Exception {
        LedgerReadRepository ledger = new LedgerRead();
        SnapshotService service = new SnapshotService(
                new EmptyDisputes(), ledger, new SnapshotSerializer());
        ActivitySnapshot snapshot = service.createSnapshot();
        byte[] bytes = new SnapshotSerializer().serialize(snapshot);
        long start = System.nanoTime();
        ActivitySnapshot restored = new SnapshotSerializer().deserialize(bytes);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertEquals(snapshot.getTransactions().size(), restored.getTransactions().size());
        assertTrue(elapsedMs < 1000);
    }

    private static class EmptyDisputes implements DisputeRepository {
        @Override public Dispute findById(int id) { return null; }
        @Override public List<Dispute> findOpen() { return List.of(); }
    }

    private static class LedgerRead implements LedgerReadRepository {
        @Override public List<LedgerEntry> findByUser(int userId) { return findAllChronological(); }
        @Override public List<LedgerEntry> findAllChronological() {
            List<LedgerEntry> entries = new ArrayList<>();
            for (int i = 0; i < 1000; i++) {
                entries.add(new LedgerEntry(i % 10 + 1, i + 1, "RELEASE",
                        new BigDecimal("1.00"), new BigDecimal("100.00")));
            }
            return entries;
        }
    }
}
