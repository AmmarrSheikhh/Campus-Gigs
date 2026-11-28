package com.campusgigs.service;

import com.campusgigs.dao.LedgerReadRepository;
import com.campusgigs.model.LedgerEntry;
import java.util.List;

public class LedgerService {
    private final LedgerReadRepository ledger;
    public LedgerService(LedgerReadRepository ledger) { this.ledger = ledger; }
    public List<LedgerEntry> forUser(int userId) { return ledger.findByUser(userId); }
    public List<LedgerEntry> allChronological() { return ledger.findAllChronological(); }
}
