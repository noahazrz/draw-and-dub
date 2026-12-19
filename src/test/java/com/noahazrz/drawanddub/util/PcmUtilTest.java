package com.noahazrz.drawanddub.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PcmUtilTest {
	private static byte[] pcm(short[] samples) {
		byte[] b = new byte[samples.length * 2];
		for (int i = 0; i < samples.length; i++) {
			b[i * 2] = (byte) (samples[i] & 0xFF);
			b[i * 2 + 1] = (byte) ((samples[i] >> 8) & 0xFF);
		}
		return b;
	}

	@Test
	void sameRateMonoIsIdentity() {
		short[] in = {0, 1000, -1000, 32767, -32768};
		short[] out = PcmUtil.toMono22050(pcm(in), in.length * 2, 22050, 1);
		assertArrayEquals(in, out);
	}

	@Test
	void downsamples44100ByHalf() {
		short[] in = new short[4410];
		for (int i = 0; i < in.length; i++) in[i] = 5000;
		short[] out = PcmUtil.toMono22050(pcm(in), in.length * 2, 44100, 1);
		assertEquals(2205, out.length);
		assertEquals(5000, out[100]);
	}

	@Test
	void stereoIsAveragedToMono() {
		short[] in = {1000, 3000, 1000, 3000}; // 2 stereo frames
		short[] out = PcmUtil.toMono22050(pcm(in), in.length * 2, 22050, 2);
		assertArrayEquals(new short[]{2000, 2000}, out);
	}

	@Test
	void emptyAndInvalidInputGiveEmpty() {
		assertEquals(0, PcmUtil.toMono22050(new byte[0], 0, 44100, 1).length);
		assertEquals(0, PcmUtil.toMono22050(null, 10, 44100, 1).length);
		assertEquals(0, PcmUtil.toMono22050(new byte[4], 4, 0, 1).length);
	}

	@Test
	void peakFindsLargestAmplitude() {
		byte[] b = pcm(new short[]{10, -2000, 300});
		assertEquals(2000, PcmUtil.peak(b, b.length));
		assertEquals(0, PcmUtil.peak(new byte[0], 0));
	}
}
