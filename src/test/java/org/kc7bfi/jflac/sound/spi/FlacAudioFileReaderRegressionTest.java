package org.kc7bfi.jflac.sound.spi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.UnsupportedAudioFileException;

import org.junit.jupiter.api.Test;


class FlacAudioFileReaderRegressionTest {
    private static final String FLAC_8_22050 =
            "ZkxhQwAAACIAQABAAACMAACMBWIicAAAAEDE+jXfeNKSeVbeywH7SfO8gQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GaiAD+9RiBenNrm+GLo+dI0iVALPeV6+pQ8wTfRz4Uc+y2r2fqUHFqhBwjyoidy25mPaNWG1SDqmuqL9HXm1co1IMs0XWQgA3379+/fv379+gIX379AQvv36Ahffv0BC+/fv379+/fv379+/fv379+/QEL79+gIX379AQvv36Ahffv379+/foBbIA==";

    @Test
    void restoresMarkedStreamWhenFormatIsRejected() throws Exception {
        ByteArrayInputStream input = new ByteArrayInputStream(new byte[] { 1, 2, 3, 4, 5 });

        assertThrows(UnsupportedAudioFileException.class,
                () -> new FlacAudioFileReader().getAudioInputStream(input));

        assertEquals(1, input.read());
        assertEquals(2, input.read());
    }

    @Test
    void rejectsNonMarkableStreamWithoutReadingIt() {
        NonMarkableInputStream input = new NonMarkableInputStream(decodeFixture());

        assertThrows(UnsupportedAudioFileException.class,
                () -> new FlacAudioFileReader().getAudioInputStream(input));
        assertEquals(0, input.readCount);
    }

    @Test
    void successfulStreamKeepsSourceOwnershipWithoutResetting() throws Exception {
        TrackingInputStream input = new TrackingInputStream(decodeFixture());
        AudioInputStream audio = new FlacAudioFileReader().getAudioInputStream(input);

        assertEquals(0, input.resetCount);
        assertFalse(input.closed);
        assertEquals('f', audio.read());
        audio.close();
        assertTrue(input.closed);
    }

    private static byte[] decodeFixture() {
        return Base64.getDecoder().decode(FLAC_8_22050);
    }

    private static final class NonMarkableInputStream extends InputStream {
        private final ByteArrayInputStream delegate;
        private int readCount;

        private NonMarkableInputStream(byte[] data) {
            delegate = new ByteArrayInputStream(data);
        }

        @Override
        public int read() {
            readCount++;
            return delegate.read();
        }

        @Override
        public int read(byte[] bytes, int offset, int length) {
            readCount++;
            return delegate.read(bytes, offset, length);
        }
    }

    private static final class TrackingInputStream extends FilterInputStream {
        private int resetCount;
        private boolean closed;

        private TrackingInputStream(byte[] data) {
            super(new ByteArrayInputStream(data));
        }

        @Override
        public void reset() throws IOException {
            resetCount++;
            super.reset();
        }

        @Override
        public void close() throws IOException {
            closed = true;
            super.close();
        }
    }
}
