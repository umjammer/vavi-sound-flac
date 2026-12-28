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

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.net.URL;
import java.nio.file.Files;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import javax.sound.sampled.spi.AudioFileReader;

import org.kc7bfi.jflac.Constants;
import org.kc7bfi.jflac.FLACDecoder;
import org.kc7bfi.jflac.io.BitInputStream;
import org.kc7bfi.jflac.io.BitOutputStream;
import org.kc7bfi.jflac.metadata.StreamInfo;

import static java.lang.System.getLogger;


/**
 * Provider for Flac audio file reading services. This implementation can parse
 * the format information from Flac audio file, and can produce audio input
 * streams from files of this type.
 *
 * @author Marc Gimpel, Wimba S.A. (marc@wimba.com)
 * @version $Revision: 1.8 $
 */
public class FlacAudioFileReader extends AudioFileReader {

    private static final Logger logger = getLogger(FlacAudioFileReader.class.getName());

    private static final int HEADER_MARK_LIMIT = 1024 * 1024;

    private static final class ParsedHeader {
        private final FLACDecoder decoder;
        private final StreamInfo streamInfo;
        private final AudioFileFormat fileFormat;

        private ParsedHeader(FLACDecoder decoder, StreamInfo streamInfo) {
            this.decoder = decoder;
            this.streamInfo = streamInfo;
            this.fileFormat = new AudioFileFormat(
                    FlacFileFormatType.FLAC,
                    new FlacAudioFormat(streamInfo),
                    AudioSystem.NOT_SPECIFIED);
        }
    }

    /**
     * Obtains the audio file format of the File provided. The File must point
     * to valid audio file data.
     *
     * @param file the File from which file format information should be extracted.
     * @return an AudioFileFormat object describing the audio file format.
     * @throws UnsupportedAudioFileException if the File does not point to a valid audio file data
     *                                       recognized by the system.
     * @throws IOException                   if an I/O exception occurs.
     */
    @Override
    public AudioFileFormat getAudioFileFormat(File file) throws UnsupportedAudioFileException, IOException {
        try (InputStream inputStream = Files.newInputStream(file.toPath())) {
            return parseHeader(inputStream).fileFormat;
        }
    }

    /**
     * Obtains an audio input stream from the URL provided. The URL must point
     * to valid audio file data.
     *
     * @param url the URL for which the AudioInputStream should be constructed.
     * @return an AudioInputStream object based on the audio file data pointed
     * to by the URL.
     * @throws UnsupportedAudioFileException if the File does not point to a valid audio file data
     *                                       recognized by the system.
     * @throws IOException                   if an I/O exception occurs.
     */
    @Override
    public AudioFileFormat getAudioFileFormat(URL url) throws UnsupportedAudioFileException, IOException {
        try (InputStream inputStream = url.openStream()) {
            return parseHeader(inputStream).fileFormat;
        }
    }

    /**
     * Obtains an audio input stream from the input stream provided.
     *
     * @param stream the input stream from which the AudioInputStream should be constructed.
     * @return an AudioInputStream object based on the audio file data contained
     * in the input stream.
     * @throws UnsupportedAudioFileException if the File does not point to a valid audio file data
     *                                       recognized by the system.
     * @throws IOException                   if an I/O exception occurs.
     */
    @Override
    public AudioFileFormat getAudioFileFormat(InputStream stream) throws UnsupportedAudioFileException, IOException {
        boolean marked = stream.markSupported();
        if (marked) stream.mark(HEADER_MARK_LIMIT);
        try {
            return parseHeader(stream).fileFormat;
        } finally {
            if (marked) stream.reset();
        }
    }

    /**
     * Return the AudioFileFormat from the given InputStream. Implementation.
     *
     * @param bitStream input to decode
     * @param mediaLength unused
     * @return an AudioInputStream object based on the audio file data contained
     * in the input stream.
     * @throws UnsupportedAudioFileException if the File does not point to a valid audio file data
     *                                       recognized by the system.
     * @throws IOException                   if an I/O exception occurs.
     */
    protected AudioFileFormat getAudioFileFormat(InputStream bitStream, int mediaLength) throws UnsupportedAudioFileException, IOException {
        return getAudioFileFormat(bitStream);
    }

