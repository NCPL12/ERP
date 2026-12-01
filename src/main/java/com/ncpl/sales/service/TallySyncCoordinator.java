package com.ncpl.sales.service;

/** Keeps the application's scheduled Tally reads and PO writes from overlapping. */
public final class TallySyncCoordinator {
    private static final java.util.concurrent.locks.ReentrantLock LOCK = new java.util.concurrent.locks.ReentrantLock();
    private TallySyncCoordinator() { }
    public static boolean tryAcquire() { return LOCK.tryLock(); }
    /** Allows an interactive export to wait for a scheduled read without overlapping Tally requests. */
    public static boolean tryAcquire(long timeoutMs) throws InterruptedException {
        if(timeoutMs<0)throw new IllegalArgumentException("Wait time cannot be negative.");
        return LOCK.tryLock(timeoutMs,java.util.concurrent.TimeUnit.MILLISECONDS);
    }
    public static void release() { LOCK.unlock(); }
}
