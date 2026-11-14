package com.linkintersystems.myai.adapter.docker;

final class TailBuffer {

    private final byte[] ring;
    private long written;

    TailBuffer(int capacity) {
        this.ring = new byte[capacity];
    }

    void append(byte[] chunk, int length) {
        for (int i = 0; i < length; i++) {
            ring[(int) (written++ % ring.length)] = chunk[i];
        }
    }

    byte[] bytes() {
        int length = (int) Math.min(written, ring.length);
        byte[] result = new byte[length];
        int start = (int) ((written - length) % ring.length);
        for (int i = 0; i < length; i++) {
            result[i] = ring[(start + i) % ring.length];
        }
        return result;
    }
}
