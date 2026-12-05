package dev.rinchan.waystonesitemcost.payment;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Pure-Java tick-scoped preview cache invalidated whenever the owner, tick,
 * inventory/config fingerprint, or recipe snapshot identity changes.
 */
public final class TickPreviewCache<K, V> {
    static final int MAX_ENTRIES_PER_TICK = 256;

    private WeakReference<Object> ownerRef;
    private int tickCount;
    private long stateFingerprint;
    private WeakReference<Object> recipesRef;
    private Map<K, V> entries;

    public synchronized V getOrCompute(
        Object owner,
        int tickCount,
        long stateFingerprint,
        Object recipesIdentity,
        K key,
        Supplier<V> compute
    ) {
        if (entries == null
            || ownerRef == null || ownerRef.get() != owner
            || this.tickCount != tickCount
            || this.stateFingerprint != stateFingerprint
            || recipesRef == null || recipesRef.get() != recipesIdentity) {
            this.ownerRef = new WeakReference<>(owner);
            this.tickCount = tickCount;
            this.stateFingerprint = stateFingerprint;
            this.recipesRef = new WeakReference<>(recipesIdentity);
            this.entries = new HashMap<>();
        }
        V existing = entries.get(key);
        if (existing != null) {
            return existing;
        }
        V computed = compute.get();
        if (computed != null && entries.size() < MAX_ENTRIES_PER_TICK) {
            entries.put(key, computed);
        }
        return computed;
    }

    public synchronized void clear() {
        ownerRef = null;
        recipesRef = null;
        entries = null;
    }
}
