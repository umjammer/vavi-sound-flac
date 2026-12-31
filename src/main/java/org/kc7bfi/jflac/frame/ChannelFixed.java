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

package org.kc7bfi.jflac.frame;

import java.io.IOException;

import org.kc7bfi.jflac.ChannelData;
import org.kc7bfi.jflac.FixedPredictor;
import org.kc7bfi.jflac.FrameDecodeException;
import org.kc7bfi.jflac.io.BitInputStream;


/**
 * Fixed FLAC subframe (channel).
 *
 * @author kc7bfi
 */
public class ChannelFixed extends Channel {

    private static final int MAX_FIXED_ORDER = 4;

    /** The residual coding method. */
    private final EntropyCodingMethod entropyCodingMethod;
    /** The polynomial order. */
    private final int order;
    /** Warmup samples to prime the predictor, length == order. */
    private final long[] warmup = new long[MAX_FIXED_ORDER];
    /** The residual signal, length == (blocksize minus order) samples. */
    private final int[] residual;

    /**
     * The constructor.
     *
     * @param is          The InputBitStream
     * @param header      The FLAC Frame Header
     * @param channelData The decoded channel data (output)
     * @param bps         The bits-per-second
     * @param wastedBits  The bits waisted in the frame
     * @param order       The predicate order
     * @throws IOException          Thrown if error reading from the InputBitStream
     * @throws FrameDecodeException
     */
    public ChannelFixed(BitInputStream is, Header header, ChannelData channelData, int bps, int wastedBits, int order) throws IOException, FrameDecodeException {
        super(header, wastedBits);

        this.residual = channelData.getResidual();
        this.order = order;

        if (order > header.blockSize) {
            throw new FrameDecodeException("Fixed predictor order exceeds block size");
        }

        // read warm-up samples
        for (int u = 0; u < order; u++) {
            warmup[u] = is.readRawLong(bps);
        }

        // read entropy coding method info
        int type = is.readRawUInt(ENTROPY_CODING_METHOD_TYPE_LEN);
        EntropyCodingMethod pr = switch (type) {
            case ENTROPY_CODING_METHOD_PARTITIONED_RICE -> new EntropyPartitionedRice();
            case RESIDUAL_CODING_METHOD_PARTITIONED_RICE2 -> new EntropyPartitionedRice2();
            default -> throw new FrameDecodeException("STREAM_DECODER_UNPARSEABLE_STREAM, type:" + type);
        };
        entropyCodingMethod = pr;
        pr.order = is.readRawUInt(ENTROPY_CODING_METHOD_PARTITIONED_RICE_ORDER_LEN);
        pr.contents = channelData.getPartitionedRiceContents();
        pr.readResidual(is, order, pr.order, header, channelData.getResidual());

        // decode the subframe
        if (bps > 32) {
            System.arraycopy(warmup, 0, channelData.getWideOutput(), 0, order);
            FixedPredictor.restoreSignal(residual, header.blockSize - order, order, channelData.getWideOutput(), order);
        } else {
            for (int u = 0; u < order; u++) channelData.getOutput()[u] = (int) warmup[u];
            FixedPredictor.restoreSignal(residual, header.blockSize - order, order, channelData.getOutput(), order);
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("FLACSubframe_Fixed: Order=" + order + " PartitionOrder=" + entropyCodingMethod.order + " WastedBits=" + wastedBits);
        for (int i = 0; i < order; i++) sb.append(" warmup[").append(i).append("]=").append(warmup[i]);
        return sb.toString();
    }
}
