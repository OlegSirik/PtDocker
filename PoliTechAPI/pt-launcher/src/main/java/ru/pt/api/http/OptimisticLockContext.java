package ru.pt.api.http;

/** Facade for controllers: binds {@code If-Match} into {@link OptimisticLockHolder}. */
public final class OptimisticLockContext {

    private OptimisticLockContext() {}

    public static void bindIfMatch(String ifMatch, boolean required) {
        OptimisticLockHolder.bindIfMatch(ifMatch, required);
    }

    public static void clear() {
        OptimisticLockHolder.clear();
    }
}
