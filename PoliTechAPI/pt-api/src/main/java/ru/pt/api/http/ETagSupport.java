package ru.pt.api.http;

import ru.pt.api.dto.exception.PreconditionFailedException;
import ru.pt.api.dto.exception.PreconditionRequiredException;

/**
 * Strong ETag for optimistic lock: {@code "123"} where 123 is {@code lock_version}.
 * Parses {@code If-Match} per RFC 9110 (single tag or list; {@code *} rejected for writes).
 */
public final class ETagSupport {

    public static final String REQUEST_ATTR_EXPECTED_LOCK = "pt.expectedLockVersion";

    private ETagSupport() {}

    public static String formatEtag(Long lockVersion) {
        long v = lockVersion != null ? lockVersion : 0L;
        return "\"" + v + "\"";
    }

    /**
     * @return lock version from If-Match
     * @throws PreconditionRequiredException if header missing/blank
     * @throws PreconditionFailedException if unparsable or {@code *}
     */
    public static long requireIfMatch(String ifMatch) {
        if (ifMatch == null || ifMatch.isBlank()) {
            throw new PreconditionRequiredException("If-Match header is required");
        }
        String raw = ifMatch.trim();
        if ("*".equals(raw)) {
            throw new PreconditionFailedException("If-Match: * is not allowed for this resource");
        }
        // Take first tag if comma-separated list
        String first = raw.split(",")[0].trim();
        if (first.regionMatches(true, 0, "W/", 0, 2)) {
            first = first.substring(2).trim();
        }
        if (first.length() >= 2 && first.charAt(0) == '"' && first.charAt(first.length() - 1) == '"') {
            first = first.substring(1, first.length() - 1);
        }
        try {
            return Long.parseLong(first.trim());
        } catch (NumberFormatException ex) {
            throw new PreconditionFailedException("If-Match must be a quoted lock version, e.g. \"3\"");
        }
    }

    public static void assertMatches(Long currentLockVersion, long expected) {
        long current = currentLockVersion != null ? currentLockVersion : 0L;
        if (current != expected) {
            throw new PreconditionFailedException(
                    "If-Match does not match current lockVersion (expected "
                            + expected
                            + ", actual "
                            + current
                            + ")");
        }
    }
}
