package io.github.bgizdov.firestore.mapper.provider.firestore.page;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.Blob;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.GeoPoint;
import com.google.cloud.firestore.Query.Direction;
import io.github.bgizdov.firestore.mapper.provider.firestore.query.Ordering;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Where the next page starts: the query's ordering, the last document's values for it and that document.
 * Encoded as URL-safe Base64 (no padding) of: version byte, ordering count, each ordering's field path and
 * direction byte (0 asc, 1 desc), value count, each value as a tag byte plus payload, the document path.
 */
record PageToken(List<Ordering> orderings, List<Object> values, DocumentReference document) {

    private static final byte VERSION = 1;
    private static final int MAX_COUNT = 100;
    private static final String INVALID = "Invalid page token";

    private static final byte NULL = 0;
    private static final byte BOOLEAN = 1;
    private static final byte LONG = 2;
    private static final byte DOUBLE = 3;
    private static final byte STRING = 4;
    private static final byte TIMESTAMP = 5;
    private static final byte REFERENCE = 6;
    private static final byte BLOB = 7;
    private static final byte GEO_POINT = 8;

    PageToken {
        orderings = List.copyOf(orderings);
        values = Collections.unmodifiableList(new ArrayList<>(values));
        Objects.requireNonNull(document, "document");
    }

    /** Whether a page token can hold the stored value. */
    static boolean supports(final Object value) {
        return value == null || value instanceof Boolean || value instanceof Long || value instanceof Double
            || value instanceof String || value instanceof Timestamp || value instanceof DocumentReference
            || value instanceof Blob || value instanceof GeoPoint;
    }

    String encode() {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeByte(VERSION);
            out.writeInt(orderings.size());
            for (final Ordering ordering : orderings) {
                out.writeUTF(ordering.fieldPath());
                out.writeByte(ordering.direction() == Direction.ASCENDING ? 0 : 1);
            }
            out.writeInt(values.size());
            for (final Object value : values) {
                writeValue(out, value);
            }
            out.writeUTF(document.getPath());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    /**
     * Decodes a token for a query with the given ordering.
     *
     * @throws IllegalArgumentException if the token does not decode, holds another ordering, or a document id
     *     ordering's value is not the token's document;
     *     the message never includes the token
     */
    static PageToken decode(final String token, final List<Ordering> expected, final Firestore firestore) {
        final PageToken decoded = read(token, firestore);
        if (!decoded.orderings().equals(expected)) {
            throw new IllegalArgumentException("Page token does not match the query's ordering");
        }
        // a document id ordering's value is the token's own document, never another value or type
        for (int i = 0; i < expected.size(); i++) {
            if (PageRequest.isDocumentId(expected.get(i)) && !(decoded.values().get(i) instanceof DocumentReference reference
                    && reference.getPath().equals(decoded.document().getPath()))) {
                throw new IllegalArgumentException(INVALID);
            }
        }
        return decoded;
    }

    // every failure, including the SDK rejecting a path, is reported without the token or a cause
    private static PageToken read(final String token, final Firestore firestore) {
        try {
            final byte[] bytes = Base64.getUrlDecoder().decode(token);
            final DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
            if (in.readByte() != VERSION) {
                throw new IllegalArgumentException(INVALID);
            }
            final int orderingCount = count(in);
            final List<Ordering> orderings = new ArrayList<>(orderingCount);
            for (int i = 0; i < orderingCount; i++) {
                orderings.add(new Ordering(in.readUTF(), direction(in.readByte())));
            }
            final int valueCount = count(in);
            if (valueCount != orderingCount) {
                throw new IllegalArgumentException(INVALID);
            }
            final List<Object> values = new ArrayList<>(valueCount);
            for (int i = 0; i < valueCount; i++) {
                values.add(readValue(in, firestore));
            }
            final DocumentReference document = firestore.document(in.readUTF());
            if (in.available() > 0) {
                throw new IllegalArgumentException(INVALID);
            }
            return new PageToken(orderings, values, document);
        } catch (IOException | RuntimeException e) {
            throw new IllegalArgumentException(INVALID);
        }
    }

    private static int count(final DataInputStream in) throws IOException {
        final int count = in.readInt();
        if (count < 0 || count > MAX_COUNT) {
            throw new IllegalArgumentException(INVALID);
        }
        return count;
    }

    private static Direction direction(final byte code) {
        if (code == 0) {
            return Direction.ASCENDING;
        }
        if (code == 1) {
            return Direction.DESCENDING;
        }
        throw new IllegalArgumentException(INVALID);
    }

    private static void writeValue(final DataOutputStream out, final Object value) throws IOException {
        if (value == null) {
            out.writeByte(NULL);
        } else if (value instanceof Boolean b) {
            out.writeByte(BOOLEAN);
            out.writeBoolean(b);
        } else if (value instanceof Long l) {
            out.writeByte(LONG);
            out.writeLong(l);
        } else if (value instanceof Double d) {
            out.writeByte(DOUBLE);
            out.writeDouble(d);
        } else if (value instanceof String s) {
            out.writeByte(STRING);
            writeBytes(out, s.getBytes(StandardCharsets.UTF_8));
        } else if (value instanceof Timestamp t) {
            out.writeByte(TIMESTAMP);
            out.writeLong(t.getSeconds());
            out.writeInt(t.getNanos());
        } else if (value instanceof DocumentReference r) {
            out.writeByte(REFERENCE);
            out.writeUTF(r.getPath());
        } else if (value instanceof Blob b) {
            out.writeByte(BLOB);
            writeBytes(out, b.toBytes());
        } else if (value instanceof GeoPoint g) {
            out.writeByte(GEO_POINT);
            out.writeDouble(g.getLatitude());
            out.writeDouble(g.getLongitude());
        } else {
            throw new IllegalArgumentException("A page token cannot hold a value of type "
                + value.getClass().getSimpleName());
        }
    }

    private static Object readValue(final DataInputStream in, final Firestore firestore) throws IOException {
        final byte tag = in.readByte();
        switch (tag) {
            case NULL:
                return null;
            case BOOLEAN:
                final byte flag = in.readByte();
                if (flag != 0 && flag != 1) {
                    throw new IllegalArgumentException(INVALID);
                }
                return flag == 1;
            case LONG:
                return in.readLong();
            case DOUBLE:
                return in.readDouble();
            case STRING:
                return new String(readBytes(in), StandardCharsets.UTF_8);
            case TIMESTAMP:
                return Timestamp.ofTimeSecondsAndNanos(in.readLong(), in.readInt());
            case REFERENCE:
                return firestore.document(in.readUTF());
            case BLOB:
                return Blob.fromBytes(readBytes(in));
            case GEO_POINT:
                return new GeoPoint(in.readDouble(), in.readDouble());
            default:
                throw new IllegalArgumentException(INVALID);
        }
    }

    private static void writeBytes(final DataOutputStream out, final byte[] bytes) throws IOException {
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static byte[] readBytes(final DataInputStream in) throws IOException {
        final int length = in.readInt();
        if (length < 0 || length > in.available()) {
            throw new IllegalArgumentException(INVALID);
        }
        final byte[] bytes = new byte[length];
        in.readFully(bytes);
        return bytes;
    }
}
