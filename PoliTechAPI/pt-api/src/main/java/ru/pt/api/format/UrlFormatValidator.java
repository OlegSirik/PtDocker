package ru.pt.api.format;

import java.net.URI;
import java.net.URISyntaxException;

public final class UrlFormatValidator implements BuiltinFormatValidator {

    @Override
    public String code() {
        return "url";
    }

    @Override
    public boolean isValid(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        try {
            URI uri = new URI(value.trim());
            String scheme = uri.getScheme();
            return uri.getHost() != null
                    && ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme));
        } catch (URISyntaxException ex) {
            return false;
        }
    }
}
