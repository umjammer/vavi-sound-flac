package org.kc7bfi.jflac.sound.spi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;


class RingedAudioInputStreamRegressionTest {
    @Test
    void singleByteReadRejectsMultiByteFramesWithoutFilling() {
        StubStream stream = new StubStream(format(16, 1), new byte[] { 1, 2 });

        assertThrows(IOException.class, stream::read);
        assertEquals(0, stream.fillCount);
    }

    @Test
    void singleByteReadChecksClosedStateBeforeFilling() throws Exception {
        StubStream stream = new StubStream(format(8, 1), new byte[] { 1 });
        stream.close();

        assertThrows(IOException.class, stream::read);
        assertEquals(0, stream.fillCount);
    }

    @Test
    void monoEightBitReadsUseBufferedDataWithoutRefilling() throws Exception {
        StubStream stream = new StubStream(format(8, 1), new byte[] {
                (byte) 0x80, (byte) 0xff, 0x01
        });

        assertEquals(0x80, stream.read());
        assertEquals(0xff, stream.read());
        assertEquals(0x01, stream.read());
        assertEquals(1, stream.fillCount);
    }

    private static AudioFormat format(int sampleSize, int channels) {
        return new AudioFormat(44100, sampleSize, channels, true, false);
    }

    private static final class StubStream extends RingedAudioInputStream {
        private final byte[] data;
        private int fillCount;

        private StubStream(AudioFormat format, byte[] data) {
            super(new ByteArrayInputStream(new byte[0]), format,
                    AudioSystem.NOT_SPECIFIED);
            this.data = data;
        }

        @Override
        protected void fill() throws IOException {
            fillCount++;
            if (fillCount > 1) {
                throw new IOException("fill called while decoded data remained buffered");
            }
            buffer.put(data, 0, data.length);
        }
    }
}
