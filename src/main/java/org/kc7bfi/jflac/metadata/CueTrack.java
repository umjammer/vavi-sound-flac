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

package org.kc7bfi.jflac.metadata;

import java.io.IOException;

import org.kc7bfi.jflac.io.BitInputStream;


/**
 * An entry into the cue sheet.
 *
 * @author kc7bfi
 */
public class CueTrack {
    static final int MIN_LENGTH_BYTES = 36;

    private static final int CUESHEET_TRACK_OFFSET_LEN = 64; // bits
    private static final int CUESHEET_TRACK_NUMBER_LEN = 8; // bits
    private static final int CUESHEET_TRACK_ISRC_LEN = 12 * 8; // bits
    private static final int CUESHEET_TRACK_TYPE_LEN = 1; // bit
    private static final int CUESHEET_TRACK_PRE_EMPHASIS_LEN = 1; // bit
    private static final int CUESHEET_TRACK_RESERVED_LEN = 6 + 13 * 8; // bits
    private static final int CUESHEET_TRACK_NUM_INDICES_LEN = 8; // bits

    /** Track offset in samples, relative to the beginning of the FLAC audio stream. */
    protected long offset;
    /** The track number. */
    protected byte number;
    /** Track ISRC.  This is a 12-digit alphanumeric code plus a trailing '\0' */
    protected final byte[] isrc = new byte[13];
    /** The track type: 0 for audio, 1 for non-audio. */
    protected int type;
    /** The pre-emphasis flag: 0 for no pre-emphasis, 1 for pre-emphasis. */
    protected int preEmphasis;
    /** The number of track index points. */
    protected int numIndices;
    /** NULL if num_indices == 0, else pointer to array of index points. */
    protected CueIndex[] indices;
    private int length;

    /**
     * The constructor.
     *
     * @param is The InputBitStream
     * @throws IOException Thrown if error reading from InputBitStream
     */
    public CueTrack(BitInputStream is) throws IOException {
        this(is, Integer.MAX_VALUE);
    }

    CueTrack(BitInputStream is, int enclosingLength) throws IOException {
        if (enclosingLength < MIN_LENGTH_BYTES) {
            throw new IOException("Truncated cue sheet track");
        }
        offset = is.readRawULong(CUESHEET_TRACK_OFFSET_LEN);
        number = (byte) is.readRawUInt(CUESHEET_TRACK_NUMBER_LEN);
        is.readByteBlockAlignedNoCRC(isrc, CUESHEET_TRACK_ISRC_LEN / 8);
        type = is.readRawUInt(CUESHEET_TRACK_TYPE_LEN);
        preEmphasis = is.readRawUInt(CUESHEET_TRACK_PRE_EMPHASIS_LEN);
        is.skipBitsNoCRC(CUESHEET_TRACK_RESERVED_LEN);
        numIndices = is.readRawUInt(CUESHEET_TRACK_NUM_INDICES_LEN);
        if (numIndices > (enclosingLength - MIN_LENGTH_BYTES) / CueIndex.LENGTH_BYTES) {
            throw new IOException("Cue sheet index count exceeds metadata block");
        }
        length = MIN_LENGTH_BYTES + numIndices * CueIndex.LENGTH_BYTES;
        if (numIndices > 0) {
            indices = new CueIndex[numIndices];
            for (int j = 0; j < numIndices; j++) {
                indices[j] = new CueIndex(is);
            }
        }
    }

    int getLength() {
        return length;
    }
}
