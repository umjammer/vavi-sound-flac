/*
 * libFLAC - Free Lossless Audio Codec library
 * Copyright (C) 2001,2002,2003  Josh Coalson
 *
 * This library is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Library General Public
 * License as published by the Free Software Foundation; either
 * version 2 of the License, or (at your option) any later version.
 *
 * This library is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU
 * Library General Public License for more details.
 *
 * You should have received a copy of the GNU Library General Public
 * License along with this library; if not, write to the
 * Free Software Foundation, Inc., 59 Temple Place - Suite 330,
 * Boston, MA  02111-1307, USA.
 */

package org.kc7bfi.jflac.sound.spi;

import java.util.logging.Logger;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.spi.FormatConversionProvider;


/**
 * A format conversion provider provides format conversion services from one or
 * more input formats to one or more output formats. Converters include codecs,
 * which encode and/or decode audio data, as well as transcoders, etc. Format
 * converters provide methods for determining what conversions are supported and
 * for obtaining an audio stream from which converted data can be read. The
 * source format represents the format of the incoming audio data, which will be
 * converted. The target format represents the format of the processed,
 * converted audio data. This is the format of the data that can be read from
 * the stream returned by one of the getAudioInputStream methods.
 *
 * @author Marc Gimpel, Wimba S.A. (marc@wimba.com)
 * @author Florian Bomers
 * @version $Revision: 1.1 $
 */
public class FlacFormatConversionProvider extends FormatConversionProvider {

    private static final Logger logger = Logger.getLogger(FlacFormatConversionProvider.class.getName());

    /** to disable encoding */
    private static final boolean HAS_ENCODING = false;

    @Override
    public AudioFormat.Encoding[] getSourceEncodings() {
        if (HAS_ENCODING) {
            return new AudioFormat.Encoding[] { FlacEncoding.FLAC, AudioFormat.Encoding.PCM_SIGNED };
        } else {
            return new AudioFormat.Encoding[] { FlacEncoding.FLAC };
        }
    }

    @Override
    public AudioFormat.Encoding[] getTargetEncodings() {
        if (HAS_ENCODING) {
            return new AudioFormat.Encoding[] { FlacEncoding.FLAC, AudioFormat.Encoding.PCM_SIGNED };
        } else {
            return new AudioFormat.Encoding[] { FlacEncoding.PCM_SIGNED };
        }
    }

    private boolean isBitSizeOK(AudioFormat format, boolean notSpecifiedOK) {
        int bitSize = format.getSampleSizeInBits();
        return (notSpecifiedOK && (bitSize == AudioSystem.NOT_SPECIFIED))
                || (bitSize == 8) || (bitSize == 16) || (bitSize == 24) || (bitSize == 32);
    }

    private boolean isChannelsOK(AudioFormat format, boolean notSpecifiedOK) {
        int channels = format.getChannels();
        return (notSpecifiedOK && (channels == AudioSystem.NOT_SPECIFIED))
                || (channels == 1) || (channels == 2);
    }

    private boolean isDecodeSupported(AudioFormat sourceFormat, boolean notSpecifiedOK) {
        return isBitSizeOK(sourceFormat, notSpecifiedOK)
                && isChannelsOK(sourceFormat, notSpecifiedOK)
                && sourceFormat.getEncoding().equals(FlacEncoding.FLAC);
    }

