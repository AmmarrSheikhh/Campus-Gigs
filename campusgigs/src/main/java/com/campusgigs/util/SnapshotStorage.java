package com.campusgigs.util;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

public interface SnapshotStorage {
    Path export(byte[] bytes, String fileName) throws IOException;
    byte[] read(InputStream stream) throws IOException;
}
