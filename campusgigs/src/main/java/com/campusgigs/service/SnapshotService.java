package com.campusgigs.service;

import com.campusgigs.dao.DisputeRepository;
import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.model.*;
import com.campusgigs.util.SnapshotSerializer;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public class SnapshotService {
    private final DisputeRepository disputes;
    private final LedgerReadRepository ledger;
    private final SnapshotSerializer serializer;
    private final Path snapshotDirectory;

    public SnapshotService(DisputeRepository disputes, LedgerReadRepository ledger,
                           SnapshotSerializer serializer, Path snapshotDirectory) {
        this.disputes = Objects.requireNonNull(disputes);
        this.ledger = Objects.requireNonNull(ledger);
        this.serializer = Objects.requireNonNull(serializer);
        this.snapshotDirectory = Objects.requireNonNull(snapshotDirectory);
    }

    public SnapshotService(DisputeRepository disputes, LedgerReadRepository ledger,
                           SnapshotSerializer serializer) {
        this(disputes, ledger, serializer, Path.of("snapshots"));
    }

    public ActivitySnapshot createSnapshot() {
        List<DisputeRecord> disputeRecords = disputes.findOpen().stream()
                .map(d -> new DisputeRecord(d.getId(), d.getGigId(), d.getRaisedBy(),
                        d.getReason(), d.getStatus()))
                .toList();
        List<TransactionRecord> transactionRecords = ledger.findAllChronological().stream()
                .map(e -> new TransactionRecord(e.getId(), e.getGigId(),
                        e.getUserId() == null ? 0 : e.getUserId(),
                        e.getEntryType(), e.getAmount(),
                        e.getCreatedAt() == null ? LocalDateTime.now() : e.getCreatedAt()))
                .toList();
        return new ActivitySnapshot(disputeRecords, transactionRecords);
    }

    public Path exportSnapshot() throws IOException {
        Files.createDirectories(snapshotDirectory);
        String fileName = "activity-" + System.currentTimeMillis() + ".ser";
        Path path = snapshotDirectory.resolve(fileName);
        Files.write(path, serializer.serialize(createSnapshot()));
        return path;
    }

    public byte[] exportBytes() throws IOException {
        return serializer.serialize(createSnapshot());
    }

    public ActivitySnapshot restore(InputStream input) throws IOException,
            ClassNotFoundException, InvalidClassException,
            StreamCorruptedException, EOFException {
        byte[] bytes = input.readAllBytes();
        try {
            return serializer.deserialize(bytes);
        } catch (InvalidClassException | StreamCorruptedException |
                 EOFException | ClassNotFoundException ex) {
            throw ex;
        }
    }
}
