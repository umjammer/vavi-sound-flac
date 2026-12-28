package org.kc7bfi.jflac.sound.spi;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.ServiceLoader;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.spi.AudioFileReader;
import javax.sound.sampled.spi.FormatConversionProvider;

import org.junit.jupiter.api.Test;
import org.kc7bfi.jflac.FLACDecoder;
import org.kc7bfi.jflac.frame.Frame;
import org.kc7bfi.jflac.metadata.StreamInfo;


class FlacCodecTest {
    private static final String FLAC_8_22050 =
            "ZkxhQwAAACIAQABAAACMAACMBWIicAAAAEDE+jXfeNKSeVbeywH7SfO8gQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GaiAD+9RiBenNrm+GLo+dI0iVALPeV6+pQ8wTfRz4Uc+y2r2fqUHFqhBwjyoidy25mPaNWG1SDqmuqL9HXm1co1IMs0XWQgA3379+/fv379+gIX379AQvv36Ahffv0BC+/fv379+/fv379+/fv379+/QEL79+gIX379AQvv36Ahffv379+/foBbIA==";
    private static final String FLAC_16_44100 =
            "ZkxhQwAAACIAQABAAAEGAAEGCsRC8AAAAEA6Vj4kzI26BV6WP0YbZOVAgQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GkYAD8CQjARrI3m/DgweAbY5rxnI/acuwS6c/VkgP0ZKTBajxAAaFFuEqnJ/ZJoRFX4JHQ8nVLXm3Xm9tFqBz63WfEFIJuPBTM9MasM71lj/5kreN6c3qygPyMlTBZR4q9cABihVbie2lEEPVBd+D00PsqWKOERkO1Xm/TJ4e2sG2jgUJuT+rL5vv5MBgGoXCDb7bJt3Vos4b2TLlpYuOmNe+64qVJ30VKrzuq2HvlXtrnozeXqA3IsFMdlGGsPQAGJxcXKnSgqSOERN83R7fDVTv5M1/HYya88zB30wLiHtlp0/jXUrfXGtZ++ti5u/TV/fozklwVJ6AA0OsTBa7VlgFX3";
    private static final String FLAC_24_96000 =
            "ZkxhQwAAACIAQABAAAGLAAGLF3ADcAAAAECGEYC6c4F1F8rXlzXVuXW3gQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GscAD+FAk8wEQnqy8OkhX1ePzcY+fHSs6uMbWVGJx8A4dm6m5N0VU0uDwfoycGig3tcPTUW9+/QsamKa2NEJR3+39e4mZFyU0ssDQXmx7+ggXlaOzMU9e3Or6eIaWFCIxv83dW2l49wUUkqCwPkxb2ef3dYOTES8+vMraWGZ19AIRn629O0lY1uT0coCQHiw7ucfXVWNy8Q8enKq6OEZV0+Hxf42dGyk4tsTUUmB//gwbmae3NUNS0O7+fIqaGCY1s8HRX21wKsjW5mRyggAeLau5yUdVZOLxAI6crCo4R8XT42F/jw0bKqi2xkRSYe/+DYuZqSc1RMLQ4G58jAoYJ6Wzw0Ffbuz7CoiWpiQyQc/d7Wt5iQcVJKKwwE5ca+n4B4WToyE/Tsza6mh2hgQSIa+9zUtZaOb1BIKQoC48S8nX52VzgwEfLqy6ykhWZePyAY+drSs5SMbU5GJwgA4cK6m3x0VTYuD/Doyaqig2RcPR4W99jQsZKKa0xEJQb+38C4mXpyUzR1Xg==";
    private static final String FLAC_24_192000 =
            "ZkxhQwAAACIAQABAAAGLAAGLLuADcAAAAECGEYC6c4F1F8rXlzXVuXW3gQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GMcAD81Ak8wEQnqy8OkhX1ePzcY+fHSs6uMbWVGJx8A4dm6m5N0VU0uDwfoycGig3tcPTUW9+/QsamKa2NEJR3+39e4mZFyU0ssDQXmx7+ggXlaOzMU9e3Or6eIaWFCIxv83dW2l49wUUkqCwPkxb2ef3dYOTES8+vMraWGZ19AIRn629O0lY1uT0coCQHiw7ucfXVWNy8Q8enKq6OEZV0+Hxf42dGyk4tsTUUmB//gwbmae3NUNS0O7+fIqaGCY1s8HRX21wKsjW5mRyggAeLau5yUdVZOLxAI6crCo4R8XT42F/jw0bKqi2xkRSYe/+DYuZqSc1RMLQ4G58jAoYJ6Wzw0Ffbuz7CoiWpiQyQc/d7Wt5iQcVJKKwwE5ca+n4B4WToyE/Tsza6mh2hgQSIa+9zUtZaOb1BIKQoC48S8nX52VzgwEfLqy6ykhWZePyAY+drSs5SMbU5GJwgA4cK6m3x0VTYuD/Doyaqig2RcPR4W99jQsZKKa0xEJQb+38C4mXpyUzSDMg==";

