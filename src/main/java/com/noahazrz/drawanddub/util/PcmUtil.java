package com.noahazrz.drawanddub.util;

/** Pure PCM helpers (no Minecraft / javax.sound dependency) so they can be unit-tested. */
public final class PcmUtil {
	public static final int TARGET_RATE = 22050;

	private PcmUtil() {}

	/**
	 * Converts interleaved 16-bit signed little-endian PCM (any channel count / sample rate)
	 * into mono 16-bit samples at {@link #TARGET_RATE}. Channels are averaged and the signal is
	 * resampled with a box filter (good enough for short voice clips and avoids aliasing when
	 * going down from 44.1/48 kHz).
	 */
	public static short[] toMono22050(byte[] pcm, int length, int srcRate, int channels) {
		if (pcm == null || length <= 0 || srcRate <= 0 || channels <= 0) return new short[0];
		int frames = length / (2 * channels);
		if (frames == 0) return new short[0];
		int outLen = (int) ((long) frames * TARGET_RATE / srcRate);
		short[] out = new short[outLen];
		double ratio = (double) srcRate / TARGET_RATE;
		for (int i = 0; i < outLen; i++) {
			int start = (int) Math.floor(i * ratio);
			int end = (int) Math.floor((i + 1) * ratio);
			if (end <= start) end = start + 1;
			if (end > frames) end = frames;
			if (start >= frames) start = frames - 1;
			double sum = 0;
			for (int f = start; f < end; f++) {
				double mono = 0;
				for (int c = 0; c < channels; c++) {
					int idx = (f * channels + c) * 2;
					mono += (short) (((pcm[idx + 1]) << 8) | (pcm[idx] & 0xFF));
				}
				sum += mono / channels;
			}
			double v = sum / Math.max(1, end - start);
			out[i] = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(v)));
		}
		return out;
	}

	/** Peak absolute amplitude (0..32768) of 16-bit little-endian PCM bytes. */
	public static int peak(byte[] pcm, int length) {
		int max = 0;
		for (int i = 0; i + 1 < length; i += 2) {
			int s = (short) (((pcm[i + 1]) << 8) | (pcm[i] & 0xFF));
			int a = Math.abs(s);
			if (a > max) max = a;
		}
		return max;
	}
}
