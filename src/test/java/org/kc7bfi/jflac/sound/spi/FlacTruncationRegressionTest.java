package org.kc7bfi.jflac.sound.spi;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Base64;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;


class FlacTruncationRegressionTest {
    private static final String FLAC_16_44100 =
            "ZkxhQwAAACIAQABAAAEGAAEGCsRC8AAAAEA6Vj4kzI26BV6WP0YbZOVAgQAAKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAD/+GkYAD8CQjARrI3m/DgweAbY5rxnI/acuwS6c/VkgP0ZKTBajxAAaFFuEqnJ/ZJoRFX4JHQ8nVLXm3Xm9tFqBz63WfEFIJuPBTM9MasM71lj/5kreN6c3qygPyMlTBZR4q9cABihVbie2lEEPVBd+D00PsqWKOERkO1Xm/TJ4e2sG2jgUJuT+rL5vv5MBgGoXCDb7bJt3Vos4b2TLlpYuOmNe+64qVJ30VKrzuq2HvlXtrnozeXqA3IsFMdlGGsPQAGJxcXKnSgqSOERN83R7fDVTv5M1/HYya88zB30wLiHtlp0/jXUrfXGtZ++ti5u/TV/fozklwVJ6AA0OsTBa7VlgFX3";

    @Test
    void knownTotalTruncationThrowsIOException() {
        byte[] truncated = truncateFixture();

        assertThrows(IOException.class, () -> decodeAll(truncated));
    }

    @Test
    void unknownTotalPhysicalEofRemainsAllowed() {
        byte[] unknownTotal = Base64.getDecoder().decode(FLAC_16_44100);
        unknownTotal[21] &= (byte) 0xf0;
        for (int i = 22; i <= 25; i++) unknownTotal[i] = 0;

        assertDoesNotThrow(() -> decodeAll(unknownTotal));
    }

    private static byte[] truncateFixture() {
        byte[] fixture = Base64.getDecoder().decode(FLAC_16_44100);
        return Arrays.copyOf(fixture, fixture.length / 2);
    }

    private static byte[] decodeAll(byte[] encoded) throws Exception {
        try (AudioInputStream flac = AudioSystem.getAudioInputStream(
                     new ByteArrayInputStream(encoded));
             AudioInputStream pcm = AudioSystem.getAudioInputStream(
                     AudioFormat.Encoding.PCM_SIGNED, flac)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] bytes = new byte[128];
            int count;
            while ((count = pcm.read(bytes)) != -1) output.write(bytes, 0, count);
            return output.toByteArray();
        }
    }
}
