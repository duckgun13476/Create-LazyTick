package net.pinkcats.createlazytick.bridge.Create;

/**
 * Direct zero-allocation emptiness check for Create's item promise map inside
 * {@code RequestPromiseQueue}, bypassing third-party {@code isEmpty()} stream wrappers
 * on pure-item code paths.
 */
public interface ICltPromiseQueue {
    /**
     * @return {@code true} when Create's {@code promisesByItem} map has no queued item promises.
     */
    boolean clt$isItemPromisesEmpty();
}