    private AudioFormat getCanonicalPcmFormat(AudioFormat sourceFormat) {
        int channels = sourceFormat.getChannels();
        int sampleSize = sourceFormat.getSampleSizeInBits();
        int frameSize = channels == AudioSystem.NOT_SPECIFIED
                || sampleSize == AudioSystem.NOT_SPECIFIED
                ? AudioSystem.NOT_SPECIFIED
                : channels * ((sampleSize + 7) / 8);
        return new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                sourceFormat.getSampleRate(), sampleSize, channels, frameSize,
                sourceFormat.getSampleRate(), false);
    }

    private boolean isCanonicalPcmTarget(AudioFormat targetFormat, AudioFormat sourceFormat) {
        if (!isDecodeSupported(sourceFormat, false)) return false;

        AudioFormat canonical = getCanonicalPcmFormat(sourceFormat);
        return targetFormat.getEncoding().equals(canonical.getEncoding())
                && targetFormat.getSampleRate() == canonical.getSampleRate()
                && targetFormat.getSampleSizeInBits() == canonical.getSampleSizeInBits()
                && targetFormat.getChannels() == canonical.getChannels()
                && targetFormat.getFrameSize() == canonical.getFrameSize()
                && targetFormat.getFrameRate() == canonical.getFrameRate()
                && !targetFormat.isBigEndian();
    }

    @Override
    public AudioFormat.Encoding[] getTargetEncodings(AudioFormat sourceFormat) {
        boolean bitSizeOK = isBitSizeOK(sourceFormat, true);
        boolean channelsOK = isChannelsOK(sourceFormat, true);
        if (HAS_ENCODING
                && bitSizeOK
                && channelsOK
                && !sourceFormat.isBigEndian()
                && sourceFormat.getEncoding().equals(
                AudioFormat.Encoding.PCM_SIGNED)) {
            // encoder
logger.finer("FLAC converter: can encode to PCM: " + sourceFormat);
            return new AudioFormat.Encoding[] { FlacEncoding.FLAC };
        } else if (isDecodeSupported(sourceFormat, true)) {
            // decoder
logger.finer("FLAC converter: can decode to FLAC: " + sourceFormat);
            return new AudioFormat.Encoding[] { AudioFormat.Encoding.PCM_SIGNED };
        } else {
logger.finer("FLAC converter: cannot de/encode: " + sourceFormat);
            return new AudioFormat.Encoding[] {};
        }
    }

    @Override
    public AudioFormat[] getTargetFormats(AudioFormat.Encoding targetEncoding, AudioFormat sourceFormat) {
        return getTargetFormats(targetEncoding, sourceFormat, true);
    }

    /**
     * Like getTargetFormats(AudioFormat.Encoding, AudioFormat), but with
     * additional choice if AudioSystem.NOT_SPECIFIED is supported in
     * sourceFormat's bitSize or channels.
     *
     * @param notSpecifiedOK if true, bitSize and channels can have value
     *                       AudioSystem.NOT_SPECIFIED
     * @return array of supported target formats.
     */
    private AudioFormat[] getTargetFormats(AudioFormat.Encoding targetEncoding, AudioFormat sourceFormat, boolean notSpecifiedOK) {
        boolean bitSizeOK = isBitSizeOK(sourceFormat, notSpecifiedOK);
        boolean channelsOK = isChannelsOK(sourceFormat, notSpecifiedOK);
        if (HAS_ENCODING
                && bitSizeOK
                && channelsOK
                && !sourceFormat.isBigEndian()
                && sourceFormat.getEncoding().equals(
                AudioFormat.Encoding.PCM_SIGNED)
                && targetEncoding.equals(FlacEncoding.FLAC)) {
            // encode to FLAC
logger.finer("FLAC converter: can encode: " + sourceFormat + " to " + targetEncoding);
            return new AudioFormat[] {
                    new AudioFormat(FlacEncoding.FLAC,
                            sourceFormat.getSampleRate(), //
                            AudioSystem.NOT_SPECIFIED,    // sample size in bits
                            sourceFormat.getChannels(),   //
                            AudioSystem.NOT_SPECIFIED,    // frame size
                            AudioSystem.NOT_SPECIFIED,    // frame rate
                            false)
            }; // little endian
        } else if (isDecodeSupported(sourceFormat, notSpecifiedOK)
                && targetEncoding.equals(AudioFormat.Encoding.PCM_SIGNED)) {
            // decode to PCM
logger.finer("FLAC converter: can decode: " + sourceFormat + " to " + targetEncoding);
            return new AudioFormat[] {
                    getCanonicalPcmFormat(sourceFormat)
            };
        } else {
logger.finer("FLAC converter: cannot de/encode: " + sourceFormat + " to " + targetEncoding);
            return new AudioFormat[] {};
        }
    }

    @Override
    public AudioInputStream getAudioInputStream(AudioFormat.Encoding targetEncoding, AudioInputStream sourceStream) {
        AudioFormat[] formats = getTargetFormats(targetEncoding, sourceStream.getFormat(), false);
        if (formats.length > 0) {
            return getAudioInputStream(formats[0], sourceStream);
        } else {
            throw new IllegalArgumentException("conversion not supported");
        }
    }

    @Override
    public AudioInputStream getAudioInputStream(AudioFormat targetFormat, AudioInputStream sourceStream) {
        AudioFormat sourceFormat = sourceStream.getFormat();
        if (!isCanonicalPcmTarget(targetFormat, sourceFormat)) {
            throw new IllegalArgumentException("conversion not supported");
        }
        return new Flac2PcmAudioInputStream(sourceStream, targetFormat, -1);
    }

    @Override
    public boolean isConversionSupported(AudioFormat targetFormat, AudioFormat sourceFormat) {
        return isCanonicalPcmTarget(targetFormat, sourceFormat);
    }
}
