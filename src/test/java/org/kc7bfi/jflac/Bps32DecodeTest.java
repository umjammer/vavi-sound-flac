package org.kc7bfi.jflac;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.stream.Stream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.kc7bfi.jflac.frame.Frame;
import org.kc7bfi.jflac.metadata.StreamInfo;
import org.kc7bfi.jflac.sound.spi.FlacAudioFileReader;
import org.kc7bfi.jflac.sound.spi.FlacFormatConversionProvider;
import org.kc7bfi.jflac.util.ByteData;
import org.kc7bfi.jflac.util.WavWriter;


/**
 * 32 bit streams, by libFLAC 1.5 and (ff) ffmpeg, against the MD5 the encoder left in them. The side
 * channel of those has 33 bits: "anti" is a full scale sine against its inverse, "extreme" full scale
 * DC of opposite signs, "wasted" has its low 8 bits clear.
 */
class Bps32DecodeTest {

    private static byte[] load(String name) throws IOException {
        try (InputStream is = Bps32DecodeTest.class.getResourceAsStream("/bps32/" + name + ".flac")) {
            return is.readAllBytes();
        }
    }

    @TestFactory
    Stream<DynamicTest> decodesToWhatWasEncoded() {
        return Stream.of(
                "anti-l8", "anti-l0", "near-l8", "noise-l8", "extreme-l8", "wasted-l8", "mono-l8", "mono-l0",
                "anti-ff-left_side", "anti-ff-right_side", "anti-ff-mid_side",
                "wasted-ff-left_side", "wasted-ff-right_side", "wasted-ff-mid_side"
        ).map(name -> DynamicTest.dynamicTest(name, () -> check(name)));
    }

    private static void check(String name) throws Exception {
        byte[] flac = load(name);
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(flac));
        decoder.readMetadata();
        StreamInfo info = decoder.getStreamInfo();
        assertEquals(32, info.getBitsPerSample());

        ByteArrayOutputStream pcm = new ByteArrayOutputStream();
        ByteArrayOutputStream wav = new ByteArrayOutputStream();
        WavWriter writer = new WavWriter(wav);
        writer.writeHeader(info);
        int header = wav.size();
        Frame frame;
        while ((frame = decoder.readNextFrame()) != null) {
            ByteData data = decoder.decodeFrame(frame, null);
            pcm.write(data.getData(), 0, data.getLen());
            writer.writeFrame(frame, decoder.getChannelData());
        }
        assertEquals(0, decoder.getBadFrames());
        assertEquals(info.getTotalSamples() * info.getChannels() * 4, pcm.size());
        assertArrayEquals(info.getMD5sum(), MessageDigest.getInstance("MD5").digest(pcm.toByteArray()));
        assertArrayEquals(pcm.toByteArray(), Arrays.copyOfRange(wav.toByteArray(), header, wav.size()));

        // javax.sound
        try (AudioInputStream source = new FlacAudioFileReader().getAudioInputStream(new BufferedInputStream(new ByteArrayInputStream(flac)));
             AudioInputStream converted = new FlacFormatConversionProvider().getAudioInputStream(AudioFormat.Encoding.PCM_SIGNED, source)) {
            assertEquals(32, converted.getFormat().getSampleSizeInBits());
            assertArrayEquals(pcm.toByteArray(), converted.readAllBytes());
        }
    }
}
