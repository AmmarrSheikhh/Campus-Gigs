package com.campusgigs.service;

import com.campusgigs.dao.ProfilePhotoRepository;
import com.campusgigs.dao.ProfilePhotoRepository.Photo;
import com.campusgigs.dao.UserRepository;
import com.campusgigs.model.User;
import java.util.Base64;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Profile pictures. The browser crops and resizes the image before upload; the server only
 * accepts small JPEG, PNG or WebP files and checks the file signature, not just the declared type.
 */
public class ProfilePhotoService {
    static final int MAX_BYTES = 400 * 1024;

    private final UserRepository users;
    private final ProfilePhotoRepository photos;

    public ProfilePhotoService(UserRepository users, ProfilePhotoRepository photos) {
        this.users = Objects.requireNonNull(users);
        this.photos = Objects.requireNonNull(photos);
    }

    /** dataUrl: "data:image/jpeg;base64,...." */
    public void upload(int userId, String dataUrl) {
        User user = users.findById(userId);
        if (user == null || !user.isActive()) throw new SecurityException("Authentication required");
        if (dataUrl == null || !dataUrl.startsWith("data:") || !dataUrl.contains(";base64,")) {
            throw new IllegalArgumentException("Choose an image to upload");
        }
        String declared = dataUrl.substring(5, dataUrl.indexOf(';'));
        byte[] data;
        try {
            data = Base64.getDecoder().decode(dataUrl.substring(dataUrl.indexOf(',') + 1));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("That image could not be read");
        }
        if (data.length == 0) throw new IllegalArgumentException("That image is empty");
        if (data.length > MAX_BYTES) throw new IllegalArgumentException("The photo must be under 400 KB");
        String actual = sniff(data);
        if (actual == null || !actual.equals(declared)) {
            throw new IllegalArgumentException("Use a JPG, PNG or WebP image");
        }
        photos.save(userId, actual, data);
    }

    public Photo photo(int userId) {
        return photos.find(userId).orElseThrow(() -> new NoSuchElementException("No photo"));
    }

    public void remove(int userId) {
        photos.delete(userId);
    }

    public Map<Integer, Long> versions() {
        return photos.versions();
    }

    /** Detects the image type from its first bytes. */
    static String sniff(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') {
            return "image/png";
        }
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') {
            return "image/webp";
        }
        return null;
    }
}
