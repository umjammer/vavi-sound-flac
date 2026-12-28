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
import java.nio.charset.StandardCharsets;

import org.kc7bfi.jflac.io.BitInputStream;


/**
 * An entry into the Vorbis comment.
 *
 * @author kc7bfi
 */
public class VorbisString {

    protected byte[] entry = new byte[0];
    private int length;

    /**
     * The constructor.
     *
     * @param is The InputBitStream
     * @throws IOException Thrown if error reading from InputBitStream
     */
    public VorbisString(BitInputStream is) throws IOException {
        this(is, Integer.MAX_VALUE);
    }

    VorbisString(BitInputStream is, int enclosingLength) throws IOException {
        if (enclosingLength < 4) {
            throw new IOException("Truncated Vorbis comment entry length");
        }
        int elen = is.readRawIntLittleEndian();
        if (elen < 0 || elen > enclosingLength - 4) {
            throw new IOException("Vorbis comment entry exceeds metadata block");
        }
        length = elen + 4;
        if (elen == 0) return;
        entry = new byte[elen];
        is.readByteBlockAlignedNoCRC(entry, entry.length);
    }

    int getLength() {
        return length;
    }

    /**
     * @see java.lang.Object#toString()
     */
    public String toString() {
        String s;
        s = new String(entry, StandardCharsets.UTF_8);
        return s;
    }
}
