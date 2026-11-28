package com.campusgigs.util;

import com.campusgigs.model.ActivitySnapshot;
import java.io.*;

public class SnapshotSerializer {
    public byte[] serialize(ActivitySnapshot snapshot) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ObjectOutputStream stream = new ObjectOutputStream(output)) {
            stream.writeObject(snapshot);
        }
        return output.toByteArray();
    }

    public ActivitySnapshot deserialize(byte[] bytes) throws IOException,
            ClassNotFoundException, InvalidClassException,
            StreamCorruptedException, EOFException {
        try (ObjectInputStream stream = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object value = stream.readObject();
            if (!(value instanceof ActivitySnapshot snapshot)) {
                throw new StreamCorruptedException("Uploaded file is not an activity snapshot");
            }
            return snapshot;
        }
    }
}