    @Override
    public AudioInputStream getAudioInputStream(File file) throws UnsupportedAudioFileException, IOException {
        InputStream inputStream = Files.newInputStream(file.toPath());
        try {
            return createAudioInputStream(inputStream);
        } catch (UnsupportedAudioFileException | IOException e) {
            inputStream.close();
            throw e;
        }
    }

    @Override
    public AudioInputStream getAudioInputStream(URL url) throws UnsupportedAudioFileException, IOException {
        InputStream inputStream = url.openStream();
        try {
            return createAudioInputStream(inputStream);
        } catch (UnsupportedAudioFileException | IOException e) {
            inputStream.close();
            throw e;
        }
    }

    @Override
    public AudioInputStream getAudioInputStream(InputStream stream) throws UnsupportedAudioFileException, IOException {
        if (!stream.markSupported()) {
            throw new UnsupportedAudioFileException("FLAC stream probing requires mark/reset support");
        }
        stream.mark(HEADER_MARK_LIMIT);
        try {
            return createAudioInputStream(stream);
        } catch (UnsupportedAudioFileException e) {
            stream.reset();
            throw e;
        }
    }

    /**
     * Obtains an audio input stream from the input stream provided. The stream
     * must point to valid audio file data.
     *
     * @param inputStream the input stream from which the AudioInputStream should be
     *                    constructed.
     * @param mediaLength unused
     * @return an AudioInputStream object based on the audio file data contained
     * in the input stream.
     * @throws UnsupportedAudioFileException if the File does not point to a valid audio file data
     *                                       recognized by the system.
     * @throws IOException                   if an I/O exception occurs.
     */
    protected AudioInputStream getAudioInputStream(InputStream inputStream, int mediaLength) throws UnsupportedAudioFileException, IOException {
        return getAudioInputStream(inputStream);
    }

    private ParsedHeader parseHeader(InputStream stream) throws UnsupportedAudioFileException {
        try {
            FLACDecoder decoder = new FLACDecoder(stream);
            StreamInfo streamInfo = decoder.readStreamInfo();
            if (streamInfo == null) {
logger.log(Level.DEBUG, "FLAC file reader: no stream info found");
                throw new UnsupportedAudioFileException("No StreamInfo found");
            }
            ParsedHeader parsed = new ParsedHeader(decoder, streamInfo);
logger.log(Level.DEBUG, "FLAC file reader: got stream with format " + parsed.fileFormat.getFormat());
            return parsed;
        } catch (IOException e) {
logger.log(Level.DEBUG, "FLAC file reader: not a FLAC stream");
logger.log(Level.TRACE, e.getMessage(), e);
            UnsupportedAudioFileException unsupported = new UnsupportedAudioFileException(e.getMessage());
            unsupported.initCause(e);
            throw unsupported;
        }
    }

    private AudioInputStream createAudioInputStream(InputStream inputStream) throws UnsupportedAudioFileException, IOException {
        ParsedHeader parsed = parseHeader(inputStream);

        // push back the StreamInfo
        ByteArrayOutputStream byteOutStream = new ByteArrayOutputStream();
        BitOutputStream bitOutStream = new BitOutputStream(byteOutStream);
        bitOutStream.writeByteBlock(Constants.STREAM_SYNC_STRING, Constants.STREAM_SYNC_STRING.length);
        parsed.streamInfo.write(bitOutStream, parsed.streamInfo.isLast());

        // flush bit input stream
        BitInputStream bis = parsed.decoder.getBitInputStream();
        int bytesLeft = bis.getInputBytesUnconsumed();
        byte[] b = new byte[bytesLeft];
        bis.readByteBlockAlignedNoCRC(b, bytesLeft);
        byteOutStream.write(b);

        ByteArrayInputStream byteInStream = new ByteArrayInputStream(byteOutStream.toByteArray());

        SequenceInputStream sequenceInputStream = new SequenceInputStream(byteInStream, inputStream);
        return new AudioInputStream(sequenceInputStream, parsed.fileFormat.getFormat(), AudioSystem.NOT_SPECIFIED);
    }
}
