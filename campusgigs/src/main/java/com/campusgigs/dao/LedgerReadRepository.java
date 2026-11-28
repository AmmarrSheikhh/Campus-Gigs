package com.campusgigs.dao;

import com.campusgigs.model.LedgerEntry;
import java.util.List;

public interface LedgerReadRepository {
    List<LedgerEntry> findByUser(int userId);
    List<LedgerEntry> findAllChronological();
}
