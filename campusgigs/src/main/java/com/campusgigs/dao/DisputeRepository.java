package com.campusgigs.dao;

import com.campusgigs.model.Dispute;
import java.util.List;

public interface DisputeRepository {
    Dispute findById(int id);
    List<Dispute> findOpen();
}