    private record Fixture(String encoded, int sampleRate, int sampleSize) {}

    private static final Fixture[] FIXTURES = {
            new Fixture(FLAC_8_22050, 22050, 8),
            new Fixture(FLAC_16_44100, 44100, 16),
            new Fixture(FLAC_24_96000, 96000, 24),
            new Fixture(FLAC_24_192000, 192000, 24)
    };

    @Test
    void decodesPcmExactly() throws Exception {
        for (Fixture fixture : FIXTURES) {
            byte[] pcm = decode(fixture.encoded());

            assertEquals(64 * 2 * (fixture.sampleSize() / 8), pcm.length);
            assertArrayEquals(expectedPcm(pcm.length), pcm);

            AudioFileFormat fileFormat = AudioSystem.getAudioFileFormat(stream(fixture.encoded()));
            assertEquals(fixture.sampleRate(), (int) fileFormat.getFormat().getSampleRate());
            assertEquals(fixture.sampleSize(), fileFormat.getFormat().getSampleSizeInBits());
            assertEquals(AudioSystem.NOT_SPECIFIED, fileFormat.getFrameLength());
        }
    }

    @Test
    void discoversJavaSoundProviders() {
        assertTrue(hasProvider(AudioFileReader.class, FlacAudioFileReader.class));
        assertTrue(hasProvider(
                FormatConversionProvider.class, FlacFormatConversionProvider.class));
    }

    @Test
    void readerCanDecodeConcurrently() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            @SuppressWarnings("unchecked")
            Future<byte[]>[] futures = new Future[48];
            for (int i = 0; i < futures.length; i++) {
                final String fixture = i % 2 == 0 ? FLAC_16_44100 : FLAC_24_192000;
                futures[i] = executor.submit(() -> decode(fixture));
            }
            for (int i = 0; i < futures.length; i++) {
                int expectedLength = i % 2 == 0 ? 256 : 384;
                assertArrayEquals(expectedPcm(expectedLength), futures[i].get());
            }
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void formatProbeRestoresMarkedStream() throws Exception {
        ByteArrayInputStream input = stream(FLAC_16_44100);
        new FlacAudioFileReader().getAudioFileFormat(input);

        assertEquals('f', input.read());
        assertEquals('L', input.read());
        assertEquals('a', input.read());
        assertEquals('C', input.read());
    }

    @Test
    void decodesStreamWithUnknownTotalSampleCount() throws Exception {
        byte[] fixture = Base64.getDecoder().decode(FLAC_16_44100);
        fixture[21] &= (byte) 0xf0;
        for (int i = 22; i <= 25; i++) fixture[i] = 0;

        assertArrayEquals(expectedPcm(256), decode(fixture));
    }

    @Test
    void rejectsUnsupportedPcmSampleSize() throws Exception {
        FLACDecoder decoder = new FLACDecoder(stream(FLAC_16_44100));
        decoder.readMetadata();
        Frame frame = decoder.readNextFrame();
        StreamInfo streamInfo = decoder.getStreamInfo();
        java.lang.reflect.Field sampleSize = StreamInfo.class.getDeclaredField("bitsPerSample");
        sampleSize.setAccessible(true);
        sampleSize.setInt(streamInfo, 20);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () -> decoder.decodeFrame(frame, null));
        assertTrue(error.getMessage().contains("20 bits"));
    }

    private static byte[] decode(String encoded) throws Exception {
        return decode(Base64.getDecoder().decode(encoded));
    }

    private static byte[] decode(byte[] encoded) throws Exception {
        try (AudioInputStream flac = AudioSystem.getAudioInputStream(
                     new ByteArrayInputStream(encoded));
             AudioInputStream pcm = AudioSystem.getAudioInputStream(
                     AudioFormat.Encoding.PCM_SIGNED, flac)) {
            assertEquals(AudioFormat.Encoding.PCM_SIGNED, pcm.getFormat().getEncoding());
            assertFalse(pcm.getFormat().isBigEndian());
            return readAllBytes(pcm);
        }
    }

    private static <T> boolean hasProvider(Class<T> service, Class<? extends T> implementation) {
        for (T provider : ServiceLoader.load(service)) {
            if (provider.getClass() == implementation) return true;
        }
        return false;
    }

    private static ByteArrayInputStream stream(String encoded) {
        return new ByteArrayInputStream(Base64.getDecoder().decode(encoded));
    }

    private static byte[] expectedPcm(int length) {
        byte[] expected = new byte[length];
        for (int i = 0; i < expected.length; i++) expected[i] = (byte) (i * 31 + 17);
        return expected;
    }

    private static byte[] readAllBytes(AudioInputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[512];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        return output.toByteArray();
    }
}
