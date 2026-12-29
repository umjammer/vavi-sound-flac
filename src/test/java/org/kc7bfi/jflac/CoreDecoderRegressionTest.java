package org.kc7bfi.jflac;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;

import org.junit.jupiter.api.Test;
import org.kc7bfi.jflac.frame.ChannelFixed;
import org.kc7bfi.jflac.frame.ChannelLPC;
import org.kc7bfi.jflac.frame.Frame;
import org.kc7bfi.jflac.frame.Header;
import org.kc7bfi.jflac.io.BitInputStream;
import org.kc7bfi.jflac.metadata.StreamInfo;
import org.kc7bfi.jflac.util.CRC8;
import org.kc7bfi.jflac.util.CRC16;


class CoreDecoderRegressionTest {

    @Test
    void restoresNegativeLpcShiftsInNarrowAndWidePaths() {
        int[] narrow = { 2, 0 };
        LPCPredictor.restoreSignal(new int[] { 1 }, 1, new int[] { 3 }, 1, -1, narrow, 1);
        assertEquals(13, narrow[1]);

        int[] wide = { 2, 0 };
        LPCPredictor.restoreSignalWide(new int[] { 1 }, 1, new int[] { 3 }, 1, -1, wide, 1);
        assertEquals(13, wide[1]);
    }

    @Test
    void decodesHighRice2FoldedValuesWithoutIntegerOverflow() throws Exception {
        BitInputStream input = new BitInputStream(new ByteArrayInputStream(
                riceValues(30, 0xffff_fffeL, 0xffff_ffffL)));
        int[] values = new int[2];

        input.readRiceSignedBlock(values, 0, values.length, 30);

        assertEquals(Integer.MAX_VALUE, values[0]);
        assertEquals(Integer.MIN_VALUE, values[1]);
    }

    @Test
    void rejectsRice2FoldedValuesOutsideSignedIntMapping() {
        BitInputStream input = new BitInputStream(new ByteArrayInputStream(
                riceValues(30, 0x1_0000_0000L)));

        IOException error = assertThrows(
                IOException.class, () -> input.readRiceSignedBlock(new int[1], 0, 1, 30));
        assertTrue(error.getMessage().contains("signed 32-bit"));
    }

    @Test
    void frameHeaderUsesBlockingStrategyBitAndFixedBlockSize() throws Exception {
        StreamInfo fixedInfo = streamInfo(16, 32, 44100, 1, 16, 0);
        Header fixed = header(fixedInfo, false, 6, 9, 0, 4, 3, 15);
        assertEquals(16, fixed.blockSize);
        assertEquals(96, fixed.sampleNumber);
        assertEquals(3, fixed.frameNumber);

        StreamInfo variableInfo = streamInfo(16, 16, 44100, 1, 16, 0);
        Header variable = header(variableInfo, true, 6, 9, 0, 4, 5, 15);
        assertEquals(5, variable.sampleNumber);
        assertEquals(-1, variable.frameNumber);
    }

    @Test
    void rejectsPredictorsLargerThanTheirBlockAsCheckedDecodeErrors() throws Exception {
        StreamInfo info = streamInfo(16, 16, 44100, 1, 16, 0);
        Header oneSample = header(info, false, 6, 9, 0, 4, 0, 0);

        assertThrows(FrameDecodeException.class, () -> new ChannelFixed(
                new BitInputStream(new ByteArrayInputStream(new byte[0])), oneSample,
                new ChannelData(1), 8, 0, 4));
        assertThrows(FrameDecodeException.class, () -> new ChannelLPC(
                new BitInputStream(new ByteArrayInputStream(new byte[0])), oneSample,
                new ChannelData(1), 8, 0, 2));
    }

    @Test
    void rejectsInvalidRicePartitioningAsCheckedDecodeError() throws Exception {
        StreamInfo info = streamInfo(16, 16, 44100, 1, 16, 0);
        Header sixSamples = header(info, false, 6, 9, 0, 4, 0, 5);
        BitInputStream residual = new BitInputStream(new ByteArrayInputStream(new byte[] { 0x08 }));

        FrameDecodeException error = assertThrows(FrameDecodeException.class, () -> new ChannelFixed(
                residual, sixSamples, new ChannelData(6), 8, 0, 0));
        assertTrue(error.getMessage().contains("not divisible"));
    }

    @Test
    void rejectsWastedBitsThatConsumeTheEntireSubframeSample() throws Exception {
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(new byte[] { 0x01, 0x01 }));
        Header header = header(streamInfo(16, 16, 44100, 1, 16, 0),
                false, 6, 9, 0, 4, 0, 15);
        java.lang.reflect.Field frameField = FLACDecoder.class.getDeclaredField("frame");
        frameField.setAccessible(true);
        Frame frame = (Frame) frameField.get(decoder);
        frame.header = header;
        decoder.getChannelData()[0] = new ChannelData(header.blockSize);
        Method readSubframe = FLACDecoder.class.getDeclaredMethod("readSubframe", int.class, int.class);
        readSubframe.setAccessible(true);

        InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                () -> readSubframe.invoke(decoder, 0, 8));
        assertInstanceOf(FrameDecodeException.class, thrown.getCause());
    }

    @Test
    void variableMetadataLengthsCannotEscapeTheirMetadataBlock() {
        byte[] vorbis = new byte[8];
        vorbis[0] = 100;
        assertThrows(IOException.class, () -> decoderWithMetadata(4, vorbis).readMetadata());

        byte[] picture = new byte[32];
        Arrays.fill(picture, 4, 8, (byte) 0xff);
        assertThrows(IOException.class, () -> decoderWithMetadata(6, picture).readMetadata());

        byte[] cueSheet = new byte[396];
        cueSheet[cueSheet.length - 1] = 1;
        assertThrows(IOException.class, () -> decoderWithMetadata(5, cueSheet).readMetadata());
    }

    @Test
    void requiresExactAndCoreValidStreamInfo() {
        assertThrows(IOException.class,
                () -> decoderWithMetadata(0, new byte[33]).readMetadata());

        byte[] invalid = streamInfoBody(0, 16, 44100, 1, 16, 0);
        assertThrows(IOException.class,
                () -> decoderWithMetadata(0, invalid).readMetadata());
    }

    @Test
    void acceptsFullTwentyBitStreamInfoSampleRateRangeExceptZero() throws Exception {
        assertEquals(768000, streamInfo(16, 16, 768000, 1, 16, 0).getSampleRate());
        assertEquals(1048575, streamInfo(16, 16, 1048575, 1, 16, 0).getSampleRate());
        assertThrows(IOException.class, () -> streamInfo(16, 16, 0, 1, 16, 0));
    }

    @Test
    void distinguishesCleanFrameSearchEofFromTruncatedFrame() throws Exception {
        byte[] metadataOnly = flac(0, streamInfoBody(16, 16, 44100, 1, 16, 0), new byte[0]);
        FLACDecoder clean = new FLACDecoder(new ByteArrayInputStream(metadataOnly));
        clean.readMetadata();
        assertNull(clean.readNextFrame());
        assertTrue(clean.isEOF());

        byte[] truncated = flac(0, streamInfoBody(16, 16, 44100, 1, 16, 0),
                new byte[] { (byte) 0xff, (byte) 0xf8 });
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(truncated));
        decoder.readMetadata();
        assertThrows(IOException.class, decoder::readNextFrame);
    }

    @Test
    void loneSyncPrefixAtPhysicalEofIsStillCleanFrameSearchEof() throws Exception {
        byte[] stream = flac(0, streamInfoBody(16, 16, 44100, 1, 16, 0),
                new byte[] { (byte) 0xff });
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(stream));
        decoder.readMetadata();

        assertNull(decoder.readNextFrame());
    }

    @Test
    void validatesFrameFormatAndBlockSizeAgainstStreamInfo() throws Exception {
        assertFrameRejected(6, 10, 0, 4, 15, "sample rate");
        assertFrameRejected(6, 9, 1, 4, 15, "channel count");
        assertFrameRejected(6, 9, 0, 1, 15, "bits per sample");
        assertFrameRejected(6, 9, 0, 4, 16, "block size");
    }

    @Test
    void acceptsShortBlockOnlyForKnownFinalFrame() throws Exception {
        byte[] finalFrame = constantFrame(true, 0, 7);
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(
                flac(0, streamInfoBody(16, 16, 44100, 1, 16, 8), finalFrame)));
        decoder.readMetadata();

        Frame decoded = decoder.readNextFrame();
        assertNotNull(decoded);
        assertEquals(8, decoded.header.blockSize);

        assertShortFrameRejected(9);
        assertShortFrameRejected(0);
    }

    private static void assertShortFrameRejected(long totalSamples) throws Exception {
        byte[] frame = constantFrame(true, 0, 7);
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(
                flac(0, streamInfoBody(16, 16, 44100, 1, 16, totalSamples), frame)));
        decoder.readMetadata();

        IOException error = assertThrows(IOException.class, decoder::readNextFrame);
        assertInstanceOf(FrameDecodeException.class, error.getCause());
        assertTrue(error.getCause().getMessage().contains("block size"));
    }

    private static void assertFrameRejected(
            int blockCode, int rateCode, int channelCode, int bpsCode,
            int blockHint, String message) throws Exception {
        byte[] body = streamInfoBody(16, 16, 44100, 1, 16, 0);
        byte[] frameHeader = frameHeader(false, blockCode, rateCode, channelCode, bpsCode, 0, blockHint);
        FLACDecoder decoder = new FLACDecoder(new ByteArrayInputStream(flac(0, body, frameHeader)));
        decoder.readMetadata();

        IOException error = assertThrows(IOException.class, decoder::readNextFrame);
        assertInstanceOf(FrameDecodeException.class, error.getCause());
        assertTrue(error.getCause().getMessage().contains(message));
    }

    private static FLACDecoder decoderWithMetadata(int type, byte[] body) {
        return new FLACDecoder(new ByteArrayInputStream(flac(type, body, new byte[0])));
    }

    private static StreamInfo streamInfo(
            int minBlock, int maxBlock, int sampleRate, int channels,
            int bitsPerSample, long totalSamples) throws IOException {
        byte[] body = streamInfoBody(
                minBlock, maxBlock, sampleRate, channels, bitsPerSample, totalSamples);
        return new StreamInfo(
                new BitInputStream(new ByteArrayInputStream(body)), body.length, true);
    }

    private static byte[] streamInfoBody(
            int minBlock, int maxBlock, int sampleRate, int channels,
            int bitsPerSample, long totalSamples) {
        byte[] body = new byte[34];
        body[0] = (byte) (minBlock >>> 8);
        body[1] = (byte) minBlock;
        body[2] = (byte) (maxBlock >>> 8);
        body[3] = (byte) maxBlock;
        long packed = ((long) sampleRate << 44)
                | ((long) (channels - 1) << 41)
                | ((long) (bitsPerSample - 1) << 36)
                | totalSamples;
        for (int i = 17; i >= 10; i--) {
            body[i] = (byte) packed;
            packed >>>= 8;
        }
        return body;
    }

    private static Header header(
            StreamInfo info, boolean variable, int blockCode, int rateCode,
            int channelCode, int bpsCode, long number, int blockHint) throws Exception {
        byte[] encoded = frameHeader(
                variable, blockCode, rateCode, channelCode, bpsCode, number, blockHint);
        byte[] warmup = { encoded[0], encoded[1] };
        return new Header(new BitInputStream(new ByteArrayInputStream(
                Arrays.copyOfRange(encoded, 2, encoded.length))), warmup, info);
    }

    private static byte[] frameHeader(
            boolean variable, int blockCode, int rateCode, int channelCode,
            int bpsCode, long number, int blockHint) {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        raw.write(0xff);
        raw.write(variable ? 0xf9 : 0xf8);
        raw.write((blockCode << 4) | rateCode);
        raw.write((channelCode << 4) | (bpsCode << 1));
        raw.write((int) number);
        if (blockCode == 6) raw.write(blockHint);
        byte[] withoutCrc = raw.toByteArray();
        raw.write(CRC8.calc(withoutCrc, withoutCrc.length));
        return raw.toByteArray();
    }

    private static byte[] constantFrame(boolean variable, long sampleNumber, int blockHint) {
        byte[] header = frameHeader(variable, 6, 0, 0, 0, sampleNumber, blockHint);
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(header, 0, header.length);
        frame.write(0);
        frame.write(0);
        frame.write(0);
        byte[] withoutCrc = frame.toByteArray();
        short crc = 0;
        for (byte value : withoutCrc) crc = CRC16.update(value, crc);
        frame.write(crc >>> 8);
        frame.write(crc);
        return frame.toByteArray();
    }

    private static byte[] flac(int metadataType, byte[] body, byte[] trailing) {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        stream.write('f');
        stream.write('L');
        stream.write('a');
        stream.write('C');
        stream.write(0x80 | metadataType);
        stream.write(body.length >>> 16);
        stream.write(body.length >>> 8);
        stream.write(body.length);
        stream.write(body, 0, body.length);
        stream.write(trailing, 0, trailing.length);
        return stream.toByteArray();
    }

    private static byte[] riceValues(int parameter, long... foldedValues) {
        BitWriter writer = new BitWriter();
        long remainderMask = (1L << parameter) - 1;
        for (long folded : foldedValues) {
            long quotient = folded >>> parameter;
            for (long i = 0; i < quotient; i++) writer.write(0);
            writer.write(1);
            writer.write(folded & remainderMask, parameter);
        }
        return writer.toByteArray();
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream output = new ByteArrayOutputStream();
        private int current;
        private int bits;

        void write(long value, int count) {
            for (int i = count - 1; i >= 0; i--) write((int) (value >>> i) & 1);
        }

        void write(int bit) {
            current = (current << 1) | bit;
            if (++bits == 8) {
                output.write(current);
                current = 0;
                bits = 0;
            }
        }

        byte[] toByteArray() {
            if (bits != 0) output.write(current << (8 - bits));
            return output.toByteArray();
        }
    }
}
