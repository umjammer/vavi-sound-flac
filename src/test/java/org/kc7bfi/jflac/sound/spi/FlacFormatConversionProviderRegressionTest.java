package org.kc7bfi.jflac.sound.spi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;


class FlacFormatConversionProviderRegressionTest {
    private final FlacFormatConversionProvider provider =
            new FlacFormatConversionProvider();
    private final AudioFormat sourceFormat = new AudioFormat(
            FlacEncoding.FLAC, 44100, 16, 2,
            AudioSystem.NOT_SPECIFIED, AudioSystem.NOT_SPECIFIED, false);

    @Test
    void reportsAndExecutesOnlyCanonicalConcretePcmTarget() throws Exception {
        AudioFormat target = pcm(44100, 16, 2, 4, 44100, false);

        assertTrue(provider.isConversionSupported(target, sourceFormat));
        try (AudioInputStream converted = provider.getAudioInputStream(
                target, sourceStream())) {
            assertEquals(target, converted.getFormat());
        }
    }

    @Test
    void targetFormatQueryReturnsCanonicalPcmFields() {
        AudioFormat[] targets = provider.getTargetFormats(
                AudioFormat.Encoding.PCM_SIGNED, sourceFormat);

        assertEquals(1, targets.length);
        assertEquals(44100, targets[0].getSampleRate());
        assertEquals(16, targets[0].getSampleSizeInBits());
        assertEquals(2, targets[0].getChannels());
        assertEquals(4, targets[0].getFrameSize());
        assertEquals(44100, targets[0].getFrameRate());
        assertFalse(targets[0].isBigEndian());
    }

    @Test
    void rejectsEveryNonCanonicalConcreteTargetInQueryAndExecution() {
        AudioFormat[] invalidTargets = {
                pcm(48000, 16, 2, 4, 44100, false),
                pcm(44100, 8, 2, 2, 44100, false),
                pcm(44100, 16, 1, 2, 44100, false),
                new AudioFormat(AudioFormat.Encoding.PCM_UNSIGNED,
                        44100, 16, 2, 4, 44100, false),
                pcm(44100, 16, 2, 4, 44100, true),
                pcm(44100, 16, 2, 3, 44100, false),
                pcm(44100, 16, 2, 4, 48000, false)
        };

        for (AudioFormat target : invalidTargets) {
            assertFalse(provider.isConversionSupported(target, sourceFormat),
                    target.toString());
            assertThrows(IllegalArgumentException.class,
                    () -> provider.getAudioInputStream(target, sourceStream()),
                    target.toString());
        }
    }

    private AudioInputStream sourceStream() {
        return new AudioInputStream(new ByteArrayInputStream(new byte[0]),
                sourceFormat, AudioSystem.NOT_SPECIFIED);
    }

    private static AudioFormat pcm(float sampleRate, int sampleSize, int channels,
            int frameSize, float frameRate, boolean bigEndian) {
        return new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, sampleRate,
                sampleSize, channels, frameSize, frameRate, bigEndian);
    }
}
