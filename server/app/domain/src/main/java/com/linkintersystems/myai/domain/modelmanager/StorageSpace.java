package com.linkintersystems.myai.domain.modelmanager;

public record StorageSpace(long storageBytes, long freeBytes, long totalBytes) {

    private static final double LOW_SHARE = 0.10;

    public StorageSpace {
        if (storageBytes < 0 || freeBytes < 0 || totalBytes < 0 || freeBytes > totalBytes) {
            throw new IllegalArgumentException("Invalid storage space " + storageBytes + "/" + freeBytes + "/" + totalBytes);
        }
    }

    public long otherBytes() {
        return Math.max(0, totalBytes - freeBytes - storageBytes);
    }

    public boolean isLow() {
        return freeBytes < totalBytes * LOW_SHARE;
    }
}
