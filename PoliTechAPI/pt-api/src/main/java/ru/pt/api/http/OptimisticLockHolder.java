package ru.pt.api.http;

/**
 * Thread-local expected lock from HTTP {@code If-Match} (bound in controllers).
 * Services call {@link #assertCurrent(Long)} before save.
 */
public final class OptimisticLockHolder {

    private static final ThreadLocal<Long> EXPECTED = new ThreadLocal<>();

    private OptimisticLockHolder() {}

    public static void setExpected(Long lockVersion) {
        if (lockVersion == null) {
            EXPECTED.remove();
        } else {
            EXPECTED.set(lockVersion);
        }
    }

    public static Long getExpected() {
        return EXPECTED.get();
    }

    public static void clear() {
        EXPECTED.remove();
    }

    public static void bindIfMatch(String ifMatch, boolean required) {
        if (ifMatch == null || ifMatch.isBlank()) {
            if (required) {
                ETagSupport.requireIfMatch(ifMatch);
            }
            clear();
            return;
        }
        setExpected(ETagSupport.requireIfMatch(ifMatch));
    }

    public static void assertCurrent(Long currentLockVersion) {
        Long expected = getExpected();
        if (expected == null) {
            return;
        }
        ETagSupport.assertMatches(currentLockVersion, expected);
    }
}
