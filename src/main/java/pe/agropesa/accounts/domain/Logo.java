package pe.agropesa.accounts.domain;

import java.util.Arrays;
import pe.agropesa.shared.domain.BusinessRuleException;

/**
 * Value object: company logo (PNG or JPEG, up to 1 MB). The type is detected from the real file signature,
 * never from the name or the header sent by the client.
 *
 * @param content     image bytes
 * @param contentType detected media type ({@code image/png} or {@code image/jpeg})
 */
public record Logo(byte[] content, String contentType) {

    /** Maximum size in bytes. */
    public static final int MAX_SIZE = 1024 * 1024;

    /** Validates the size and detects the media type. */
    public Logo {
        if (content == null || content.length == 0) {
            throw new BusinessRuleException("EMPTY_LOGO", "El archivo del logo está vacío");
        }
        if (content.length > MAX_SIZE) {
            throw new BusinessRuleException("LOGO_TOO_LARGE", "El logo no puede pesar más de 1 MB");
        }
        contentType = detectType(content);
        content = Arrays.copyOf(content, content.length);
    }

    /**
     * @param content image bytes
     * @return a validated logo
     */
    public static Logo of(byte[] content) {
        return new Logo(content, null);
    }

    private static String detectType(byte[] b) {
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        throw new BusinessRuleException("INVALID_LOGO_FORMAT", "El logo debe ser una imagen PNG o JPG");
    }

    /** @return a defensive copy of the image bytes */
    @Override
    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Logo other && Arrays.equals(content, other.content);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(content);
    }

    @Override
    public String toString() {
        return "Logo[" + contentType + ", " + content.length + " bytes]";
    }
}
